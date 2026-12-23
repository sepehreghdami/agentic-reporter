// Draws the blocks of an answer: text, table and chart.

import { api } from './api.js';
import { chart } from './chart.js';
import { el } from './dom.js';
import { markdown } from './markdown.js';

const SHORT = 10;

export function tableOf(columns, rows, format) {
    return el('div', { cls: 'table' }, el('table', {},
        el('thead', {}, el('tr', {}, ...columns.map(column => el('th', { scope: 'col', cls: format.isNumber(column) ? 'number' : 'text' }, column.title)))),
        el('tbody', {}, ...rows.map(row => el('tr', {}, ...columns.map((column, i) => el('td', { cls: format.isNumber(column) ? 'number' : column.kind === 'TEXT' ? 'text' : undefined, dir: format.isNumber(column) ? 'ltr' : 'auto' },
            format.cell(row[i], column))))))));
}

function download(blob, name) {
    const link = el('a', { href: URL.createObjectURL(blob), download: name });
    link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 10_000);
}

/** The rows stay on the server. The first ten are shown at once, the rest page by page. */
function storedTable(runId, block, format) {
    const { t } = format;
    const place = el('div', { cls: 'table' });
    const position = el('span');
    const previous = el('button', { type: 'button', cls: 'quiet', onclick: () => show(page - 1) }, t.previous);
    const next = el('button', { type: 'button', cls: 'quiet', onclick: () => show(short ? 0 : page + 1) }, t.next);
    const excel = el('button', {
        type: 'button', cls: 'quiet', onclick: async () => {
            excel.disabled = true;
            await api.excel(runId, block.resultId).then(blob => download(blob, `report-${block.resultId}.xlsx`), gone);
            excel.disabled = false;
        }
    }, t.excel);
    let page = 0;
    let short = true;

    function gone() {
        place.replaceChildren(el('p', { cls: 'unit' }, t.gone));
        pager.hidden = true;
    }

    async function show(wanted, first = false) {
        try {
            const result = await api.result(runId, block.resultId, wanted);
            page = wanted;
            short = first && result.totalRows > SHORT;
            place.replaceChildren(tableOf(result.columns, short ? result.rows.slice(0, SHORT) : result.rows, format));
            previous.hidden = result.pages === 1 || page === 0;
            next.hidden = !short && page + 1 >= result.pages;
            const count = block.complete ? t.rows(format.number(result.totalRows)) : t.cut(format.number(result.totalRows));
            position.textContent = result.pages > 1 && !short ? `${t.page(format.number(page + 1), format.number(result.pages))} · ${count}` : count;
        } catch {
            gone();
        }
    }

    const pager = el('div', { cls: 'pager' }, position, previous, next, excel);
    show(0, true);
    const amounts = block.columns.some(column => column.kind === 'AMOUNT');
    return el('figure', {}, el('figcaption', { dir: 'auto' }, block.title || '', amounts ? el('span', { cls: 'unit' }, ` (${format.unit})`) : null), place, pager);
}

function chartFigure(block, format) {
    const { t } = format;
    const columns = [block.x, ...block.y, ...(block.series ? [block.series] : [])];
    const picture = chart(block, format);
    const table = tableOf(columns, block.data, format);
    table.hidden = true;
    const change = el('button', {
        type: 'button', cls: 'link', onclick: () => {
            table.hidden = !table.hidden;
            picture.hidden = !table.hidden;
            change.textContent = table.hidden ? t.asTable : t.asChart;
        }
    }, t.asTable);
    return el('figure', {}, el('figcaption', { dir: 'auto' }, block.title || '', block.unit ? el('span', { cls: 'unit' }, ` (${format.unit})`) : null), picture, table, el('div', { cls: 'pager' }, change));
}

export function blockOf(runId, block, format) {
    switch (block.type) {
        case 'text': return markdown(block.markdown);
        case 'table': return [storedTable(runId, block, format)];
        case 'chart': return [chartFigure(block, format)];
        default: return [];
    }
}
