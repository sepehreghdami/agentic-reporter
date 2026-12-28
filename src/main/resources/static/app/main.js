// The page: conversations, questions and the progress of an answer.

import { api, Problem, token } from './api.js';
import { blockOf } from './blocks.js';
import { el } from './dom.js';
import { formatter } from './format.js';
import { texts } from './texts.js';

const byId = id => document.getElementById(id);
const messages = byId('messages');
const question = byId('question');

const state = { format: null, conversation: null, runId: null, reading: null };

// ---------------------------------------------------------------------------------------------- an answer

function meta(run, answer) {
    const { t } = state.format;
    const line = el('div', { cls: 'meta' });
    if (answer.label) {
        const certified = answer.label === 'CERTIFIED';
        line.append(el('span', { cls: certified ? 'badge' : 'badge computed', title: certified ? t.certifiedHelp : t.computedHelp }, certified ? t.certified : t.computed));
    }
    if (answer.answeredOn) {
        line.append(el('span', {}, t.answeredOn(state.format.day(answer.answeredOn))));
    }
    line.append(el('span', { cls: 'space' }));
    if (answer.label) {
        line.append(how(run, line));
    }
    const rate = (sign, value, title) => {
        const button = el('button', {
            type: 'button', cls: 'quiet rate', title, 'aria-label': title, 'aria-pressed': String(run.rating === value), onclick: async () => {
                await api.rate(run.runId, value);
                line.querySelectorAll('.rate').forEach(other => other.setAttribute('aria-pressed', String(other === button)));
            }
        }, sign);
        return button;
    };
    line.append(rate('👍', 1, t.good), rate('👎', -1, t.bad));
    return line;
}

function how(run, line) {
    const button = el('button', {
        type: 'button', cls: 'link', 'aria-expanded': 'false', onclick: async () => {
            const open = line.nextElementSibling;
            button.setAttribute('aria-expanded', String(!open));
            if (open) {
                open.remove();
                return;
            }
            const steps = await api.steps(run.runId);
            line.after(el('ol', { cls: 'steps' }, ...steps.filter(step => step.purpose).map(step => el('li', { dir: 'auto' },
                step.purpose + (step.rows === undefined ? '' : ` (${state.format.t.rows(state.format.number(step.rows))})`),
                step.executed ? el('pre', {}, step.executed) : el('div', { cls: 'unit' }, step.tool)))));
        }
    }, state.format.t.how);
    return button;
}

function showAnswer(place, run) {
    const answer = run.answer;
    if (run.status === 'CANCELLED') {
        place.replaceChildren(el('p', { cls: 'unit' }, state.format.t.cancelled));
        return;
    }
    const parts = (answer?.blocks || []).flatMap(block => blockOf(run.runId, block, state.format));
    if (run.status === 'FAILED') {
        place.replaceChildren(el('p', { cls: 'problem' }, run.message), ...parts);
        return;
    }
    if (answer.kind === 'CLARIFICATION') {
        place.replaceChildren(el('p', { dir: 'auto' }, answer.question),
            el('div', { cls: 'chips' }, ...answer.options.map(option => el('button', { type: 'button', cls: 'quiet', onclick: () => ask(option) }, option))));
        return;
    }
    place.replaceChildren(...parts, meta(run, answer));
}

// ---------------------------------------------------------------------------------------------- the progress of a run

function progress(place) {
    const plan = el('ul', { cls: 'progress' });
    const steps = el('ul', { cls: 'progress' }, el('li', { cls: 'running' }, state.format.t.working));
    const lines = new Map();
    place.replaceChildren(plan, steps);
    plan.hidden = true;
    return {
        plan(data) {
            plan.hidden = false;
            plan.replaceChildren(...data.steps.map(step => el('li', { cls: { done: 'done', in_progress: 'running', dropped: 'dropped' }[step.status], dir: 'auto' }, step.text)));
        },
        step(data) {
            if (!lines.size) {
                steps.replaceChildren();
            }
            if (!lines.has(data.step)) {
                lines.set(data.step, steps.appendChild(el('li', { dir: 'auto' })));
            }
            const line = lines.get(data.step);
            line.className = data.status;
            line.textContent = data.purpose;
        }
    };
}

function atEnd() {
    messages.scrollTop = messages.scrollHeight;
}

/** Follows a run until it ends. If the connection breaks, it asks for the events again: the server always sends all of them. */
async function follow(runId, place) {
    const reading = new AbortController();
    state.reading = reading;
    state.runId = runId;
    busy(true);
    for (let tries = 0; tries < 5 && !reading.signal.aborted; tries++) {
        const show = progress(place);
        let over = false;
        try {
            await api.events(runId, (name, data) => {
                if (name === 'plan' || name === 'step') {
                    show[name](data);
                    atEnd();
                } else {
                    over = true;
                }
            }, reading.signal);
        } catch (e) {
            if (reading.signal.aborted) {
                return;
            }
        }
        const run = await api.run(runId).catch(() => null);
        if (reading.signal.aborted) {
            return;
        }
        if (over || (run && run.status !== 'RUNNING')) {
            showAnswer(place, run);
            break;
        }
        await new Promise(resolve => setTimeout(resolve, 1000 * (tries + 1)));
        if (tries === 4) {
            place.replaceChildren(el('p', { cls: 'problem' }, state.format.t.connection));
        }
    }
    state.runId = null;
    busy(false);
    atEnd();
    loadConversations();
}

