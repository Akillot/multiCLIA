package tools.time;

import org.junit.jupiter.api.Test;

import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimerDurationTest {

    @Test
    void plainNumberIsMinutes() {
        assertEquals(OptionalLong.of(5 * 60_000), TimerDuration.parse("5"));
    }

    @Test
    void fractionOfAMinute() {
        assertEquals(OptionalLong.of(90_000), TimerDuration.parse("1.5"));
    }

    @Test
    void minutesAndSecondsWithColon() {
        assertEquals(OptionalLong.of(90_000), TimerDuration.parse("1:30"));
    }

    @Test
    void hoursMinutesSecondsWithColons() {
        assertEquals(OptionalLong.of(3_723_000), TimerDuration.parse("1:02:03"));
    }

    @Test
    void units() {
        assertEquals(OptionalLong.of(45_000), TimerDuration.parse("45s"));
        assertEquals(OptionalLong.of(4_800_000), TimerDuration.parse("1h20m"));
        assertEquals(OptionalLong.of(150_000), TimerDuration.parse("2m 30s"));
        assertEquals(OptionalLong.of(600_000), TimerDuration.parse("10M"));
    }

    @Test
    void zeroIsRejected() {
        assertEquals(OptionalLong.empty(), TimerDuration.parse("0"));
        assertEquals(OptionalLong.empty(), TimerDuration.parse("0s"));
    }

    @Test
    void garbageIsRejected() {
        assertEquals(OptionalLong.empty(), TimerDuration.parse(""));
        assertEquals(OptionalLong.empty(), TimerDuration.parse("abc"));
        assertEquals(OptionalLong.empty(), TimerDuration.parse("-1"));
        assertEquals(OptionalLong.empty(), TimerDuration.parse("1:75"));
        assertEquals(OptionalLong.empty(), TimerDuration.parse("m"));
    }

    @Test
    void moreThanADayIsRejected() {
        assertEquals(OptionalLong.empty(), TimerDuration.parse("25h"));
        assertEquals(OptionalLong.empty(), TimerDuration.parse("99999999999999"));
        assertEquals(OptionalLong.empty(), TimerDuration.parse("9999999999h"));
    }
}
