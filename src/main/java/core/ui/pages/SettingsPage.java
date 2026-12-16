package core.ui.pages;

import com.sun.management.OperatingSystemMXBean;
import core.Page;
import core.app.Action;
import core.app.Command;
import core.ui.configs.AppearanceColors;
import core.ui.configs.AppearanceConfigs;
import core.app.Param;
import core.commands.CommandHandler;
import core.external.TrustStore;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.io.File;
import java.util.List;
import java.util.Optional;

import static core.CommandManager.*;
import static core.ui.configs.ApiConfigs.getApiKey;
import static core.ui.configs.ApiConfigs.reloadApiKeys;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.*;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class SettingsPage extends Page {

    public SettingsPage() {
        super("settings", "Settings", "System info, API keys and appearance");
    }

    @Override
    public List<Command> commands() {
        return List.of(
                Command.of("memory", "Memory used by MultiCLIA", SettingsPage::displayMemoryInfo),
                Command.of("cpu", "Processor load", SettingsPage::displayCpuLoad),
                Command.of("colors", "Table of terminal colors", AppearanceConfigs::displayColorTable),
                Command.of("java", "Java version and paths", SettingsPage::displayJavaInfo),
                Command.of("api", "API keys and where to put them", () -> {
                    insertControlChars('n', 1);
                    displayApiSettings();
                    insertControlChars('n', 1);
                }),
                Command.of("trust", "Turn asking before running new apps off or on", SettingsPage::switchTrustAll),
                Command.of("appearance", "Current colors and layout", SettingsPage::displayDesignInfo),
                Command.of("customize", "Change colors and layout", SettingsPage::changeDesign));
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("memory", "Memory and disk space of this computer", List.of(), args -> memoryReport()),
                new Action("cpu", "Processor cores and load", List.of(), args -> cpuReport()),
                new Action("java", "Java version and the operating system", List.of(), args -> javaReport()),
                new Action("appearance", "Current color codes and prompt symbol of the menu", List.of(), args -> AppearanceColors.describe()),
                new Action("color", "Change a menu color: main (accents), layout (text), acceptance (success), rejection (errors)",
                        List.of(Param.required("part", "main, layout, acceptance or rejection"),
                                Param.required("color", "Code 0-255 or a name like green, blue, pink, orange")),
                        args -> AppearanceColors.set(args.require("part"), args.require("color"))).changing(),
                new Action("arrow", "Change the prompt symbol before what you type, > by default",
                        List.of(Param.required("symbol", "1 to 3 characters, e.g. ❯ ➜ λ ▸")),
                        args -> AppearanceColors.setArrow(args.require("symbol"))).changing(),
                new Action("reset-appearance", "Bring back the default colors and layout", List.of(),
                        args -> AppearanceColors.reset()).changing());
    }

    static String memoryReport() {
        OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        long total = osBean.getTotalMemorySize();
        long free = osBean.getFreeMemorySize();
        List<String> lines = new ArrayList<>();
        lines.add("Memory: " + formatMemory(total - free) + " used of " + formatMemory(total));
        for (File root : File.listRoots()) {
            if (root.getTotalSpace() == 0) continue;
            lines.add(diskName(root.getPath()) + ": " + formatMemory(root.getUsableSpace()) + " free of " + formatMemory(root.getTotalSpace()));
        }
        return String.join("\n", lines);
    }

    static String cpuReport() {
        OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        double[] load = measureCpuLoad(osBean, 500);
        return "Cores: " + Runtime.getRuntime().availableProcessors() + "\n"
                + "System load: " + formatLoad(load[0]) + "\n"
                + "MultiCLIA load: " + formatLoad(load[1]);
    }

    static String javaReport() {
        return "Java: " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")\n"
                + "JVM: " + System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version") + "\n"
                + "System: " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " " + System.getProperty("os.arch");
    }


    private static final String[] SETTINGS_ASCII_LOGO = {
            "╔════════════════════════════════════════════════════════════════════╗",
            "║                                                                    ║",
            "║  ███████╗███████╗████████╗████████╗██╗███╗   ██╗ ██████╗ ███████╗  ║",
            "║  ██╔════╝██╔════╝╚══██╔══╝╚══██╔══╝██║████╗  ██║██╔════╝ ██╔════╝  ║",
            "║  ███████╗█████╗     ██║      ██║   ██║██╔██╗ ██║██║  ███╗███████╗  ║",
            "║  ╚════██║██╔══╝     ██║      ██║   ██║██║╚██╗██║██║   ██║╚════██║  ║",
            "║  ███████║███████╗   ██║      ██║   ██║██║ ╚████║╚██████╔╝███████║  ║",
            "║  ╚══════╝╚══════╝   ╚═╝      ╚═╝   ╚═╝╚═╝  ╚═══╝ ╚═════╝ ╚══════╝  ║",
            "║                                                                    ║",
            "╚════════════════════════════════════════════════════════════════════╝"
    };

    private final static String[] JAVA_ASCII_LOGO = {
            getColorText("⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⣠⡇⠀⠀⠀⠀⠀⠀⠀",196),
            getColorText("⠀⠀⠀⠀⠀⠀⠀⠀⢀⣤⣾⠟⠀⣀⣠⠄⠀⠀⠀⠀",196),
            getColorText("⠀⠀⠀⠀⠀⠀⢠⣶⣿⠟⠁⢠⣾⠋⠁⠀⠀⠀⠀⠀",196),
            getColorText("⠀⠀⠀⠀⠀⠀⠹⣿⡇⠀⠀⠸⣿⡄⠀⠀⠀⠀⠀⠀",196),
            getColorText("⠀⠀⠀⠀⠀⠀⠀⠙⠷⡀⠀⠀⢹⠗⠀⠀⠀⠀⠀⠀",196),
            getColorText("⠀⠀⢀⣤⣴⡖⠒⠀⠀⠀⠀⠀⠀⠀⠀⡀⠀⠒⢶⣄",33),
            getColorText("⠀⠀⠈⠙⢛⣻⠿⠿⠿⠟⠛⠛⠛⠋⠉⠀⠀⠀⣸⡿",33),
            getColorText("⠀⠀⠀⠀⠛⠿⣷⣶⣶⣶⣶⣾⠿⠗⠂⠀⢀⠴⠛⠁",33),
            getColorText("⠀⠀⠀⠀⠀⢰⣿⣦⣤⣤⣤⣴⣶⣶⠄⠀⠀⠀⠀⠀",33),
            getColorText("⣀⣤⡤⠄⠀⠀⠈⠉⠉⠉⠉⠉⠀⠀⠀⠀⢀⡀⠀⠀",33),
            getColorText("⠻⣿⣦⣄⣀⣀⣀⣀⣀⣀⣀⣀⣀⣀⣠⣴⠾⠃⠀⢀",33),
            getColorText("⠀⠀⠈⠉⠛⠛⠛⠛⠛⠛⠛⠛⠋⠉⠁⠀⣀⣤⡶⠋",33),
            getColorText("⠀⠀⠀⠀⠐⠒⠀⠠⠤⠤⠤⠶⠶⠚⠛⠛⠉⠀⠀⠀",33)
    };


    @Override
    protected void drawPage() {
        marginBorder(1,2);
        clearTerminal();
        displayLogo(getDefaultTextAlignment(), SETTINGS_ASCII_LOGO);
        insertControlChars('n',1);

        displayListOfCommands();
    }

    private static void switchTrustAll() {
        TrustStore trustStore = CommandHandler.externalApps().trustStore();
        insertControlChars('n', 1);
        try {
            if (trustStore.trustsAll()) {
                trustStore.setTrustAll(false);
                message("Trust all apps: off. New and changed apps will ask before they run.",
                        getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
                return;
            }

            message("Any app in " + CommandHandler.externalApps().appsDir()
                            + " will run without asking and can read and change your files.",
                    getRejectionColor(), getDefaultTextAlignment(), getDefaultDelay(), out::print);
            out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Type yes to turn it on: ");
            boolean confirmed = readLine().trim().equalsIgnoreCase("yes");
            if (confirmed) trustStore.setTrustAll(true);
            message("Trust all apps: " + (confirmed ? "on" : "off"),
                    getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
        } catch (IOException e) {
            message("Error: " + e.getMessage(),
                    getRejectionColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
        }
    }

    static @NotNull String maskApiKey(@NotNull String apiKey) {
        if (apiKey.length() <= 8) return "****";
        return "****" + apiKey.substring(apiKey.length() - 4);
    }

    private static boolean isApiKeyValid(String apiKey) {
        return apiKey != null && !apiKey.isBlank();
    }

    private void displayApiSettings() {
        for (String name : apiKeyNames) {
            Optional<String> key = getApiKey(name);

            if (key.isPresent()) {
                out.println(alignment(getDefaultTextAlignment())
                        + getColor(getLayoutColor()) + name + ": "
                        + getColor(getMainColor()) + maskApiKey(key.get()));
            } else {
                out.println(alignment(getDefaultTextAlignment())
                        + getColor(getLayoutColor()) + name + " is missing or invalid.");
            }
        }

        insertControlChars('n', 1);
        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Do you want to change an API key? ["
                + getColor(getAcceptanceColor()) + "yes" + getColor(getLayoutColor()) + "|" + getColor(getRejectionColor())
                + "no" + getColor(getLayoutColor()) + "]: ");

        String input = readLine().trim().toLowerCase();

        if (input.equals("yes") || input.equals("y")) {
            out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor())
                            + "Enter key name [OPEN_WEATHER_API_KEY | DEEPL_API_KEY]: ");

            String keyName = readLine().trim();

            if (!apiKeyNames.contains(keyName)) {
                insertControlChars('n', 1);
                message("Unknown key name" + getColor(getLayoutColor()) + ". Update cancelled.",
                        getRejectionColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);
                return;
            }

            out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter new API key: ");
            String newKey = readLine().trim();

            if (isApiKeyValid(newKey)) {
                if (!replaceApiKey(keyName, newKey)) return;
                reloadApiKeys();
                insertControlChars('n', 1);
                message("API key updated" + getColor(getLayoutColor()) + ".",
                        getAcceptanceColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);
            } else {
                insertControlChars('n', 1);
                message("Invalid API key" + getColor(getLayoutColor()) + ". Update cancelled.",
                        getRejectionColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);
            }
        }
    }

    private static boolean replaceApiKey(String keyName, String apiKey) {
        try {
            Path path = Paths.get(".env");
            List<String> lines = Files.exists(path) ? Files.readAllLines(path) : new ArrayList<>();
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith(keyName + "=")) {
                    lines.set(i, keyName + "=" + apiKey);
                    found = true;
                    break;
                }
            }
            if (!found) lines.add(keyName + "=" + apiKey);

            Files.write(path, lines);
            return true;
        } catch (IOException e) {
            insertControlChars('n', 1);
            message("Error" + getColor(getLayoutColor()) + " while saving API key: " + e,
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
            return false;
        }
    }

    public static void displayMemoryInfo() {
        Runtime runtime = Runtime.getRuntime();
        long totalJvmMemory = runtime.totalMemory();
        long freeJvmMemory = runtime.freeMemory();
        long usedJvmMemory = totalJvmMemory - freeJvmMemory;

        OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        long totalOsMemory = osBean.getTotalMemorySize();
        long freeOsMemory = osBean.getFreeMemorySize();
        long usedOsMemory = totalOsMemory - freeOsMemory;

        long maxMemory = runtime.maxMemory() / (1024 * 1024 * 1024);
        double usagePercentage = (double) usedOsMemory / totalOsMemory * 100;

        insertControlChars('n', 1);
        message("System Memory Info:",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        message("JVM Memory Statistics",
                getMainColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        message("Used JVM Memory: " + formatMemory(usedJvmMemory),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("Free JVM Memory: " + formatMemory(freeJvmMemory),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("Total JVM Memory: " + formatMemory(totalJvmMemory),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        insertControlChars('n', 1);

        message("ROM Info",
                getMainColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        for (File root : File.listRoots()) {
            if (root.getTotalSpace() == 0) continue;
            message(diskName(root.getPath()) + " " + getColor(getMainColor()) + formatMemory(root.getUsableSpace())
                            + getColor(getLayoutColor()) + " free of " + formatMemory(root.getTotalSpace()),
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
        insertControlChars('n', 1);
    }

    static String diskName(String rootPath) {
        String drive = rootPath.replace("\\", "").replace("/", "");
        return drive.isEmpty() ? "Disk" : "Disk " + drive;
    }

    static double[] measureCpuLoad(com.sun.management.OperatingSystemMXBean osBean, long sampleMillis) {
        osBean.getCpuLoad();
        osBean.getProcessCpuLoad();
        try {
            Thread.sleep(sampleMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new double[]{osBean.getCpuLoad(), osBean.getProcessCpuLoad()};
    }

    static String formatLoad(double load) {
        return load < 0 ? "unavailable" : String.format("%.2f%%", load * 100);
    }

    @Contract(pure = true)
    private static @NotNull String formatMemory(long memoryInBytes) {
        return String.format("%.2f Gi", memoryInBytes / (1024.0 * 1024 * 1024));
    }

    private static void displayCpuLoad() {
        com.sun.management.OperatingSystemMXBean osBean =
                (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        double[] load = measureCpuLoad(osBean, 500);

        insertControlChars('n',1);
        message("System CPU Statistics:", getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        displayCpuInfo();
        message("System CPU Load: "
                        + getColor(getMainColor()) + formatLoad(load[0]),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("Process CPU Load: "
                        + getColor(getMainColor()) + formatLoad(load[1]),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);
    }

    private static void displayCpuInfo() {
        int availableProcessors = Runtime.getRuntime().availableProcessors();

        message("CPU Cores: " + getColor(getMainColor()) + availableProcessors,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);
    }

    private static void displayJavaInfo() {
        insertControlChars('n',1);
        displayLogo(getDefaultTextAlignment(), JAVA_ASCII_LOGO);
        insertControlChars('n',1);

        String javaVersion = System.getProperty("java.version");
        String javaVendor = System.getProperty("java.vendor");
        String osName = System.getProperty("os.name");
        String osVersion = System.getProperty("os.version");
        String osArch = System.getProperty("os.arch");
        String javaHome = System.getProperty("java.home");
        String jvmName = System.getProperty("java.vm.name");
        String jvmVersion = System.getProperty("java.vm.version");

        message("Java Version: " + getColor(getMainColor()) + javaVersion,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        message("Java Vendor: " + getColor(getMainColor()) + javaVendor,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("Java Home: " + getColor(getMainColor()) + javaHome,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        message("JVM Name: " + getColor(getMainColor()) + jvmName,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("JVM Version: " + getColor(getMainColor()) + jvmVersion,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);
    }

    private static void displayDesignInfo(){
        insertControlChars('n',1);
        message("·  Main color code: " + getColor(getMainColor()) + getMainColor(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("·  Layout color code: " + getLayoutColor(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("·  Acceptance color code: " + getColor(getAcceptanceColor()) + getAcceptanceColor(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("·  Rejection color code: " + getColor(getRejectionColor()) + getRejectionColor(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        message("·  Searching arrow: " + getSearchingArrow(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("·  Delay: " + getDefaultDelay(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        message("·  Default logo alignment: " + getDefaultLogoAlignment(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("·  Default text alignment: " + getDefaultTextAlignment(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        message("·  Searching line alignment: " + getSearchingLineAlignment(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);
    }

    private static void changeDesign() {
        insertControlChars('n', 1);
        message("Design customization [enter " + getColor(getMainColor()) + "default"
                        + getColor(getLayoutColor()) + " to apply defaults]:",
                getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);

        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter new main color [0-255]: ");
        String mainColorInput = readLine().trim();

        if (mainColorInput.equalsIgnoreCase("default")) {
            setDefaultValues();
            saveConfig();
            message("Default design applied and saved" + getColor(getLayoutColor()) + ".",
                    getAcceptanceColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
            return;
        }

        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter new layout color [0-255]: ");
        String layoutColorInput = readLine().trim();

        if (layoutColorInput.equalsIgnoreCase("default")) {
            setDefaultValues();
            saveConfig();
            message("Default design applied and saved" + getColor(getLayoutColor()) + ".",
                    getAcceptanceColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
            return;
        }

        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter new acceptance color [0-255]: ");
        String acceptanceColorInput = readLine().trim();

        if (acceptanceColorInput.equalsIgnoreCase("default")) {
            setDefaultValues();
            saveConfig();
            message("Default design applied and saved" + getColor(getLayoutColor()) + ".", getAcceptanceColor(),
                    getDefaultTextAlignment(), getDefaultDelay(), out::println);
            return;
        }

        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter new rejection color [0-255]: ");
        String rejectionColorInput = readLine().trim();

        if (rejectionColorInput.equalsIgnoreCase("default")) {
            setDefaultValues();
            saveConfig();
            message("Default design applied and saved" + getColor(getLayoutColor()) + ".",
                    getAcceptanceColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
            return;
        }

        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter new delay [ms]: ");
        String delayInput = readLine().trim();

        if (delayInput.equalsIgnoreCase("default")) {
            setDefaultValues();
            saveConfig();
            message("Default design applied and saved" + getColor(getLayoutColor()) + ".",
                    getAcceptanceColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
            return;
        }

        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter new searching arrow: ");
        String arrowInput = readLine().trim();

        if (arrowInput.equalsIgnoreCase("default")) {
            setDefaultValues();
            saveConfig();
            message("Default design applied and saved" + getColor(getLayoutColor()) + ".", getAcceptanceColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
            return;
        }

        if (arrowInput.isEmpty()) {
            insertControlChars('n', 1);
            message("Searching arrow cannot be empty" + getColor(getLayoutColor()) + ". Update cancelled.",
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
            return;
        }

        try {
            int mainColor = Integer.parseInt(mainColorInput);
            int layoutColor = Integer.parseInt(layoutColorInput);
            int acceptanceColor = Integer.parseInt(acceptanceColorInput);
            int rejectionColor = Integer.parseInt(rejectionColorInput);
            int delay = Integer.parseInt(delayInput);

            if (isValidColor(mainColor) && isValidColor(layoutColor) && isValidColor(acceptanceColor) && isValidColor(rejectionColor)) {
                config.mainColor = mainColor;
                config.layoutColor = layoutColor;
                config.acceptanceColor = acceptanceColor;
                config.rejectionColor = rejectionColor;
                config.defaultDelay = delay;
                config.searchingArrow = arrowInput;
                saveConfig();
                message("Design updated and saved" + getColor(getLayoutColor()) + ".",
                        getAcceptanceColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
            } else {
                message("Invalid color values" + getColor(getLayoutColor()) + ". Update cancelled.", getRejectionColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
            }
        } catch (NumberFormatException e) {
            message("Invalid input" + getColor(getLayoutColor()) + ". Update cancelled.", getRejectionColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
        }
    }

    private static boolean isValidColor(int colorCode) {
        return colorCode >= 0 && colorCode <= 255;
    }
}
