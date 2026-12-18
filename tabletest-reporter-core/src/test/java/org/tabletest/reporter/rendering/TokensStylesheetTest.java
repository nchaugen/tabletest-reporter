package org.tabletest.reporter.rendering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.reporter.TemplateEngine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tabletest.reporter.BuiltInFormat.HTML;

/**
 * Guards tabletest-tokens.css against drifting from the palette each page carries inline. The file
 * writes a colour as {@code light-dark(light, dark)}, so it follows a site's colour scheme; the pages
 * keep their selector blocks, so a page does not need a 2024 browser. The two forms hold the same
 * values only because this test compares them.
 *
 * <p>Unpublished: an internal consistency check on the stylesheet, not a rule about a report.
 */
class TokensStylesheetTest {

    private static final Pattern DECLARATION = Pattern.compile("(--tt-[a-z-]+):\\s*([^;]+);");

    private static final String LIGHT = ":root {";
    private static final String DARK_BY_CHOICE = ":root[data-theme=\"dark\"] {";

    @Test
    void everyColourInTheFileHoldsThePagesLightAndDarkValue() {
        Map<String, String> light = declarationsIn(blockAfter(pageStylesheet(), LIGHT));
        Map<String, String> dark = declarationsIn(blockAfter(pageStylesheet(), DARK_BY_CHOICE));
        Map<String, String> file = declarationsIn(blockAfter(tokensFile(), LIGHT));

        Map<String, String> expected = new LinkedHashMap<>();
        light.forEach((name, value) -> expected.put(
                name, dark.containsKey(name) ? "light-dark(" + value + ", " + dark.get(name) + ")" : value));

        assertThat(file).containsExactlyEntriesOf(expected);
    }

    @Test
    void aTokensTemplateInYourTemplateDirectoryReplacesTheFile(@TempDir Path templates) throws IOException {
        Files.writeString(templates.resolve("tokens.css.peb"), ":root { --tt-paper: white; }\n");

        assertThat(new TemplateEngine(templates).renderTokens()).isEqualTo(":root { --tt-paper: white; }\n");
    }

    private static Map<String, String> declarationsIn(String block) {
        Map<String, String> declarations = new LinkedHashMap<>();
        DECLARATION
                .matcher(block)
                .results()
                .forEach(result ->
                        declarations.put(result.group(1), result.group(2).strip()));
        return declarations;
    }

    /** The declarations between a selector's opening brace and its closing one. */
    private static String blockAfter(String stylesheet, String selector) {
        int opening = stylesheet.indexOf(selector);
        assertThat(opening).as("stylesheet has no %s block", selector).isNotNegative();
        int start = opening + selector.length();
        return stylesheet.substring(start, stylesheet.indexOf('}', start));
    }

    private static String tokensFile() {
        return new TemplateEngine().renderTokens();
    }

    private static String pageStylesheet() {
        Map<String, Object> context = new HashMap<>(Map.of("title", "Specification"));
        String page = new TemplateEngine().renderIndex(HTML, context);
        int start = page.indexOf("<style>");
        return page.substring(start, page.indexOf("</style>", start));
    }
}
