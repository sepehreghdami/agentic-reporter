package com.agenticreporter.results;

import com.agenticreporter.calendar.BusinessDates;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.ColumnKind;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.awt.ComponentOrientation;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Writes a result as an Excel file. The rows go to the disk while it writes, so a long table needs little memory. */
public final class ExcelFile {

    private static final int ROWS_IN_MEMORY = 200;
    private static final int COLUMN_WIDTH = 18 * 256;

    private ExcelFile() {
    }

    /** @param valueTitles what the owner reads instead of values such as IN_STORE */
    public static void write(StoredResult result, BusinessProfile business, Map<String, String> valueTitles, OutputStream out) throws IOException {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(ROWS_IN_MEMORY)) {
            SXSSFSheet sheet = workbook.createSheet(result.id());
            sheet.setRightToLeft(!ComponentOrientation.getOrientation(business.locale()).isLeftToRight());
            sheet.setDefaultColumnWidth(COLUMN_WIDTH / 256);
            sheet.createFreezePane(0, 1);
            writeTitles(result.columns(), sheet, bold(workbook));
            Map<ColumnKind, CellStyle> styles = Map.of(ColumnKind.AMOUNT, style(workbook, "#,##0.##"), ColumnKind.PERCENT, style(workbook, "0.0\"%\""));      // 12.3 means 12.3%
            for (int r = 0; r < result.rows().size(); r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < result.columns().size(); c++) {
                    writeCell(row, c, result.rows().get(r).get(c), result.columns().get(c).kind(), styles, business, valueTitles);
                }
            }
            if (!result.columns().isEmpty()) {
                sheet.setAutoFilter(new CellRangeAddress(0, result.rows().size(), 0, result.columns().size() - 1));
            }
            workbook.write(out);
        }
    }

    private static void writeCell(Row row, int column, Object value, ColumnKind kind, Map<ColumnKind, CellStyle> styles, BusinessProfile business,
                                  Map<String, String> valueTitles) {
        if (value == null) {
            return;
        }
        Cell cell = row.createCell(column);
        if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
            if (styles.containsKey(kind)) {
                cell.setCellStyle(styles.get(kind));
            }
        } else {
            cell.setCellValue(kind == ColumnKind.DATE ? day(value.toString(), business) : valueTitles.getOrDefault(value.toString(), value.toString()));
        }
    }

    /** A text such as 1405-09-30, because Excel has no date for every calendar. As a text it still sorts correctly. */
    private static String day(String day, BusinessProfile business) {
        return BusinessDates.parse(day).map(date -> business.calendar().format(date, "yyyy-MM-dd", Locale.ENGLISH)).orElse(day);
    }

    private static void writeTitles(List<ResultColumn> columns, SXSSFSheet sheet, CellStyle style) {
        Row titles = sheet.createRow(0);
        for (int c = 0; c < columns.size(); c++) {
            Cell cell = titles.createCell(c);
            cell.setCellValue(columns.get(c).title());
            cell.setCellStyle(style);
        }
    }

    private static CellStyle bold(SXSSFWorkbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        return style;
    }

    private static CellStyle style(SXSSFWorkbook workbook, String format) {
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(workbook.createDataFormat().getFormat(format));
        return style;
    }
}
