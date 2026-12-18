package org.tabletest.reporter.support;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

/**
 * Turns a generated page of any format into the HTML a reader of it sees, so a rule can read one
 * thing off every format. An HTML page is parsed as it is; a Markdown page is rendered with
 * CommonMark, and an AsciiDoc page with Asciidoctor, its title shown.
 *
 * <p>Public because the rules built on it live in more than one test package.
 */
public final class RenderedPage {

    private static final Asciidoctor ASCIIDOCTOR = Asciidoctor.Factory.create();
    private static final Parser COMMONMARK = Parser.builder().build();
    private static final HtmlRenderer COMMONMARK_HTML = HtmlRenderer.builder().build();

    private RenderedPage() {}

    /** The body of the page as a reader of the named format sees it. */
    public static Element asHtml(String formatName, String page) {
        String html = switch (formatName) {
            case "html" -> page;
            case "markdown" -> COMMONMARK_HTML.render(COMMONMARK.parse(page));
            case "asciidoc" ->
                ASCIIDOCTOR.convert(
                        page,
                        Options.builder()
                                .safe(SafeMode.SAFE)
                                .attributes(Attributes.builder()
                                        .attribute("showtitle", true)
                                        .build())
                                .build());
            default -> throw new IllegalArgumentException("No reader for the format " + formatName);
        };
        return Jsoup.parse(html).body();
    }
}
