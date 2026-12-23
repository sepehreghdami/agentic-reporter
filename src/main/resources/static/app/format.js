// Writes numbers and days the way the business does: its language, its calendar.

import { texts } from './texts.js';

const DAY = /^\d{4}-\d{2}-\d{2}$/;

export function formatter(me) {
    const calendar = me.calendar === 'PERSIAN' ? 'persian' : 'gregory';
    const locale = `${me.locale}-u-ca-${calendar}`;
    const t = texts(me.locale);
    const number = new Intl.NumberFormat(me.locale, { maximumFractionDigits: 2 });
    const code = new Intl.NumberFormat(me.locale, { useGrouping: false });
    const amount = new Intl.NumberFormat(me.locale, { maximumFractionDigits: 1 });
    const compact = new Intl.NumberFormat(me.locale, { notation: 'compact', maximumFractionDigits: 1 });
    const long = new Intl.DateTimeFormat(locale, { weekday: 'short', day: 'numeric', month: 'long', timeZone: 'UTC' });
    const longWithYear = new Intl.DateTimeFormat(locale, { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });
    const short = new Intl.DateTimeFormat(locale, { day: 'numeric', month: 'short', timeZone: 'UTC' });
    const percentSign = me.locale.startsWith('fa') ? '٪' : '%';
    const asDate = text => new Date(text + 'T00:00:00Z');

    return {
        t, number: value => number.format(value), compact: value => compact.format(value), unit: me.amountUnit,
        day: text => longWithYear.format(asDate(text)),
        isNumber: column => ['NUMBER', 'AMOUNT', 'PERCENT'].includes(column.kind),

        cell(value, column) {
            if (value === null || value === undefined) {
                return '–';
            }
            if (typeof value === 'boolean') {
                return value ? t.yes : t.no;
            }
            if (typeof value === 'number') {
                return column.kind === 'TEXT' ? code.format(value) : column.kind === 'PERCENT' ? amount.format(value) + percentSign : column.kind === 'AMOUNT' ? amount.format(value) : number.format(value);
            }
            if (DAY.test(value)) {
                return long.format(asDate(value));
            }
            return me.valueTitles[value] || value;
        },

        /** A short text for an axis. */
        tick(value) {
            return typeof value === 'number' ? number.format(value) : DAY.test(value) ? short.format(asDate(value)) : me.valueTitles[value] || String(value ?? '–');
        }
    };
}
