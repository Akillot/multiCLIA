package tools.time;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.Locale;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public final class TimeService {

    public static final DateTimeFormatter LOCAL_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    public static final DateTimeFormatter ZONED_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm 'UTC'xxx");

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

    public static YearMonth month(String text) {
        try {
            return YearMonth.parse(text.strip());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Month must look like 2026-12, got '" + text + "'");
        }
    }

    public static String calendar(YearMonth month, LocalDate today) {
        StringBuilder text = new StringBuilder();
        text.append(month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)).append(' ').append(month.getYear()).append('\n');
        text.append(" Mo  Tu  We  Th  Fr  Sa  Su\n");
        int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
        text.append("    ".repeat(offset));
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            boolean isToday = month.atDay(day).equals(today);
            text.append(isToday ? String.format("[%2d]", day) : String.format(" %2d ", day));
            if ((offset + day) % 7 == 0 && day < month.lengthOfMonth()) text.append('\n');
        }
        return text.toString().lines().map(String::stripTrailing).collect(java.util.stream.Collectors.joining("\n"));
    }
}
