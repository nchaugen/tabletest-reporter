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
 * Guards the styles of the link box that a site's script puts in a slot. The README publishes its
 * markup and class names as a contract, so a box a site fills looks like the rest of the page only
 * while the built-in stylesheet keeps a rule for each class.
 *
 * <p>Unpublished: an internal consistency check on the stylesheet, not a rule about a report.
 */
class LinkBoxStylesheetTest {

    /** The class names of the published link-box markup. */
    private static final List<String> LINK_BOX_CLASSES =
            List.of(".site-links", ".site-links-heading", ".site-link-title", ".site-link-detail");

    @Test
    void everyClassOfThePublishedLinkBoxHasARule() {
        String stylesheet = stylesheet();

        assertThat(LINK_BOX_CLASSES)
                .allSatisfy(name -> assertThat(stylesheet).containsPattern(Pattern.quote(name) + "(?![a-z-])[^{]*\\{"));
    }

    @Test
    void anEmptySlotTakesNoSpace() {
        assertThat(stylesheet()).containsPattern("\\.site-slot:empty\\s*\\{\\s*display:\\s*none;");
    }

    private static String stylesheet() {
        Map<String, Object> context = new HashMap<>(Map.of("title", "Specification"));
        String page = new TemplateEngine().renderIndex(HTML, context);
        int start = page.indexOf("<style>") + "<style>".length();
        return page.substring(start, page.indexOf("</style>", start));
    }
}
