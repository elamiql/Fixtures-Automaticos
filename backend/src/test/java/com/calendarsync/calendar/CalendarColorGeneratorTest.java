package com.calendarsync.calendar;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarColorGeneratorTest {

    private final CalendarColorGenerator generator = new CalendarColorGenerator();

    @Test
    void returnsDeterministicHexColorForSameCalendarName() {
        String first = generator.colorForName("FC Barcelona — LaLiga 26/27");
        String second = generator.colorForName("  fc barcelona — laliga 26/27 ");

        assertThat(first).matches("#[0-9a-f]{6}");
        assertThat(first).isEqualTo(second);
    }

    @Test
    void returnsDifferentColorsForDifferentCalendarNames() {
        String laliga = generator.colorForName("FC Barcelona — LaLiga 26/27");
        String mundial = generator.colorForName("FIFA World Cup 2026 (USA / México / Canadá)");

        assertThat(laliga).isNotEqualTo(mundial);
    }
}
