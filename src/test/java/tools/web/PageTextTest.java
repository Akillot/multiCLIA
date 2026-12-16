package tools.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageTextTest {

    private static final String PAGE = """
            <!doctype html><html><head><title>News &amp; more</title>
            <style>body { color: red }</style><script>alert("x")</script></head>
            <body><nav><a href="/">Home</a></nav>
            <article><h1>Big   story</h1><p>First&nbsp;line &mdash; ok.</p><!-- hidden -->
            <ul><li>one</li><li>two &#x1F642;</li></ul>
            <table><tr><td>a</td><td>b</td></tr></table></article>
            <footer>© footer</footer></body></html>""";

    @Test
    void keepsTheArticleTextOnly() {
        assertEquals("News & more", PageText.title(PAGE));
        assertEquals("Big story\n\nFirst line — ok.\n• one\n• two 🙂\na | b", PageText.text(PAGE));
    }

    @Test
    void usesTheBodyWithoutAnArticle() {
        assertEquals("Hello\nworld", PageText.text("<html><body><div>Hello</div><script>x()</script><p>world</p></body></html>"));
        assertEquals("plain", PageText.text("plain"));
    }

    @Test
    void decodesEntities() {
        assertEquals("<a> \"b\" & 'c' ©", PageText.decode("&lt;a&gt; &quot;b&quot; &amp; &#39;c&#39; &copy;"));
        assertEquals("&unknown;", PageText.decode("&unknown;"));
    }

    @Test
    void describeShowsTitleAddressAndText() throws Exception {
        String text = WebReader.describe(200, URI.create("https://site.test/a"), "text/html; charset=windows-1251",
                "<title>Привет</title><body><p>мир</p></body>".getBytes(Charset.forName("windows-1251")));

        assertEquals("Привет\nhttps://site.test/a\n\nмир", text);
    }

    @Test
    void describeRefusesErrorsAndFiles() {
        assertThrows(IOException.class, () -> WebReader.describe(404, URI.create("https://x.test"), "text/html", new byte[0]));
        IOException error = assertThrows(IOException.class,
                () -> WebReader.describe(200, URI.create("https://x.test/a.zip"), "application/zip", new byte[]{1}));
        assertTrue(error.getMessage().contains("is not a web page"), error.getMessage());
    }

    @Test
    void describeKeepsPlainTextAndCutsLongPages() throws Exception {
        assertEquals("https://x.test\n\n{\"a\":1}",
                WebReader.describe(200, URI.create("https://x.test"), "application/json", "{\"a\":1}".getBytes(StandardCharsets.UTF_8)));

        String long_ = WebReader.describe(200, URI.create("https://x.test"), "text/plain",
                "x".repeat(WebReader.MAX_TEXT + 5).getBytes(StandardCharsets.UTF_8));
        assertTrue(long_.endsWith("… (cut, " + (WebReader.MAX_TEXT + 5) + " characters in all)"), long_.substring(long_.length() - 50));
    }
}
