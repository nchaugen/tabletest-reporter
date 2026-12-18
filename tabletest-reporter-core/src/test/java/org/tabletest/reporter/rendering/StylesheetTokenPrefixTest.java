package org.tabletest.reporter.rendering;

import org.junit.jupiter.api.Test;
import org.tabletest.reporter.TemplateEngine;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tabletest.reporter.BuiltInFormat.HTML;

/**
 * Guards the report against a hosting site's custom properties. A site's stylesheet loads after
 * the reporter's style, so a site rule such as {@code :root { --accent: red }} would restyle the
 * report if the reporter read {@code --accent}. The reporter therefore reads only names with the
 * prefix {@code --tt-}, and keeps the names it published in 1.6.0 as aliases a site can read.
 *
 * <p>Unpublished: an internal consistency check on the stylesheet, not a rule about a report.
 */
class StylesheetTokenPrefixTest {

    private static final String PREFIX = "--tt-";

    /** The names the 1.6.0 README published. A site may read them until 2.0. */
    private static final List<String> PUBLISHED_IN_1_6 = List.of(
            "--paper",
            "--raised",
            "--ink",
            "--ink-soft",
            "--rule",
            "--rule-strong",
            "--accent",
            "--accent-wash",
            "--pass",
            "--fail",
            "--fail-wash",
            "--marker",
            "--shade",
            "--font-sans",
            "--font-mono");

    private static final Pattern READ = Pattern.compile("var\\((--[a-z-]+)");

    @Test
    void everyCustomPropertyTheStylesheetReadsCarriesThePrefix() {
        List<String> unprefixed = READ.matcher(stylesheet())
                .results()
                .map(read -> read.group(1))
                .filter(name -> !name.startsWith(PREFIX))
                .distinct()
                .toList();

        assertThat(unprefixed)
                .as("custom properties a site's own rule could set")
                .isEmpty();
    }

    @Test
    void everyNamePublishedIn16ReadsItsPrefixedToken() {
        String stylesheet = stylesheet();

        assertThat(PUBLISHED_IN_1_6)
                .allSatisfy(
                        name -> assertThat(stylesheet).contains(name + ": var(" + PREFIX + name.substring(2) + ");"));
    }

    private static String stylesheet() {
        Map<String, Object> context = new HashMap<>(Map.of("title", "Specification"));
        String page = new TemplateEngine().renderIndex(HTML, context);
        int start = page.indexOf("<style>") + "<style>".length();
        return page.substring(start, page.indexOf("</style>", start));
    }
}
