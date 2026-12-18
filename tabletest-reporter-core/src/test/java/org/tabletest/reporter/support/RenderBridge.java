package org.tabletest.reporter.support;

import org.tabletest.parser.TableParser;
import org.tabletest.reporter.junit.DeclaredColumnRoles;
import org.tabletest.reporter.junit.TableMetadata;

import java.util.List;
import java.util.Map;

/**
 * Turns the source text of a TableTest table into the render context a real test run would
 * produce, by driving the same path the JUnit extension drives: the TableTest parser builds the
 * table, and the extension's own {@code TableMetadata.toTableTestData(...).toMap()} shapes it for
 * the templates.
 *
 * <p>Rendering tests that build a context by hand instead have to restate the reporter's data
 * shape — including per-type YAML tags — and so can pass while diverging from what a real run
 * emits. Going through the extension's own code removes that risk, and lets a rule state its
 * input as the table a reader would actually write. {@code RenderBridgeFidelityTest} pins the
 * bridge against the YAML a real run writes.
 */
public final class RenderBridge {

    private RenderBridge() {}

    /** The render context for a table written as {@code source}, titled {@code title}. */
    public static Map<String, Object> contextFor(String source, String title) {
        return contextFor(source, title, List.of());
    }

    /**
     * The same, with the given roles declared on the first column, as a parameter annotation such
     * as {@code @Lines} declares them in a real run.
     */
    public static Map<String, Object> contextFor(String source, String title, List<String> firstColumnRoles) {
        return new TableMetadata()
                .withTitle(title)
                .withDeclaredColumnRoles(new DeclaredColumnRoles(Map.of(0, firstColumnRoles)))
                .toTableTestData(TableParser.parse(source))
                .toMap();
    }
}
