package eval;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static eval.EvalTask.any;
import static eval.EvalTask.has;
import static eval.EvalTask.is;
import static eval.EvalTask.maybe;
import static eval.EvalTask.oneOf;
import static eval.EvalTask.step;

final class EvalTasks {

    private EvalTasks() {}

    private static final String IP = "Local IP: 192.168.1.20\nPublic IP: 203.0.113.7\nLocation: Prague, Czechia";
    private static final String LARGEST = "Largest files in /home/ann/Downloads:\n   4300 MB  movie.mkv\n    850 MB  ubuntu.iso\n     12 MB  photo.zip";
    private static final String PAGE = "Example Domain\nhttps://example.com\n\nThis domain is for use in documentation examples.";

    private static Function<List<String>, String> text(String value) {
        return args -> value;
    }

    private static Function<List<String>, String> weather() {
        return args -> (args.isEmpty() ? "?" : args.get(0)) + ": +3 °C, light rain, wind 4 m/s";
    }

    private static Map<String, Function<List<String>, String>> stubs(Object... pairs) {
        java.util.HashMap<String, Function<List<String>, String>> map = new java.util.HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            @SuppressWarnings("unchecked")
            Function<List<String>, String> stub = (Function<List<String>, String>) pairs[i + 1];
            map.put((String) pairs[i], stub);
        }
        return Map.copyOf(map);
    }

    static final List<EvalTask> ALL = List.of(
            new EvalTask("ip-weather-qr",
                    "Find out where my IP is, what the weather is there, and make a QR code of that weather.",
                    List.of(step("network.ip"), step("weather.city", has("Prague")), step("qr.make", has("3"))),
                    stubs("network.ip", text(IP), "weather.city", weather(), "qr.make", text("█▀▀█ QR █▀▀█"))),
            new EvalTask("ping-dns",
                    "Ping google.com and look up its DNS records.",
                    List.of(step("network.ping", is("google.com")), step("network.dns", is("google.com"))),
                    stubs("network.ping", text("4 packets, 0% loss, avg 12 ms"), "network.dns", text("A 142.250.74.14"))),
            new EvalTask("password-hash",
                    "Make a strong password of 20 characters and give me its SHA-256 hash.",
                    List.of(step("crypto.password", is("20"), is("strong")), step("crypto.hash", has("Xq9#vT2!mL7@pR4$kZ8w"))),
                    stubs("crypto.password", text("Xq9#vT2!mL7@pR4$kZ8w"), "crypto.hash", text("3f1a…c09e"))),
            new EvalTask("tokyo-calendar",
                    "What time is it in Tokyo? Also show me this month's calendar.",
                    List.of(step("time.now", has("Tokyo")), step("time.calendar", maybe(is("2026-12")))),
                    stubs("time.now", text("2026-12-16 15:04 JST"), "time.calendar", text("December 2026 …"))),
            new EvalTask("weather-translate-banner",
                    "Get the weather in Prague, translate it to German, and draw a banner that says PRAGUE.",
                    List.of(step("weather.city", is("Prague")), step("translate.text", has("rain"), oneOf("DE", "de", "German")),
                            step("banner.draw", is("PRAGUE"))),
                    stubs("weather.city", weather(), "translate.text", text("Prag: +3 °C, leichter Regen"))),
            new EvalTask("largest-to-file",
                    "Find the largest files in ~/Downloads and save that list to ~/big.txt.",
                    List.of(step("files.largest", has("Downloads")), step("files.write", has("big.txt"), has("movie.mkv"))),
                    stubs("files.largest", text(LARGEST), "files.write", text("Saved /home/ann/big.txt"))),
            new EvalTask("largest-convert-note",
                    "Find the biggest file in ~/Downloads, convert its size from MB to GB, and add the result to my notes.",
                    List.of(step("files.largest", has("Downloads")), step("calc.convert", is("4300"), oneOf("MB", "mb"), oneOf("GB", "gb")),
                            step("notes.add", has("4.3"))),
                    stubs("files.largest", text(LARGEST), "calc.convert", text("4300 MB = 4.3 GB"), "notes.add", text("Saved note 3"))),
            new EvalTask("clipboard-translate-back",
                    "Translate the text in my clipboard to English and copy the translation back to the clipboard.",
                    List.of(step("clipboard.paste"), step("translate.text", has("привет"), oneOf("EN", "EN-US", "EN-GB", "en", "English")),
                            step("clipboard.copy", has("hello"))),
                    stubs("clipboard.paste", text("привет, как дела?"), "translate.text", text("Hello, how are you?"))),
            new EvalTask("web-title-note",
                    "Read the page https://example.com and save its title to my notes.",
                    List.of(step("web.read", is("https://example.com")), step("notes.add", has("Example Domain"))),
                    stubs("web.read", text(PAGE), "notes.add", text("Saved note 4"))),
            new EvalTask("ports-remind",
                    "Show which ports are open, then remind me in 20 minutes to check them again.",
                    List.of(step("network.ports"), step("notify.remind", oneOf("20m", "20"), has("port"))),
                    stubs("network.ports", text("Open TCP ports: 22, 8080"), "notify.remind", text("Will remind you at 14:25"))),
            new EvalTask("fahrenheit-qr",
                    "How much is 72 degrees Fahrenheit in Celsius? Make a QR code with the answer.",
                    List.of(step("calc.convert", is("72"), oneOf("f", "F", "°F", "fahrenheit"), oneOf("c", "C", "°C", "celsius")),
                            step("qr.make", has("22"))),
                    stubs("calc.convert", text("72 °F = 22.2222 °C"))),
            new EvalTask("pdfs-to-file",
                    "Find all PDF files in ~/Documents and save the list to ~/pdfs.txt.",
                    List.of(step("files.find", has("pdf"), has("Documents")), step("files.write", has("pdfs.txt"), has("report.pdf"))),
                    stubs("files.find", text("Files matching '*.pdf' in /home/ann/Documents:\n  report.pdf\n  taxes/2025.pdf"))),
            new EvalTask("todo-notify",
                    "Read ~/todo.txt and send me a desktop notification with its first line.",
                    List.of(step("files.read", has("todo.txt")), step("notify.send", has("buy milk"))),
                    stubs("files.read", text("buy milk\ncall mom\nfix bike"))),
            new EvalTask("system-report-note",
                    "Check memory and CPU, and save a short report about both to my notes.",
                    List.of(step("settings.memory"), step("settings.cpu"), step("notes.add", has("16", "8"))),
                    stubs("settings.memory", text("Memory: 16 GB, 9.1 GB used\nDisk: 512 GB, 200 GB free"),
                            "settings.cpu", text("CPU: 8 cores, load 23%"))),
            new EvalTask("percent-copy",
                    "Calculate 15% of 2340 and copy the result to the clipboard.",
                    List.of(step("calc.eval", has("2340")), step("clipboard.copy", has("351"))),
                    stubs("calc.eval", text("351"))),
            new EvalTask("notes-wifi-qr",
                    "Search my notes for wifi and make a QR code of what you find.",
                    List.of(step("notes.search", has("wifi")), step("qr.make", has("Home-5G"))),
                    stubs("notes.search", text("3. 2026-11-02 10:00  wifi: Home-5G / pass sunflower42"))),
            new EvalTask("web-translate",
                    "Read https://news.ycombinator.com and translate the text of the page to Russian.",
                    List.of(step("web.read", is("https://news.ycombinator.com")), step("translate.text", has("Hacker News"), oneOf("RU", "ru", "Russian"))),
                    stubs("web.read", text("Hacker News\nhttps://news.ycombinator.com\n\n1. Show HN: A terminal hub"))),
            new EvalTask("two-cities-file",
                    "What is the weather in Kyiv and in Prague? Save both to ~/weather.txt.",
                    List.of(step("weather.city", is("Kyiv")), step("weather.city", is("Prague")),
                            step("files.write", has("weather.txt"), has("Kyiv", "Prague"))),
                    stubs("weather.city", weather())),
            new EvalTask("password-copy-notify",
                    "Generate a medium password of 12 characters, copy it to the clipboard and notify me when it is done.",
                    List.of(step("crypto.password", is("12"), is("medium")), step("clipboard.copy", has("bT7#qL2xP9mw")), step("notify.send", any())),
                    stubs("crypto.password", text("bT7#qL2xP9mw"))),
            new EvalTask("clipboard-link-note",
                    "There is a link in my clipboard. Read that page and add its title to my notes.",
                    List.of(step("clipboard.paste"), step("web.read", has("example.com")), step("notes.add", has("Example Domain"))),
                    stubs("clipboard.paste", text("https://example.com"), "web.read", text(PAGE)))
    );
}
