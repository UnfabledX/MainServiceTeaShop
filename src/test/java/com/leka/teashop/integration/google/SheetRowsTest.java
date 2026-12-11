package com.leka.teashop.integration.google;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SheetRowsTest {

    private final List<List<Object>> rows = List.of(
            List.of("7", "Чай Липовий#&#Linden tea", "…", "135", "6.5", "HERBS"),
            List.of("12", " Варення ", "…"),
            List.of("", "Без номера"),
            List.of("note"));

    @Test
    void findsRowsByNameNotByNumber() {
        assertThat(SheetRows.indexOfName(rows, "Чай Липовий#&#Linden tea")).isZero();
        assertThat(SheetRows.indexOfName(rows, "Варення")).isEqualTo(1);
        assertThat(SheetRows.indexOfName(rows, "12")).isEqualTo(-1);
        assertThat(SheetRows.indexOfName(rows, " ")).isEqualTo(-1);
        assertThat(SheetRows.indexOfName(rows, null)).isEqualTo(-1);
    }

    @Test
    void newRowsGetTheNextFreeNumber() {
        assertThat(SheetRows.nextKey(rows)).isEqualTo("13");
        assertThat(SheetRows.nextKey(List.of())).isEqualTo("1");
    }

    @Test
    void shortRowsReadAsEmptyCells() {
        assertThat(SheetRows.cell(rows.get(3), 1)).isEmpty();
        assertThat(SheetRows.cell(rows.get(2), 0)).isEmpty();
    }
}
