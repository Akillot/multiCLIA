package tools.time;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public final class TimeService {

    public static final DateTimeFormatter LOCAL_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    public static final DateTimeFormatter ZONED_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm 'UTC'XXX");

    private TimeService() {}

    public static ZonedDateTime now() {
        return ZonedDateTime.now();
    }

    public static ZonedDateTime nowIn(String zoneId) {
        if (!isValidZone(zoneId)) {
            throw new IllegalArgumentException("Unknown time zone: '" + zoneId + "'");
        }
        return ZonedDateTime.now(ZoneId.of(zoneId));
    }

    public static boolean isValidZone(String zoneId) {
        return zoneId != null && ZoneId.getAvailableZoneIds().contains(zoneId);
    }
}
