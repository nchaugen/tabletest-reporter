package org.tabletest.reporter;

import org.tabletest.junit.TableTest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Unpublished: the status words and the optional keys, which the published fixture cannot show
// because it has no results and no variant.
class PagesManifestTest {

    @TableTest("""
        Scenario        | Row Results   | Status?
        No results      | []            | none
        All rows passed | [true, true]  | pass
        One row failed  | [true, false] | fail
        """)
    void writesEachPagesStatus(List<Boolean> rowResults, String status) {
        List<Map<String, Object>> results = rowResults.stream()
                .map(passed -> Map.<String, Object>of("passed", passed))
                .toList();
        TableNode table = new TableNode("t", "/t", Map.of("rowResults", results), "pkg.T#t", null);

        assertThat(tableEntryOf(table).get("status")).isEqualTo(status);
    }

    @TableTest("""
        Scenario              | Test ID | Variant  | Keys?
        A test with a variant | pkg.T#t | iPad Air | [kind, id, path, href, title, status, variant]
        A plain test          | pkg.T#t |          | [kind, id, path, href, title, status]
        No method name        |         |          | [kind, path, href, title, status]
        """)
    void writesAnIdAndAVariantOnlyWhereThePageHasThem(String testId, String variant, List<String> keys) {
        TableNode table = new TableNode("t", "/t", Map.of(), testId, variant);

        assertThat(tableEntryOf(table).keySet()).containsExactlyElementsOf(keys);
    }

    private static Map<String, Object> tableEntryOf(TableNode table) {
        IndexNode root = new IndexNode(null, "", null, List.of(table));
        return PagesManifest.ofPages(root, BuiltInFormat.HTML, PageLayout.of(root, BuiltInFormat.HTML, PagePer.TABLE))
                .pages()
                .getLast();
    }
}
