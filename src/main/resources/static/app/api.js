// Talks to the server. The login token stands in a header, never in an address.

const TOKEN = 'reporter.token';

export class Problem extends Error {
    constructor(status, body) {
        super(body.detail || body.title || 'HTTP ' + status);
        this.status = status;
        this.code = body.code;
    }
}

export const token = {
    get: () => sessionStorage.getItem(TOKEN),
    set: value => value ? sessionStorage.setItem(TOKEN, value) : sessionStorage.removeItem(TOKEN)
};

async function send(path, { method = 'GET', body, headers = {}, signal } = {}) {
    const all = { ...headers };
    if (token.get()) {
        all.Authorization = 'Bearer ' + token.get();
    }
    if (body !== undefined) {
        all['Content-Type'] = 'application/json';
    }
    const response = await fetch('/api/v1' + path, { method, headers: all, signal, body: body === undefined ? undefined : JSON.stringify(body) });
    if (!response.ok) {
        throw new Problem(response.status, await response.json().catch(() => ({})));
    }
    return response;
}

const json = async (path, options) => (await send(path, options)).json();

export const api = {
    devUsers: () => json('/dev/users'),
    devToken: login => json('/dev/token', { method: 'POST', body: { login } }),
    me: () => json('/me'),
    quickQuestions: () => json('/quick-questions'),
    conversations: () => json('/conversations'),
    conversation: id => json('/conversations/' + id),
    ask: (text, conversationId, key) => json('/questions', { method: 'POST', body: { text, conversationId }, headers: { 'Idempotency-Key': key } }),
    run: id => json('/runs/' + id),
    steps: id => json(`/runs/${id}/steps`),
    result: (id, resultId, page) => json(`/runs/${id}/results/${resultId}?page=${page}`),
    excel: async (id, resultId) => (await send(`/runs/${id}/results/${resultId}.xlsx`)).blob(),
    cancel: id => send(`/runs/${id}/cancel`, { method: 'POST' }),
    rate: (id, rating) => send(`/runs/${id}/feedback`, { method: 'POST', body: { rating } }),

    /** Calls onEvent(name, data) for every event of the run until the server ends the stream. EventSource cannot send a token. */
    async events(id, onEvent, signal) {
        const response = await send(`/runs/${id}/events`, { headers: { Accept: 'text/event-stream' }, signal });
        const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
        let waiting = '';
        for (;;) {
            const { value, done } = await reader.read();
            if (done) {
                return;
            }
            waiting += value;
            const events = waiting.split('\n\n');
            waiting = events.pop();
            for (const event of events) {
                const lines = event.split('\n');
                const name = lines.find(line => line.startsWith('event:'))?.slice(6).trim();
                const data = lines.filter(line => line.startsWith('data:')).map(line => line.slice(5)).join('\n');
                if (name && data) {
                    onEvent(name, JSON.parse(data));
                }
            }
        }
    }
};
