package core;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class AppVersion {

    private static final Properties PROPERTIES = load();

    private AppVersion() {}

    public static String number() {
        return PROPERTIES.getProperty("version", "dev");
    }

    public static String name() {
        return PROPERTIES.getProperty("name", "dev");
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream in = AppVersion.class.getResourceAsStream("/version.properties")) {
            if (in != null) properties.load(in);
        } catch (IOException ignored) {
        }
        return properties;
    }
}
