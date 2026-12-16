package tools.time;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TimeServiceCalendarTest {

    @Test
    void monthStartingOnSundayAndEndingOnSaturday() {
        String expected = String.join("\n",
                "February 2026",
                " Mo  Tu  We  Th  Fr  Sa  Su",
                "                          1",
                "  2   3   4   5   6   7   8",
                "  9  10  11  12  13  14  15",
                " 16  17  18  19  20  21  22",
                " 23  24  25  26  27  28");

        assertEquals(expected, TimeService.calendar(YearMonth.of(2026, 2), LocalDate.of(2026, 3, 1)));
    }

    @Test
    void todayIsInBrackets() {
        String calendar = TimeService.calendar(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 16));

        assertEquals(" 14  15 [16] 17  18  19  20", calendar.lines().toList().get(4));
    }

    @Test
    void monthEndingOnSundayHasNoEmptyLastLine() {
        String calendar = TimeService.calendar(YearMonth.of(2026, 5), LocalDate.of(2026, 1, 1));

        assertEquals(" 25  26  27  28  29  30  31", calendar.lines().reduce((a, b) -> b).orElseThrow());
    }

    @Test
    void monthIsReadAsYearDashMonth() {
        assertEquals(YearMonth.of(2026, 2), TimeService.month(" 2026-02 "));
        assertThrows(IllegalArgumentException.class, () -> TimeService.month("feb"));
        assertThrows(IllegalArgumentException.class, () -> TimeService.month("2026-13"));
    }
}
