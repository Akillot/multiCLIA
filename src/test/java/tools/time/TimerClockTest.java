package tools.time;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimerClockTest {

    @Test
    void secondsUnderAMinute() {
        assertEquals("00:12", TimePage.clock(12));
    }

    @Test
    void zeroSeconds() {
        assertEquals("00:00", TimePage.clock(0));
    }

    @Test
    void minutesAndSeconds() {
        assertEquals("01:05", TimePage.clock(65));
    }

    @Test
    void hoursAppearOnlyWhenNeeded() {
        assertEquals("1:00:00", TimePage.clock(3600));
        assertEquals("2:03:04", TimePage.clock(7384));
    }
}