function busy(is) {
    byId('send').hidden = is;
    byId('stop').hidden = !is;
    byId('quick').querySelectorAll('button').forEach(button => { button.disabled = is; });
}

// ---------------------------------------------------------------------------------------------- questions and conversations

const questionOf = text => el('div', { cls: 'question' }, el('span', { dir: 'auto' }, text));

async function ask(text) {
    if (!text.trim() || state.runId) {
        return;
    }
    messages.querySelector('.welcome')?.remove();
    const place = el('article', { cls: 'answer' });
    messages.append(questionOf(text), place);
    question.value = '';
    grow();
    atEnd();
    busy(true);
    try {
        const started = await api.ask(text, state.conversation, crypto.randomUUID());
        state.conversation = started.conversationId;
        await follow(started.runId, place);
    } catch (e) {
        busy(false);
        place.replaceChildren(el('p', { cls: 'problem' }, e instanceof Problem ? e.message : state.format.t.connection));
    }
}

function newConversation() {
    state.reading?.abort();
    state.conversation = null;
    state.runId = null;
    busy(false);
    messages.replaceChildren(el('div', { cls: 'welcome' }, el('h1', {}, state.format.t.welcome), state.format.t.welcomeText));
    markConversation();
    question.focus();
}

async function openConversation(id) {
    state.reading?.abort();
    const runs = await api.conversation(id);
    state.conversation = id;
    state.runId = null;
    busy(false);
    messages.replaceChildren();
    for (const run of runs) {
        const place = el('article', { cls: 'answer' });
        messages.append(questionOf(run.question), place);
        if (run.status === 'RUNNING') {
            follow(run.runId, place);
        } else {
            showAnswer(place, run);
        }
    }
    markConversation();
    atEnd();
}

async function loadConversations() {
    const list = await api.conversations();
    byId('conversations').hidden = !list.length;
    byId('conversation-list').replaceChildren(...list.map(one => el('li', {}, el('button', { type: 'button', dir: 'auto', 'data-id': one.id, onclick: () => openConversation(one.id) }, one.firstQuestion))));
    markConversation();
}

function markConversation() {
    byId('conversation-list').querySelectorAll('button').forEach(button => button.toggleAttribute('aria-current', button.dataset.id === state.conversation));
}

function grow() {
    question.style.height = 'auto';
    question.style.height = question.scrollHeight + 2 + 'px';
}

// ---------------------------------------------------------------------------------------------- the beginning

async function open() {
    const me = await api.me();
    state.format = formatter(me);
    const { t } = state.format;
    document.documentElement.lang = me.locale;
    document.documentElement.dir = me.locale.startsWith('fa') ? 'rtl' : 'ltr';
    document.title = me.business;
    byId('business').textContent = me.business;
    byId('new-conversation').textContent = t.newConversation;
    byId('new-conversation').hidden = false;
    byId('conversations-title').textContent = t.conversations;
    byId('user-label').textContent = t.user;
    question.placeholder = t.placeholder;
    question.setAttribute('aria-label', t.placeholder);
    byId('send').textContent = t.send;
    byId('stop').textContent = t.stop;
    byId('composer').hidden = false;
    byId('quick').replaceChildren(...(await api.quickQuestions()).map(quick => el('button', { type: 'button', cls: 'quiet', onclick: () => ask(quick.label) }, quick.label)));
    newConversation();
    await loadConversations();
}

/** Only in development: the choice of a sample user takes the place of the login of the shop system. */
async function chooseUser() {
    const users = await api.devUsers();
    const select = byId('user');
    select.replaceChildren(...users.map(user => el('option', { value: user.login }, `${user.business} · ${user.login}`)));
    byId('user-choice').hidden = false;
    const change = async () => {
        token.set((await api.devToken(select.value)).token);
        sessionStorage.setItem('reporter.user', select.value);
        await open();
    };
    select.addEventListener('change', change);
    select.value = sessionStorage.getItem('reporter.user') || users[0].login;
    await change();
}

byId('composer').addEventListener('submit', event => {
    event.preventDefault();
    ask(question.value.trim());
});
question.addEventListener('keydown', event => {
    if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
        event.preventDefault();
        ask(question.value.trim());
    }
});
question.addEventListener('input', grow);
byId('stop').addEventListener('click', () => state.runId && api.cancel(state.runId));
byId('new-conversation').addEventListener('click', newConversation);

chooseUser().catch(() => open()).catch(() => {
    const t = texts(navigator.language);
    messages.replaceChildren(el('p', { cls: 'welcome' }, t.noLogin));
});
