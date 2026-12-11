package com.leka.teashop.integration.google;

import java.util.List;

/**
 * How the shop finds a product in the product sheet. Columns: A number, B name, C description,
 * D price in hryvnia, E price in euro, F category. The number in column A belongs to the sheet:
 * photo files on the Drive are named after it ("12.0-front.jpg"). The shop's database ids are
 * unrelated, so rows are found by name, the same way the import finds products.
 */
final class SheetRows {

    private SheetRows() {
    }

    /** The index of the first row whose name (column B) is this one, ignoring outer spaces; -1 if none. */
    static int indexOfName(List<List<Object>> rows, String name) {
        if (name == null || name.isBlank()) {
            return -1;
        }
        String wanted = name.strip();
        for (int i = 0; i < rows.size(); i++) {
            if (wanted.equals(cell(rows.get(i), 1))) {
                return i;
            }
        }
        return -1;
    }

    /** A number for a new row: one more than the largest whole number in column A. */
    static String nextKey(List<List<Object>> rows) {
        long max = 0;
        for (List<Object> row : rows) {
            try {
                max = Math.max(max, Long.parseLong(cell(row, 0)));
            } catch (NumberFormatException ignored) {
                // a header or a hand-written note: not a number
            }
        }
        return Long.toString(max + 1);
    }

    /** The cell as trimmed text; "" when the row is shorter (the API drops empty trailing cells). */
    static String cell(List<Object> row, int column) {
        return row.size() > column && row.get(column) != null ? row.get(column).toString().strip() : "";
    }
}
