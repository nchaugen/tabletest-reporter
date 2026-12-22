package org.tabletest.reporter.rendering;

import org.junit.jupiter.api.Test;
import org.tabletest.reporter.TemplateEngine;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tabletest.reporter.BuiltInFormat.HTML;

/**
 * Guards the print rules against losing to the screen rules they undo. A media query adds no
 * weight to a selector, so a print rule wins only where its selector weighs as much as the one on
 * screen. The table's frozen cells once kept their place and their shadow on paper, which broke
 * the lines below the first column.
 *
 * <p>Unpublished: an internal consistency check on the stylesheet, not a rule about a report.
 */
class StylesheetPrintTest {

    private static final String PRINT = "@media print {";
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern RULE = Pattern.compile("([^{}]+)\\{([^{}]*)}");

    @Test
    void everyFrozenTableCellIsReleasedByTheSameSelector() {
        List<String> frozen = selectorsOf(screenRules(), "position: sticky");

        assertThat(frozen).isNotEmpty();
        assertThat(selectorsOf(printRules(), "position: static")).containsAll(frozen);
    }

    @Test
    void everyShadowOfATableCellIsDroppedByTheSameSelector() {
        List<String> shadowed = selectorsOf(screenRules(), "box-shadow: ").stream()
                .filter(selector -> selector.endsWith("td:first-child"))
                .toList();

        assertThat(shadowed).isNotEmpty();
        assertThat(selectorsOf(printRules(), "box-shadow: none")).containsAll(shadowed);
    }

    /** The selectors of the rules that make the given declaration, one per comma-separated part. */
    private static List<String> selectorsOf(String rules, String declaration) {
        return RULE.matcher(rules)
                .results()
                .filter(rule -> rule.group(2).contains(declaration))
                .flatMap(rule -> Arrays.stream(rule.group(1).split(",(?![^(]*\\))")))
                .map(selector -> selector.strip().replaceAll("\\s+", " "))
                .toList();
    }

    private static String screenRules() {
        String stylesheet = stylesheet();
        return stylesheet.substring(0, stylesheet.indexOf(PRINT));
    }

    /** The print rules close the stylesheet, so they also come after every screen rule they undo. */
    private static String printRules() {
        String stylesheet = stylesheet();
        return stylesheet.substring(stylesheet.indexOf(PRINT) + PRINT.length());
    }

    private static String stylesheet() {
        Map<String, Object> context = new HashMap<>(Map.of("title", "Specification"));
        String page = new TemplateEngine().renderIndex(HTML, context);
        int start = page.indexOf("<style>") + "<style>".length();
        return COMMENT.matcher(page.substring(start, page.indexOf("</style>", start)))
                .replaceAll("");
    }
}
