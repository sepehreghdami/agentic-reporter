// Draws a chart block with ECharts. The colours have a fixed order, and neighbours stay different for colour-blind people as well.

/* global echarts */
import { el } from './dom.js';

const MAX_SERIES = 8;

const colour = name => getComputedStyle(document.documentElement).getPropertyValue('--' + name).trim();

/** One line or colour per y column, or per value of the series column. The smallest ones beyond the eighth colour become one. */
function seriesOf(block, format) {
    const categories = [...new Set(block.data.map(row => row[0]))];
    if (!block.series) {
        return { categories, series: block.y.map((column, i) => ({ name: column.title, column, values: categories.map(x => block.data.find(row => row[0] === x)[i + 1]) })) };
    }
    const column = block.y[0];
    const at = block.y.length + 1;
    const byName = new Map();
    for (const row of block.data) {
        const values = byName.get(row[at]) || byName.set(row[at], new Map()).get(row[at]);
        values.set(row[0], (values.get(row[0]) || 0) + (row[1] || 0));
    }
    let series = [...byName].map(([name, values]) => ({ name: format.cell(name, block.series), column, values: categories.map(x => values.get(x) ?? null) }));
    if (series.length > MAX_SERIES) {
        const total = one => one.values.reduce((sum, value) => sum + (value || 0), 0);
        const kept = new Set([...series].sort((a, b) => total(b) - total(a)).slice(0, MAX_SERIES - 1));
        const rest = series.filter(one => !kept.has(one));
        series = [...series.filter(one => kept.has(one)), { name: format.t.others, column, others: true, values: categories.map((x, i) => rest.reduce((sum, one) => sum + (one.values[i] || 0), 0)) }];
    }
    return { categories, series };
}

function tip(points, categories, series, block, format) {
    const index = points[0].dataIndex;
    return el('div', { cls: 'tip' }, el('div', {}, format.cell(categories[index], block.x)),
        ...points.map(point => {
            const one = series[point.seriesIndex];
            const key = el('span', { cls: 'key' });
            key.style.background = point.color;
            return el('div', {}, key, el('strong', { dir: 'ltr' }, format.cell(one.values[index], one.column)), series.length > 1 ? ' ' + one.name : '');
        }));
}

export function chart(block, format) {
    const place = el('div', { cls: 'chart', role: 'img', 'aria-label': block.title || '' });
    const { categories, series } = seriesOf(block, format);
    const rightToLeft = document.documentElement.dir === 'rtl';
    const written = text => rightToLeft ? `\u2067${text}\u2069` : text;            // keeps «200 thousand» in the order of its language
    const lines = block.chart === 'line';
    const stacked = block.chart === 'stacked_bar';
    const lying = !lines && !stacked && block.x.kind === 'TEXT' && (categories.length > 6 || categories.some(name => format.tick(name).length > 12));
    if (lying) {
        place.style.height = Math.max(160, 60 + categories.length * series.length * 26) + 'px';
    }

    const options = () => {
        const text = { color: colour('text-2'), fontFamily: getComputedStyle(document.body).fontFamily, fontSize: 12 };
        const names = {
            type: 'category', data: categories, axisLabel: { ...text, formatter: value => written(format.tick(value)), hideOverlap: true, width: lying ? 150 : undefined, overflow: 'truncate' },
            axisTick: { show: false }, axisLine: { lineStyle: { color: colour('line') } }, boundaryGap: !lines, inverse: lying, position: lying && rightToLeft ? 'right' : undefined
        };
        const values = {
            type: 'value', splitNumber: 4, axisLabel: { ...text, formatter: value => written(Math.abs(value) >= 10_000 ? format.compact(value) : format.number(value)) },
            splitLine: { lineStyle: { color: colour('line'), width: 1 } }, inverse: lying && rightToLeft
        };
        const radius = lying ? (rightToLeft ? [4, 0, 0, 4] : [0, 4, 4, 0]) : [4, 4, 0, 0];
        return {
            animation: false,
            grid: { left: lying && rightToLeft ? 32 : 8, right: lying && !rightToLeft ? 32 : 16, top: series.length > 1 ? 40 : 16, bottom: 8, containLabel: true },
            legend: series.length > 1 ? { top: 0, textStyle: text, itemWidth: 14, itemHeight: lines ? 3 : 10, icon: 'roundRect' } : undefined,
            tooltip: {
                trigger: 'axis', confine: true, backgroundColor: colour('surface'), borderColor: colour('line'), axisPointer: { type: lines ? 'line' : 'shadow', lineStyle: { color: colour('text-2'), width: 1 } },
                formatter: points => tip(points, categories, series, block, format)
            },
            xAxis: lying ? values : names,
            yAxis: lying ? names : values,
            series: series.map((one, i) => ({
                name: one.name, type: lines ? 'line' : 'bar', data: one.values, stack: stacked ? 'all' : undefined, color: colour(one.others ? 'others' : 'series-' + (i % MAX_SERIES + 1)),
                barMaxWidth: 24, barGap: '10%', symbol: 'circle', symbolSize: 8, showSymbol: categories.length === 1, lineStyle: { width: 2, join: 'round', cap: 'round' },
                itemStyle: { borderRadius: stacked && i < series.length - 1 ? 0 : radius, borderColor: colour('surface'), borderWidth: lines ? 2 : stacked ? 1 : 0 }
            }))
        };
    };

    requestAnimationFrame(() => {                                           // the size is known only when the place is in the page
        const picture = echarts.init(place, null, { renderer: 'svg' });
        picture.setOption(options());
        new ResizeObserver(() => place.clientWidth && picture.resize()).observe(place);
        matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => picture.setOption(options()));
    });
    return place;
}
