package com.agenticreporter.results;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/** Writes a result as an Excel file. The rows go to the disk while it writes, so a long table needs little memory. */
public final class ExcelFile {

    private static final int ROWS_IN_MEMORY = 200;
    private static final int COLUMN_WIDTH = 18 * 256;

    private ExcelFile() {
    }

    public static void write(StoredResult result, boolean rightToLeft, OutputStream out) throws IOException {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(ROWS_IN_MEMORY)) {
            SXSSFSheet sheet = workbook.createSheet(result.id());
            sheet.setRightToLeft(rightToLeft);
            sheet.setDefaultColumnWidth(COLUMN_WIDTH / 256);
            sheet.createFreezePane(0, 1);
            writeTitles(result.columns(), sheet, bold(workbook));
            CellStyle amount = style(workbook, "#,##0.##");
            CellStyle number = style(workbook, "General");
            CellStyle percent = style(workbook, "0.0\"%\"");                 // 12.3 means 12.3%
            for (int r = 0; r < result.rows().size(); r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < result.columns().size(); c++) {
                    switch (result.rows().get(r).get(c)) {
                        case null -> {
                        }
                        case Number value -> {
                            Cell cell = row.createCell(c);
                            cell.setCellValue(value.doubleValue());
                            cell.setCellStyle(switch (result.columns().get(c).kind()) {
                                case AMOUNT -> amount;
                                case PERCENT -> percent;
                                default -> number;
                            });
                        }
                        case Object value -> row.createCell(c).setCellValue(value.toString());
                    }
                }
            }
            if (!result.columns().isEmpty()) {
                sheet.setAutoFilter(new CellRangeAddress(0, result.rows().size(), 0, result.columns().size() - 1));
            }
            workbook.write(out);
        }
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
