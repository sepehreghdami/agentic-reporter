// Draws the small part of Markdown that answers use: paragraphs, headings, lists, tables, bold, italic and code. Links and images do not exist here.

import { el } from './dom.js';

const INLINE = /\*\*(.+?)\*\*|__(.+?)__|\*(\S(?:.*?\S)?)\*|`([^`]+)`/g;
const ITEM = /^\s*(?:[-*•]|(\d+)[.)])\s+(.*)$/;

function inline(text) {
    const parts = [];
    let position = 0;
    for (const match of text.matchAll(INLINE)) {
        parts.push(text.slice(position, match.index));
        const [, bold, alsoBold, italic, code] = match;
        parts.push(code ? el('code', {}, code) : italic ? el('em', {}, ...inline(italic)) : el('strong', {}, ...inline(bold || alsoBold)));
        position = match.index + match[0].length;
    }
    parts.push(text.slice(position));
    return parts;
}

const cells = line => line.trim().replace(/^\||\|$/g, '').split('|').map(cell => cell.trim());

export function markdown(source) {
    const lines = source.replaceAll('&lt;', '<').split('\n');              // the server writes < as &lt;
    const blocks = [];
    for (let i = 0; i < lines.length;) {
        const line = lines[i];
        const heading = line.match(/^#{1,6}\s+(.*)$/);
        if (!line.trim() || /^\s*([-*_])\1{2,}\s*$/.test(line)) {
            i++;
        } else if (heading) {
            blocks.push(el('h3', { dir: 'auto' }, ...inline(heading[1])));
            i++;
        } else if (ITEM.test(line)) {
            const list = el(line.match(ITEM)[1] ? 'ol' : 'ul');
            for (; i < lines.length && ITEM.test(lines[i]); i++) {
                list.append(el('li', { dir: 'auto' }, ...inline(lines[i].match(ITEM)[2])));
            }
            blocks.push(list);
        } else if (line.includes('|') && /^[\s|:-]+$/.test(lines[i + 1] || '') && lines[i + 1].includes('-')) {
            const table = el('table', {}, el('tr', {}, ...cells(line).map(cell => el('th', {}, ...inline(cell)))));
            for (i += 2; i < lines.length && lines[i].includes('|'); i++) {
                table.append(el('tr', {}, ...cells(lines[i]).map(cell => el('td', {}, ...inline(cell)))));
            }
            blocks.push(el('div', { cls: 'table' }, table));
        } else {
            const paragraph = el('p', { dir: 'auto' }, ...inline(line));
            for (i++; i < lines.length && lines[i].trim() && !ITEM.test(lines[i]) && !lines[i].startsWith('#'); i++) {
                paragraph.append(el('br'), ...inline(lines[i]));
            }
            blocks.push(paragraph);
        }
    }
    return blocks;
}
