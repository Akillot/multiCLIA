package tools.time;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

class TimeServiceTest {

    @Test
    void nowInReturnsTimeInRequestedZone() {
        assertEquals(ZoneId.of("Europe/Paris"), TimeService.nowIn("Europe/Paris").getZone());
    }

    @Test
    void unknownZoneIsRejectedWithItsName() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> TimeService.nowIn("Mars/Olympus"));

        assertTrue(e.getMessage().contains("Mars/Olympus"));
    }

    @Test
    void nullOrBlankZoneIsInvalid() {
        assertFalse(TimeService.isValidZone(null));
        assertFalse(TimeService.isValidZone(""));
    }

    @Test
    void zonedFormatShowsUtcOffset() {
        ZonedDateTime kyivWinter = ZonedDateTime.of(2026, 12, 8, 10, 30, 0, 0, ZoneId.of("Europe/Kyiv"));

        assertEquals("08-12-2026 10:30 UTC+02:00", kyivWinter.format(TimeService.ZONED_FORMAT));
    }

    @Test
    void zeroOffsetIsWrittenAsNumbersToo() {
        ZonedDateTime london = ZonedDateTime.of(2026, 12, 8, 10, 30, 0, 0, ZoneId.of("UTC"));

        assertEquals("08-12-2026 10:30 UTC+00:00", london.format(TimeService.ZONED_FORMAT));
    }
}
