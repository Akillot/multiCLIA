package tools.time;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TimerDuration {

    private static final long SECOND = 1000;
    private static final long MINUTE = 60 * SECOND;
    private static final long HOUR = 60 * MINUTE;
    private static final long MAX = 24 * HOUR;

    private static final Pattern MINUTES = Pattern.compile("\\d+(\\.\\d+)?");
    private static final Pattern CLOCK = Pattern.compile("(?:(\\d+):)?(\\d+):([0-5]\\d)");
    private static final Pattern UNITS = Pattern.compile("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?");

    private TimerDuration() {}

    static OptionalLong parse(String input) {
        String text = input.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (text.isEmpty()) return OptionalLong.empty();

        long millis;
        Matcher m;
        if (MINUTES.matcher(text).matches()) {
            millis = Math.round(Double.parseDouble(text) * MINUTE);
        } else if ((m = CLOCK.matcher(text)).matches()) {
            millis = number(m.group(1)) * HOUR + number(m.group(2)) * MINUTE + number(m.group(3)) * SECOND;
        } else if ((m = UNITS.matcher(text)).matches()) {
            millis = number(m.group(1)) * HOUR + number(m.group(2)) * MINUTE + number(m.group(3)) * SECOND;
        } else {
            return OptionalLong.empty();
        }
        return millis > 0 && millis <= MAX ? OptionalLong.of(millis) : OptionalLong.empty();
    }

    private static long number(String digits) {
        if (digits == null) return 0;
        return digits.length() > 6 ? Long.MAX_VALUE / HOUR : Long.parseLong(digits);
    }
}
