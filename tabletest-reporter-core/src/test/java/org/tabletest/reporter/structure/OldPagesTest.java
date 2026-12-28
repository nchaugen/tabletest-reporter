package org.tabletest.reporter.structure;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.support.PublishedReport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The rules for a report that is written into the folder of an earlier one. */
@DisplayName("Old pages")
@Description("""
        A report is often written into a folder that holds the last report. A page of the last report
        can then have no place in the new one, because its test has a new name, is gone, did not run,
        or is excluded from the report.
        """)
class OldPagesTest {

    private static final String NO_SIDECAR = "";

    @TempDir
    Path workingDir;

    @DisplayName("Deletes the pages that the new report does not have")
    @Description("""
            The reporter knows the pages of the last report from its tabletest-pages.json. The tables are
            those with results in each run, and the excluded page is named by publish.exclude in
            tabletest-reporter.yaml for the new report.
            """)
    @TableTest("""
        Scenario                  | Tables in the last report            | Tables now                           | Excluded now | Pages deleted?
        The same tables           | [shop.Order#total, shop.Order#items] | [shop.Order#total, shop.Order#items] |              | []
        A new table               | [shop.Order#total]                   | [shop.Order#total, shop.Order#items] |              | []
        A table with a new name   | [shop.Order#total, shop.Order#items] | [shop.Order#total, shop.Order#goods] |              | [order/items.html]
        A test class that is gone | [shop.Order#total, shop.Stock#count] | [shop.Order#total]                   |              | [stock/count.html, stock/index.html]
        A table that is excluded  | [shop.Order#total, shop.Order#items] | [shop.Order#total, shop.Order#items] | order/items  | [order/items.html]
        No results for any table  | [shop.Order#total]                   | []                                   |              | []
        """)
    void deletesThePagesThatTheNewReportDoesNotHave(
            List<String> tablesInTheLastReport, List<String> tablesNow, String excludedNow, List<String> pagesDeleted) {
        Path folder = workingDir.resolve("report");
        PublishedReport.writeInto(folder, "html", false, NO_SIDECAR, tablesInTheLastReport, workingDir);
        List<String> before = PublishedReport.filesIn(folder);

        PublishedReport.writeInto(folder, "html", false, excluding(excludedNow), tablesNow, workingDir);

        List<String> after = PublishedReport.filesIn(folder);
        assertThat(before.stream().filter(file -> !after.contains(file)).toList())
                .isEqualTo(pagesDeleted);
    }

    @DisplayName("Keeps every file that is not a page of the last report")
    @Description("""
            The last report is in HTML and has a page for each of the tables total and items. The file is
            put beside those pages. The new report is in HTML too, and has no table items.
            """)
    @TableTest("""
        Scenario                    | File in the folder | Kept?
        An old page of the reporter | order/items.html   | false
        A page of your own          | order/notes.html   | true
        A page in another format    | order/items.md     | true
        A stylesheet of your own    | site.css           | true
        """)
    void keepsEveryFileThatIsNotAPageOfTheLastReport(String file, boolean kept) throws IOException {
        Path folder = workingDir.resolve("report");
        PublishedReport.writeInto(
                folder, "html", false, NO_SIDECAR, List.of("shop.Order#total", "shop.Order#items"), workingDir);
        Files.writeString(folder.resolve(file), "any text");

        PublishedReport.writeInto(folder, "html", false, NO_SIDECAR, List.of("shop.Order#total"), workingDir);

        assertThat(Files.exists(folder.resolve(file))).isEqualTo(kept);
    }

    @Test
    void removes_a_folder_that_holds_no_file_any_more() {
        Path folder = workingDir.resolve("report");
        PublishedReport.writeInto(
                folder, "html", false, NO_SIDECAR, List.of("shop.Order#total", "shop.Stock#count"), workingDir);

        PublishedReport.writeInto(folder, "html", false, NO_SIDECAR, List.of("shop.Order#total"), workingDir);

        assertThat(folder.resolve("stock")).doesNotExist();
    }

    @Test
    void keeps_the_page_of_a_class_whose_tables_were_places_on_it() {
        Path folder = workingDir.resolve("report");
        List<String> tables = List.of("shop.Order#total", "shop.Order#items");
        PublishedReport.writeInto(folder, "html", false, "pagePer: class\n", tables, workingDir);

        PublishedReport.writeInto(folder, "html", false, "pagePer: class\n", tables.subList(0, 1), workingDir);

        assertThat(folder.resolve("order/index.html")).exists();
    }

    @Test
    void leaves_one_page_and_no_list_when_the_new_report_is_a_single_file() {
        Path folder = workingDir.resolve("report");
        List<String> tables = List.of("shop.Order#total");
        PublishedReport.writeInto(folder, "html", false, NO_SIDECAR, tables, workingDir);

        PublishedReport.writeInto(folder, "html", true, NO_SIDECAR, tables, workingDir);

        assertThat(PublishedReport.filesIn(folder))
                .filteredOn(file -> file.endsWith(".html") || file.endsWith(".json"))
                .containsExactly("index.html");
    }

    @Test
    void never_deletes_a_file_outside_the_folder_of_the_report() throws IOException {
        Path outside = Files.writeString(workingDir.resolve("mine.html"), "any text");
        Path folder = Files.createDirectories(workingDir.resolve("report"));
        Files.writeString(
                folder.resolve("tabletest-pages.json"), "{\"version\": 1, \"pages\": [{\"href\": \"../mine.html\"}]}");

        PublishedReport.writeInto(folder, "html", false, NO_SIDECAR, List.of("shop.Order#total"), workingDir);

        assertThat(outside).exists();
    }

    @Test
    void writes_the_report_when_the_last_list_is_not_readable() throws IOException {
        Path folder = Files.createDirectories(workingDir.resolve("report"));
        Files.writeString(folder.resolve("tabletest-pages.json"), "{ not a list");

        PublishedReport.writeInto(folder, "html", false, NO_SIDECAR, List.of("shop.Order#total"), workingDir);

        assertThat(folder.resolve("order/total.html")).exists();
    }

    private static String excluding(String page) {
        return page == null ? NO_SIDECAR : "publish:\n  exclude:\n    - " + page + "\n";
    }
}
