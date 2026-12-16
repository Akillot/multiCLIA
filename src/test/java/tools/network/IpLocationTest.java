package tools.network;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IpLocationTest {

    @Test
    void parsesSuccessfulAnswer() throws IOException {
        IpLocation location = IpLocation.parse(
                "{\"status\":\"success\",\"country\":\"Ukraine\",\"regionName\":\"Lviv Oblast\",\"city\":\"Lviv\"}");

        assertEquals(new IpLocation("Lviv", "Lviv Oblast", "Ukraine"), location);
        assertEquals("Lviv, Lviv Oblast, Ukraine", location.describe());
    }

    @Test
    void regionIsSkippedWhenItRepeatsTheCity() {
        assertEquals("Kyiv, Ukraine", new IpLocation("Kyiv", "kyiv", "Ukraine").describe());
    }

    @Test
    void emptyRegionIsSkipped() {
        assertEquals("Kyiv, Ukraine", new IpLocation("Kyiv", "", "Ukraine").describe());
    }

    @Test
    void failedAnswerExplainsWhy() {
        IOException e = assertThrows(IOException.class,
                () -> IpLocation.parse("{\"status\":\"fail\",\"message\":\"private range\"}"));

        assertTrue(e.getMessage().contains("private range"), e.getMessage());
    }

    @Test
    void invalidJsonIsAnIoError() {
        assertThrows(IOException.class, () -> IpLocation.parse("not json"));
    }

    @Test
    void reportListsBothAddressesAndThePlace() {
        String report = IpLocation.report("192.168.0.5",
                new IpLocation.Found("203.0.113.7", new IpLocation("Brno", "South Moravian", "Czechia")));

        assertEquals("Local IP: 192.168.0.5\nPublic IP: 203.0.113.7\n"
                + "Location: Brno, South Moravian, Czechia (where the internet provider is, not always where you are)", report);
    }
}
