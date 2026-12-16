package core.ui.pages;

import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsPageSystemInfoTest {

    @Test
    void diskNameHidesTheRootSlash() {
        assertEquals("Disk", SettingsPage.diskName("/"));
        assertEquals("Disk C:", SettingsPage.diskName("C:\\"));
    }

    @Test
    void loadIsShownAsPercentOrUnavailable() {
        assertEquals(String.format("%.2f%%", 12.5), SettingsPage.formatLoad(0.125));
        assertEquals("unavailable", SettingsPage.formatLoad(-1));
    }

    @Test
    void measuredLoadIsAFraction() {
        com.sun.management.OperatingSystemMXBean osBean =
                (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();

        double[] load = SettingsPage.measureCpuLoad(osBean, 200);

        assertTrue(load[0] <= 1.0 && load[1] <= 1.0);
    }

    @Test
    void reportsHaveOneFactPerLine() {
        assertTrue(SettingsPage.memoryReport().startsWith("Memory: "));
        assertTrue(SettingsPage.memoryReport().contains("\nDisk"));
        assertEquals(3, SettingsPage.cpuReport().lines().count());
        assertTrue(SettingsPage.javaReport().startsWith("Java: " + System.getProperty("java.version")));
    }
}
