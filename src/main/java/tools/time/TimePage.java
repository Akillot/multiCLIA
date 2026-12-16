package tools.time;

import core.Page;
import core.app.Command;
import core.app.Action;
import core.app.Param;
import core.ui.input.ConsoleInput;
import org.jetbrains.annotations.NotNull;

import java.time.*;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

import static core.ui.configs.DisplayManager.readLine;
import static core.CommandManager.*;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.clearTerminal;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class TimePage extends Page {

    public TimePage() {
        super("time", "Time", "Clock, calendar and time zones");
    }

    @Override
    public List<Command> commands() {
        return List.of(
                Command.of("now", "Current time and time zone", TimePage::displayCurrentTime),
                Command.of("calendar", "This month", TimePage::displayCalendar),
                Command.of("timer", "Count down minutes, e.g. 5, 1:30, 1h20m", TimePage::runTimer),
                Command.of("stopwatch", "Measure how long something takes", TimePage::runStopwatch),
                Command.of("zone", "Time in another time zone", TimePage::displayCustomTimeZone));
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action(
                "now",
                "Current time, local or in a time zone",
                List.of(Param.optional("zone", "Time zone, e.g. Europe/Paris")),
                args -> args.get("zone")
                        .map(TimeService::nowIn)
                        .orElseGet(TimeService::now)
                        .format(TimeService.ZONED_FORMAT)),
                new Action("calendar", "Calendar of a month, today in [brackets]",
                        List.of(Param.optional("month", "Month like 2026-12. Leave it out for this month")),
                        args -> TimeService.calendar(
                                args.get("month").map(TimeService::month).orElseGet(java.time.YearMonth::now),
                                java.time.LocalDate.now())));
    }


    private static final String[] TIME_ASCII_LOGO = {
            "╔═══════════════════════════════════╗",
            "║                                   ║",
            "║  ████████╗██╗███╗   ███╗███████╗  ║",
            "║  ╚══██╔══╝██║████╗ ████║██╔════╝  ║",
            "║     ██║   ██║██╔████╔██║█████╗    ║",
            "║     ██║   ██║██║╚██╔╝██║██╔══╝    ║",
            "║     ██║   ██║██║ ╚═╝ ██║███████╗  ║",
            "║     ╚═╝   ╚═╝╚═╝     ╚═╝╚══════╝  ║",
            "║                                   ║",
            "╚═══════════════════════════════════╝"
    };


    @Override
    protected void drawPage() {
        marginBorder(1,2);
        clearTerminal();
        displayLogo(getDefaultTextAlignment(),TIME_ASCII_LOGO);
        insertControlChars('n',1);
        displayListOfCommands();
    }

    private static void displayCurrentTime() {
        insertControlChars('n',1);
        message("Current Time: " + getColor(getMainColor()) + getCurrentTime(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("Current Time Zone: " + getColor(getMainColor()) + getCurrentTimeZone(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);
    }

    private static @NotNull String getCurrentTime() {
        return TimeService.now().format(TimeService.LOCAL_FORMAT);
    }

    private static String getCurrentTimeZone() {
        return TimeService.now().getZone().toString();
    }
    private static void runTimer() {
        while (true) {
            insertControlChars('n', 1);
            out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor())
                    + "Minutes [e.g. " + getColor(getMainColor()) + "5" + getColor(getLayoutColor()) + ", "
                    + getColor(getMainColor()) + "1:30" + getColor(getLayoutColor()) + ", "
                    + getColor(getMainColor()) + "1h20m" + getColor(getLayoutColor()) + ", "
                    + getColor(getMainColor()) + "45s" + getColor(getLayoutColor()) + "] or '"
                    + getColor(getMainColor()) + "quit" + getColor(getLayoutColor()) + "' to cancel: ");

            String input = readLine().trim();
            if (exitCheck(input)) return;

            OptionalLong millis = TimerDuration.parse(input);
            if (millis.isEmpty()) {
                message("Not a time" + getColor(getLayoutColor()) + ". Use minutes like 5, or 1:30, 1h20m, 45s. Up to 24 hours.",
                        getRejectionColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);
                continue;
            }
            countDown(millis.getAsLong());
            return;
        }
    }

    private static void countDown(long totalMillis) {
        insertControlChars('n', 1);
        message("Press [" + getColor(getMainColor()) + "Enter" + getColor(getLayoutColor()) + "] to stop.",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);


        long end = System.currentTimeMillis() + totalMillis;
        try {
            while (true) {
                long left = end - System.currentTimeMillis();
                if (left <= 0) break;
                long shown = (left + 999) / 1000;
                out.print("\r\033[2K" + alignment(getDefaultTextAlignment()) + getColor(getLayoutColor())
                        + "Time left: " + getColor(getMainColor()) + clock(shown));
                out.flush();
                if (ConsoleInput.waitForEnter(left - (shown - 1) * 1000)) {
                    out.print("\r\033[1A\033[2K");
                    message("Timer stopped with " + getColor(getMainColor()) + clock(shown)
                                    + getColor(getLayoutColor()) + " left.",
                            getLayoutColor(),
                            getDefaultTextAlignment(),
                            getDefaultDelay(),
                            out::println);
                    return;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        out.print("\r\033[2K\007");
        message("Time is up " + getColor(getAcceptanceColor()) + "✓",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);
    }

    static String clock(long seconds) {
        long h = seconds / 3600;
        long m = seconds % 3600 / 60;
        long s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }

    private static void runStopwatch() {
        insertControlChars('n', 1);
        message("Press [" + getColor(getMainColor()) + "Enter" + getColor(getLayoutColor())
                        + "] to start stopwatch and again to stop:",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        readLine();
        long startTime = System.currentTimeMillis();
        message("Stopwatch: " + getColor(getAcceptanceColor()) + "started",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        readLine();
        double elapsedTime = calculateElapsedTime(startTime);
        message("Stopwatch: " + getColor(getRejectionColor()) + "stopped",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        printElapsedTime(elapsedTime);
    }

    private static double calculateElapsedTime(long startTime) {
        return (System.currentTimeMillis() - startTime) / 1000.0;
    }

    private static void printElapsedTime(double elapsedTime) {
        message("Elapsed Time: " + getColor(getMainColor()) + elapsedTime
                + getColor(getLayoutColor()) + " sec.",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);
    }

    private static void displayCustomTimeZone() {
        insertControlChars('n', 1);

        while (true) {
            out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor())
                    + "Enter a time zone [e.g., " + getColor(getMainColor()) + "Europe"
                    + getColor(getLayoutColor()) + "/" + getColor(getMainColor()) + "Paris"
                    + getColor(getLayoutColor()) + "]: ");

            String inputZone = readLine().trim();

            if (exitCheck(inputZone)) break;

            if (isValidTimeZone(inputZone)) {
                String time = getTimeInZone(inputZone);
                message("Time in " + inputZone + ": " + getColor(getMainColor()) + time
                        + getColor(getLayoutColor()) + ".",
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);
                break;
            } else {
                suggestTimeZones(inputZone);
            }
        }
    }

    private static boolean exitCheck(@NotNull String inputZone) {
        if (inputZone.equalsIgnoreCase("quit")) {
            message("Terminated correctly"
                            + getColor(getLayoutColor()) + ". " + getColor(getMainColor())
                            + "You are in time menu" + getColor(getLayoutColor()) + ".",
                    getMainColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);

            message("\r   Status: " + getColor(getAcceptanceColor()) + "✓",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
            return true;
        }
        return false;
    }

    private static boolean isValidTimeZone(String zoneId) {
        return TimeService.isValidZone(zoneId);
    }

    private static @NotNull String getTimeInZone(String zoneId) {
        return TimeService.nowIn(zoneId).format(TimeService.ZONED_FORMAT);
    }

    private static void suggestTimeZones(String inputZone) {
        message("Invalid time zone: " + inputZone,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        List<String> similarZones = ZoneId.getAvailableZoneIds().stream()
                .filter(zone -> zone.toLowerCase().contains(inputZone.toLowerCase()))
                .sorted()
                .limit(5)
                .toList();

        if (similarZones.isEmpty()) {
            message("No similar time zones found. Please check your input.",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        } else {
            message("Did you mean:",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);

            similarZones.forEach(zone -> message("- " + zone,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println));
        }
    }

    private static void displayCalendar() {
        YearMonth currentMonth = YearMonth.now();

        marginBorder(1, 2);
        out.printf(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "📅 %s %d\n\n",
                currentMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH), currentMonth.getYear());

        message("Mo      Tu      We      Th      Fr      Sa      Su", getLayoutColor(),
                getDefaultLogoAlignment() + 10,getDefaultDelay(),out::println);

        LocalDate firstDayOfMonth = currentMonth.atDay(1);
        int firstDayOfWeekValue = firstDayOfMonth.getDayOfWeek().getValue();


        int initialSpacing = firstDayOfWeekValue - 1;
        int daysInMonth = currentMonth.lengthOfMonth();

        for (int i = 0; i < initialSpacing; i++) {
            out.print(alignment(getDefaultTextAlignment()) + "     ");
        }

        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date = currentMonth.atDay(day);
            boolean isToday = date.equals(LocalDate.now());

            if (isToday) {
                out.printf(alignment(getDefaultTextAlignment()) + getColor(getAcceptanceColor()) + "%-5d", day);
            } else {
                out.printf(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "%-5d", day);
            }

            int dayOfWeekValue = (firstDayOfWeekValue + day - 1) % 7;
            if (dayOfWeekValue == 0 || day == daysInMonth) {
                insertControlChars('n', 1);
            }
        }
        marginBorder(2, 1);
    }
}
