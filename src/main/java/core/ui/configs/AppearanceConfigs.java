package core.ui.configs;

import core.ui.input.ConsoleInput;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.*;
import java.util.Random;

import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class AppearanceConfigs {

    private static final String CONFIG_PATH = "config.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static AppearanceConfigData config = new AppearanceConfigData();

    public static int getDefaultDelay() { return config.defaultDelay; }
    public static int getSearchingLineAlignment() { return config.searchingLineAlignment; }
    public static int getDefaultTextAlignment() { return config.defaultTextAlignment; }
    public static int getDefaultLogoAlignment() { return config.defaultLogoAlignment; }

    public static int getMainColor() { return config.mainColor; }
    public static int getLayoutColor() { return config.layoutColor; }
    public static int getAcceptanceColor() { return config.acceptanceColor; }
    public static int getRejectionColor() { return config.rejectionColor; }

    public static String getSearchingArrow(){ return config.searchingArrow; }

    public static final int DEFAULT_BORDER_WIDTH = 62;

    public static void setMainColor(int color) {
        config.mainColor = color;
        saveConfig();
    }

    public static void loadConfig() {
        File file = new File(CONFIG_PATH);
        if (!file.exists()) {
            setDefaultValues();
            saveConfig();
            return;
        }

        try (Reader reader = new FileReader(file)) {
            AppearanceConfigData loaded = GSON.fromJson(reader, AppearanceConfigData.class);
            if (loaded == null) throw new JsonParseException("file is empty");
            config = loaded;
        } catch (IOException | JsonParseException e) {
            config = new AppearanceConfigData();
            setDefaultValues();
            out.println("Warning: " + CONFIG_PATH + " is unreadable (" + e.getMessage()
                    + "). Using default appearance.");
        }
    }

    public static void saveConfig() {
        try (Writer writer = new FileWriter(CONFIG_PATH)) {
            GSON.toJson(config, writer);
        } catch (IOException e) {
            out.println("Warning: could not save " + CONFIG_PATH + ": " + e.getMessage());
        }
    }

    public static void setDefaultValues() {
        config.defaultDelay = 0;
        config.searchingLineAlignment = 48;
        config.defaultTextAlignment = 58;
        config.defaultLogoAlignment = 48;

        config.color1 = 219;
        config.color2 = 183;
        config.color3 = 147;
        config.color4 = 218;
        config.color5 = 182;
        config.color6 = 218;

        config.mainColor = 147;
        config.layoutColor = 15;
        config.acceptanceColor = 46;
        config.rejectionColor = 160;

        config.searchingArrow = "> ";
    }

    public static final String RESET = "\033[0m";
    public static final String UNDERLINE = "\033[4m";

    @Contract(pure = true)
    public static @NotNull String getColorText(String text, int color) {
        if (color < 0 || color > 255) {
            throw new IllegalArgumentException("Color code must be between 0 and 255");
        }
        return getColor(color) + text + RESET;
    }

    @Contract(pure = true)
    public static @NotNull String getColor(int colorCode) {
        return "\033[38;5;" + colorCode + "m";
    }

    @Contract(pure = true)
    public static @NotNull String getBackColor(int colorCode) {
        return "\033[48;5;" + colorCode + "m";
    }

    public static @NotNull String getRandomColor() {
        Random rand = new Random();
        int colorCode = rand.nextInt(256);
        return getColor(colorCode);
    }

    public static @NotNull String getRangedRandomBackColor(int origin, int bound) {
        Random rand = new Random();
        int colorCode = 0;
        if (origin < bound && bound <= 256 && bound >= 0 && origin > 0) {
            colorCode = rand.nextInt(origin, bound);
        }
        return getBackColor(colorCode);
    }

    public static @NotNull String getRangedRandomColor(int origin, int bound) {
        Random rand = new Random();
        int colorCode = 0;
        if (origin < bound && bound <= 256 && bound >= 0 && origin > 0) {
            colorCode = rand.nextInt(origin, bound);
        }
        return getColor(colorCode);
    }

    public static @NotNull String getRandomBackColor() {
        Random rand = new Random();
        int colorCode = rand.nextInt(256);
        return getBackColor(colorCode);
    }

    public static final int MAX_CONTENT_WIDTH = 106;

    public static int contentWidth() {
        return contentWidth(ConsoleInput.terminalWidth());
    }

    static int contentWidth(int terminalWidth) {
        if (terminalWidth <= 0) return MAX_CONTENT_WIDTH;
        return Math.max(1, Math.min(MAX_CONTENT_WIDTH, terminalWidth - 2));
    }

    public static void border() {
        message("━".repeat(contentWidth()),
                getLayoutColor(),
                DEFAULT_BORDER_WIDTH,
                0,
                out::print);
    }

    public static void marginBorder(int upperSide, int lowerSide) {
        if (upperSide >= 0 && lowerSide >= 0) {
            insertControlChars('n', upperSide);
            border();
            insertControlChars('n', lowerSide);
        }
        else{
            message("Negative amount",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        }
    }

    @Contract(pure = true)
    public static void displayColorTable() {
        printColorRange(0, getLayoutColor());
        printColorBlock();
        printColorRange(232, 255);
    }

    @Contract(pure = true)
    private static void printColorRange(int start, int end) {
        out.println(RESET);
        for (int i = start; i <= end; i++) {
            out.print(getColor(labelColor(i)) + getBackColor(i)
                    + tableAlignment() + " " + i + " " + RESET);
            if ((i - start + 1) % 8 == 0) insertControlChars('n',2);
        }
    }

    @Contract(pure = true)
    private static void printColorBlock() {
        int columns = 6;
        int rows = (231 - 16 + 1) / columns;

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < columns; col++) {
                int colorCode = 16 + row + col * rows;
                out.print(getColor(labelColor(colorCode)) + getBackColor(colorCode)
                        + tableAlignment() + " " + colorCode + " " + RESET);
            }
            if(row == 11){
                insertControlChars('n',1);
            }
            insertControlChars('n', 1);
        }
    }

    private static final int[][] BASIC_COLORS = {
            {0, 0, 0}, {128, 0, 0}, {0, 128, 0}, {128, 128, 0}, {0, 0, 128}, {128, 0, 128}, {0, 128, 128}, {192, 192, 192},
            {128, 128, 128}, {255, 0, 0}, {0, 255, 0}, {255, 255, 0}, {0, 0, 255}, {255, 0, 255}, {0, 255, 255}, {255, 255, 255}};
    private static final int[] CUBE_LEVELS = {0, 95, 135, 175, 215, 255};

    static int labelColor(int background) {
        return isLight(background) ? 0 : getLayoutColor();
    }

    static boolean isLight(int color) {
        if (color >= 16 && color < 232) return (color - 16) / 6 % 6 >= 2;
        int[] rgb = rgbOf(color);
        return 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2] > 150;
    }

    static int[] rgbOf(int color) {
        if (color < 16) return BASIC_COLORS[color];
        if (color < 232) {
            int index = color - 16;
            return new int[]{CUBE_LEVELS[index / 36], CUBE_LEVELS[index / 6 % 6], CUBE_LEVELS[index % 6]};
        }
        int grey = 8 + (color - 232) * 10;
        return new int[]{grey, grey, grey};
    }

    @Contract(pure = true)
    private static @NotNull String tableAlignment() {
        return " ".repeat(Math.max(0, 4));
    }
}