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
 * Guards the built-in stylesheet against restyling a hosting site's header or footer. The
 * stylesheet is in no cascade layer, so each of its rules wins over every rule a site keeps in a
 * layer, such as Tailwind's classes. A rule that starts from a bare element ({@code a},
 * {@code table}) therefore reaches the site's own elements as well, which is how the reporter's
 * link colour once turned a site's navigation bar teal.
 *
 * <p>Unpublished: an internal consistency check on the stylesheet, not a rule about a report.
 */
class StylesheetScopeTest {

    /** The report's own parts. A rule that starts here cannot reach a site's header or footer. */
    private static final String REPORT_PARTS = ":where(main, .sidebar, .nav-backdrop, .key-help)";

    /** The page-level rules, which the reporter keeps on purpose: the tokens, the margin and the paper. */
    private static final List<String> PAGE_LEVEL = List.of(":root", "body", "main");

    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern RULE = Pattern.compile("([^{}]+)\\{[^{}]*}");
    private static final Pattern COMBINATOR = Pattern.compile("[\\s>+~]");
    private static final Pattern CLASS_ID_OR_ATTRIBUTE = Pattern.compile("[.#\\[]");

    @Test
    void everyRuleStartsFromAPartOfTheReport() {
        List<String> unscoped = selectors().stream()
                .filter(selector -> !startsFromThePage(selector))
                .filter(selector -> !startsFromAReportClass(selector))
                .filter(selector -> !selector.startsWith(REPORT_PARTS))
                .toList();

        assertThat(unscoped)
                .as("rules that can reach a hosting site's elements")
                .isEmpty();
    }

    private static boolean startsFromThePage(String selector) {
        return PAGE_LEVEL.stream().anyMatch(page -> selector.equals(page) || selector.startsWith(page + ":"));
    }

    private static boolean startsFromAReportClass(String selector) {
        String firstCompound = COMBINATOR.split(selector, 2)[0];
        return CLASS_ID_OR_ATTRIBUTE.matcher(firstCompound).find();
    }

    /** Every selector of every rule, at rule level or inside an at-rule, one per comma-separated part. */
    private static List<String> selectors() {
        String stylesheet = COMMENT.matcher(stylesheet()).replaceAll("");
        return RULE.matcher(stylesheet)
                .results()
                .map(rule -> rule.group(1).strip())
                .filter(selector -> !selector.startsWith("@"))
                .flatMap(selector -> Arrays.stream(selector.split(",(?![^(]*\\))")))
                .map(part -> part.strip().replaceAll("\\s+", " "))
                .toList();
    }

    private static String stylesheet() {
        Map<String, Object> context = new HashMap<>(Map.of("title", "Specification"));
        String page = new TemplateEngine().renderIndex(HTML, context);
        int start = page.indexOf("<style>") + "<style>".length();
        return page.substring(start, page.indexOf("</style>", start));
    }
}
