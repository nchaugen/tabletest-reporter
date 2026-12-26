package org.tabletest.reporter.changes;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.EarlierRuns;
import org.tabletest.reporter.ReportConfigurationResolver;
import org.tabletest.reporter.ReportOptions;
import org.tabletest.reporter.TableTestReporter;
import org.tabletest.reporter.junit.Lines;
import org.tabletest.reporter.support.PublishedPagesManifest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The page What changed")
@Description("""
    The HTML report gets this page when the report knows the results of an earlier run. The root index
    links to it.
    """)
class WhatChangedPageTest {

    @TempDir
    Path workingDir;

    @DisplayName("Shows each row that changed, with its old result")
    @Description("""
        Every row of both runs passed. The page puts the mark of a row before its cells, and what the old
        code gave after them. An old cell value stands between ~ and ~, and a new one between + and +.
        """)
    @TableTest("""
        Scenario                 | Table Before                                              | Table Now                                                 | Rows On The Page?
        Nothing edited           | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | []
        Row added                | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Port | 60 | 90'] | 'New | Port | 60 | 90 | not recorded'
        Expected value edited    | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | ['Trip | Km | Fare?', 'Town | 35 | 60']                   | 'Changed | Town | 35 | ~50~ +60+ | 50'
        Name edited              | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | ['Trip | Km | Fare?', 'City | 35 | 50']                   | 'Changed | ~Town~ +City+ | 35 | 50 | same'
        Input edited             | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | ['Trip | Km | Fare?', 'Town | 40 | 50']                   | 'Changed | Town | ~35~ +40+ | 50 | not recorded'
        Value added to a set     | ['Trip | Km | Fare?', 'Town | {35, 40} | 50']             | ['Trip | Km | Fare?', 'Town | {35, 40, 45} | 50']         | 'Changed | Town | {35, 40, +45+} | 50 | 45 not recorded'
        Value taken out of a set | ['Trip | Km | Fare?', 'Town | {35, 40, 45} | 50']         | ['Trip | Km | Fare?', 'Town | {35, 40} | 50']             | 'Changed | Town | {35, 40, ~45~} | 50 | same'
        Value added to a list    | ['Km | Zones?', '35 | [East]']                            | ['Km | Zones?', '35 | [East, West]']                      | 'Changed | 35 | ~East~ East +West+ | East'
        Value became a list      | ['Km | Zones?', '35 | East']                              | ['Km | Zones?', '35 | [East, West]']                      | 'Changed | 35 | ~East~ East +West+ | East'
        Entry edited in a map    | ['Km | Fares?', '35 | [day: 50, night: 60]']              | ['Km | Fares?', '35 | [day: 50, night: 70]']              | 'Changed | 35 | ~day 50 night 60~ day 50 night +70+ | day 50 night 60'
        Input column added       | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | ['Trip | Km | Zone | Fare?', 'Town | 35 | East | 50']     | 'Changed | Town | 35 | +East+ | 50 | not recorded'
        Row deleted              | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Port | 60 | 90'] | ['Trip | Km | Fare?', 'Town | 35 | 50']                   | 'Removed | Port | 60 | 90 |'
        """)
    void showsEachRowThatChanged(
            @Lines List<String> tableBefore, @Lines List<String> tableNow, @Lines List<String> rowsOnThePage) {
        Path before = runWith(Map.of("chargesAFare", RecordedTables.passedDocument(tableBefore)));
        Path now = runWith(Map.of("chargesAFare", RecordedTables.passedDocument(tableNow)));

        assertThat(rowsOn(pageComparing(now, new EarlierRuns(before, List.of()))))
                .isEqualTo(rowsOnThePage);
    }

    @DisplayName("Shows what the old code gave for a new row")
    @Description("""
        The row for Port is new. In test-first work, the new test ran and failed on the old code before
        the code changed. The results of that failed run tell what the old code gave. The row passes now.
        """)
    @TableTest("""
        Scenario         | Table Before                            | Table In Failed Run                                       | Failure For Port    | Table Now                                                 | Row On The Page?
        Failed run given | ['Trip | Km | Fare?', 'Town | 35 | 50'] | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Port | 60 | 90'] | gave 50 in column 3 | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Port | 60 | 90'] | 'New | Port | 60 | 90 | 50'
        No failed run    | ['Trip | Km | Fare?', 'Town | 35 | 50'] |                                                           |                     | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Port | 60 | 90'] | 'New | Port | 60 | 90 | not recorded'
        """)
    void showsTheOldResultOfANewRow(
            @Lines List<String> tableBefore,
            @Lines List<String> tableInFailedRun,
            String failureForPort,
            @Lines List<String> tableNow,
            @Lines List<String> rowOnThePage) {
        Path before = runWith(Map.of("chargesAFare", RecordedTables.passedDocument(tableBefore)));
        Path now = runWith(Map.of("chargesAFare", RecordedTables.passedDocument(tableNow)));
        List<Path> failedRuns = tableInFailedRun == null
                ? List.of()
                : List.of(runWith(Map.of(
                        "chargesAFare",
                        RecordedTables.document(
                                tableInFailedRun,
                                List.of(
                                        RecordedTables.passedCase(),
                                        OldResultTest.testResult(failureForPort).document())))));

        assertThat(rowsOn(pageComparing(now, new EarlierRuns(before, failedRuns))))
                .isEqualTo(rowOnThePage);
    }

    @DisplayName("Names the column of an old value that could be of another")
    @Description("""
        The test failed in the run before, and its failure names the column that it is about. The row is
        the same now, and it passes. A failure can name a column whose header has no question mark.
        """)
    @TableTest("""
        Scenario                           | Table                                                  | Failure Before        | Row On The Page?
        The only expected column           | ['Trip | Km | Fare?', 'Port | 60 | 90']                | gave 50 in column 3   | '| Port | 60 | 90 | 50'
        One of two expected columns        | ['Trip | Km | Fare? | Zone?', 'Port | 60 | 90 | East'] | gave 50 in column 3   | '| Port | 60 | 90 | East | Fare? 50'
        A column beside an expected column | ['Trip | Km | Fare? | Zone', 'Port | 60 | 90 | East']  | gave West in column 4 | '| Port | 60 | 90 | East | Zone West'
        No column is an expected column    | ['Trip | Km | Fare', 'Port | 60 | 90']                 | gave 50 in column 3   | '| Port | 60 | 90 | Fare 50'
        """)
    void namesTheColumnOfAnOldValue(@Lines List<String> table, String failureBefore, @Lines List<String> rowOnThePage) {
        Path before = runWith(Map.of(
                "chargesAFare",
                RecordedTables.document(
                        table, List.of(OldResultTest.testResult(failureBefore).document()))));
        Path now = runWith(Map.of("chargesAFare", RecordedTables.passedDocument(table)));

        assertThat(rowsOn(pageComparing(now, new EarlierRuns(before, List.of()))))
                .isEqualTo(rowOnThePage);
    }

    @DisplayName("Leaves out the old results of a table that has none")
    @Description("""
        The table is new. Only a run of the new test on the old code can tell what the old code gave.
        """)
    @TableTest("""
        Scenario         | Table In Failed Run       | Table Now                 | Row On The Page?
        No failed run    |                           | ['Km | Fare?', '35 | 50'] | '35 | 50'
        Failed run given | ['Km | Fare?', '35 | 50'] | ['Km | Fare?', '35 | 50'] | '35 | 50 | same'
        """)
    void leavesOutTheOldResultsOfATableThatHasNone(
            @Lines List<String> tableInFailedRun, @Lines List<String> tableNow, @Lines List<String> rowOnThePage) {
        Map<String, Object> other = RecordedTables.passedDocument(List.of("Km | Fare?", "10 | 20"));
        Path before = runWith(Map.of("park", other));
        Path now = runWith(Map.of("park", other, "town", RecordedTables.passedDocument(tableNow)));
        List<Path> failedRuns = tableInFailedRun == null
                ? List.of()
                : List.of(runWith(Map.of("town", RecordedTables.passedDocument(tableInFailedRun))));

        assertThat(rowsOn(pageComparing(now, new EarlierRuns(before, failedRuns))))
                .isEqualTo(rowOnThePage);
    }

    @DisplayName("Shows a changed description, of a table or of a suite")
    @Description("""
        The suite Fare rules has the table Charges a fare. No row changes here.
        """)
    @TableTest("""
        Scenario               | Suite Before | Suite Now  | Table Before     | Table Now        | Descriptions On The Page?                                                          | Summary?
        Nothing edited         | For buses.   | For buses. | A trip costs 50. | A trip costs 50. | []                                                                                 | 'Nothing changed, 1 table unchanged'
        Description of a table | For buses.   | For buses. | A trip costs 50. | A ride costs 50. | ['Charges a fare: A ~trip~ +ride+ costs 50.']                                      | '1 changed table'
        Description of a suite | For buses.   | For trams. | A trip costs 50. | A trip costs 50. | ['Fare rules: For ~buses.~ +trams.+']                                              | '1 changed suite, 1 table unchanged'
        Descriptions of both   | For buses.   | For trams. | A trip costs 50. | A ride costs 50. | ['Fare rules: For ~buses.~ +trams.+', 'Charges a fare: A ~trip~ +ride+ costs 50.'] | '1 changed suite, 1 changed table'
        """)
    void showsAChangedDescription(
            String suiteBefore,
            String suiteNow,
            String tableBefore,
            String tableNow,
            @Lines List<String> descriptionsOnThePage,
            String summary) {
        Document page = pageComparing(
                runDescribedAs(suiteNow, tableNow),
                new EarlierRuns(runDescribedAs(suiteBefore, tableBefore), List.of()));
        page.select("del").forEach(old -> old.prepend("~").append("~"));
        page.select("ins").forEach(added -> added.prepend("+").append("+"));

        assertThat(page.select("main > section").stream()
                        .map(section -> section.select("h2").text() + ": "
                                + section.select(".description-change").text())
                        .toList())
                .isEqualTo(descriptionsOnThePage);
        assertThat(page.select(".verdict").text()).isEqualTo(summary);
    }

    @DisplayName("Says what happened to the columns of a table")
    @Description("""
        The page marks a new column and a renamed column at the header, so it has no text for them here.
        """)
    @TableTest("""
        Scenario                   | Table Before                                        | Table Now                               | Texts Above The Table?
        Column taken out           | ['Km | Zone | Day | Fare?', '35 | East | Mon | 50'] | ['Km | Zone | Fare?', '35 | East | 50'] | ['Without the column Day']
        Two columns taken out      | ['Km | Zone | Day | Fare?', '35 | East | Mon | 50'] | ['Km | Fare?', '35 | 50']               | ['Without the columns Zone, Day']
        Columns in another order   | ['Km | Zone | Fare?', '35 | East | 50']             | ['Zone | Km | Fare?', 'East | 35 | 50'] | ['The columns are in another order']
        Column taken out and moved | ['Km | Zone | Day | Fare?', '35 | East | Mon | 50'] | ['Zone | Km | Fare?', 'East | 35 | 50'] | ['Without the column Day', 'The columns are in another order']
        New first column           | ['Km | Fare?', '35 | 50']                           | ['Zone | Km | Fare?', 'East | 35 | 50'] | []
        """)
    void saysWhatHappenedToTheColumns(
            @Lines List<String> tableBefore, @Lines List<String> tableNow, @Lines List<String> textsAboveTheTable) {
        Path before = runWith(Map.of("chargesAFare", RecordedTables.passedDocument(tableBefore)));
        Path now = runWith(Map.of("chargesAFare", RecordedTables.passedDocument(tableNow)));

        assertThat(pageComparing(now, new EarlierRuns(before, List.of()))
                        .select(".changed-table .table-note")
                        .eachText())
                .isEqualTo(textsAboveTheTable);
    }

    @DisplayName("Says which run the page compares with")
    @TableTest("""
        Scenario      | Name Of The Run Before | Text Under The Title?
        Name given    | main at 538620f        | Compared with main at 538620f
        No name given |                        | ''
        """)
    void saysWhichRunItComparesWith(String nameOfTheRunBefore, String textUnderTheTitle) {
        Path run = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"))));

        Document page = pageComparing(run, new EarlierRuns(run, nameOfTheRunBefore, List.of()));

        assertThat(page.select(".masthead .compared-with").text()).isEqualTo(textUnderTheTitle);
    }

    @Test
    void the_list_of_pages_names_the_page_and_links_to_each_table_on_it() {
        Map<String, Object> table = RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"));
        Path before = runWith(Map.of("town", table, "park", table));
        Path now = runWith(Map.of("town", table, "port", table));

        Path report = reportComparing(now, new EarlierRuns(before, "main", List.of()));

        assertThat(PublishedPagesManifest.of(report).get("changes"))
                .isEqualTo(Map.of(
                        "href",
                        "what-changed.html",
                        "before",
                        "main",
                        "tables",
                        List.of(
                                Map.of(
                                        "id",
                                        "org.example.FareTest#port",
                                        "href",
                                        "what-changed.html#org.example.FareTest.port"),
                                Map.of(
                                        "id",
                                        "org.example.FareTest#park",
                                        "href",
                                        "what-changed.html#org.example.FareTest.park"))));
    }

    @Test
    void the_list_of_pages_names_no_run_and_no_table_where_there_is_none() {
        Path run = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"))));

        assertThat(PublishedPagesManifest.of(reportComparing(run, new EarlierRuns(run, List.of())))
                        .get("changes"))
                .isEqualTo(Map.of("href", "what-changed.html", "tables", List.of()));
        assertThat(PublishedPagesManifest.of(reportComparing(run, EarlierRuns.NONE)))
                .doesNotContainKey("changes");
    }

    @Test
    void marks_a_new_and_a_removed_table_at_its_title_and_links_to_the_page_of_the_new_one() {
        Map<String, Object> table = RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"));
        Path before = runWith(Map.of("town", table, "park", table));
        Path now = runWith(Map.of("town", table, "port", table));

        Document page = pageComparing(now, new EarlierRuns(before, List.of()));

        assertThat(page.select(".changed-table h2").eachText())
                .containsExactly("Charges a fare New", "Charges a fare Removed");
        assertThat(page.select(".changed-table h2 a:not(.to-here)").eachAttr("href"))
                .containsExactly("fare-test/port.html");
        assertThat(page.select(".changed-table .marks")).isEmpty();
    }

    @Test
    void links_to_the_place_of_a_table_on_the_page_of_its_class() throws IOException {
        Path before = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"))));
        Path now = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 60"))));
        Path onePagePerClass = Files.writeString(newDirectory("config").resolve("reporter.yaml"), "pagePer: class");

        Document page = pageComparing(now, new EarlierRuns(before, List.of()), onePagePerClass);

        assertThat(page.select(".changed-table h2 a:not(.to-here)").eachAttr("href"))
                .containsExactly("fare-test/index.html#table-town");
    }

    @Test
    void each_table_has_its_address_and_a_link_to_it() {
        Path before = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"))));
        Path now = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 60"))));

        Document page = pageComparing(now, new EarlierRuns(before, List.of()));

        assertThat(page.select(".changed-table").eachAttr("id")).containsExactly("org.example.FareTest.town");
        assertThat(page.select(".changed-table a.to-here").eachAttr("href"))
                .containsExactly("#org.example.FareTest.town");
    }

    @Test
    void the_root_index_links_to_the_page_and_says_what_it_holds() {
        Path before = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"))));
        Path now = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 60"))));
        Path report = reportComparing(now, new EarlierRuns(before, List.of()));

        assertThat(parsed(report.resolve("index.html")).select(".changes-link"))
                .singleElement()
                .satisfies(link -> {
                    assertThat(link.text())
                            .isEqualTo(
                                    "What changed: 1 changed table, 1 changed row, 1 row with another result before");
                    assertThat(link.select("a").attr("href")).isEqualTo("what-changed.html");
                });
    }

    @Test
    void a_report_that_compares_nothing_has_no_page_and_no_link() {
        Path now = runWith(Map.of("town", RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 60"))));
        Path report = reportComparing(now, EarlierRuns.NONE);

        assertThat(report.resolve("what-changed.html")).doesNotExist();
        assertThat(parsed(report.resolve("index.html")).select(".changes-link")).isEmpty();
    }

    /** The rows that a reader sees, each with its cells between bars. */
    private static List<String> rowsOn(Document page) {
        page.select("del").forEach(old -> old.text("~" + old.text() + "~"));
        page.select("td ins").forEach(added -> added.prepend("+").append("+"));
        return page.select("tbody tr:not(.folded)").stream()
                .map(row -> row.select("> td").stream()
                        .map(WhatChangedPageTest::textOf)
                        .collect(Collectors.joining(" | "))
                        .strip())
                .toList();
    }

    private static String textOf(Element cell) {
        cell.select(".cases").forEach(cases -> cases.append(" "));
        return cell.text();
    }

    private Document pageComparing(Path now, EarlierRuns earlierRuns) {
        return pageComparing(now, earlierRuns, null);
    }

    private Document pageComparing(Path now, EarlierRuns earlierRuns, Path configFile) {
        return parsed(reportComparing(now, earlierRuns, configFile).resolve("what-changed.html"));
    }

    private Path reportComparing(Path now, EarlierRuns earlierRuns) {
        return reportComparing(now, earlierRuns, null);
    }

    private Path reportComparing(Path now, EarlierRuns earlierRuns, Path configFile) {
        Path report = newDirectory("report");
        new TableTestReporter(ReportConfigurationResolver.resolve(
                        new ReportOptions("html", null, null, false, configFile, null, null, earlierRuns)))
                .report(now, report);
        return report;
    }

    /** A run of one suite with one table, each with a description. */
    private Path runDescribedAs(String suite, String table) {
        Map<String, Object> document = RecordedTables.passedDocument(List.of("Km | Fare?", "35 | 50"));
        document.put("description", table);
        return runWith(Map.of("town", document), Map.of("title", "Fare rules", "description", suite));
    }

    private Path runWith(Map<String, Map<String, Object>> tablesByMethod) {
        return runWith(tablesByMethod, Map.of());
    }

    /** Writes the results of a run of one test class, with a table document for each test method. */
    private Path runWith(Map<String, Map<String, Object>> tablesByMethod, Map<String, Object> suite) {
        Path run = newDirectory("run");
        tablesByMethod.forEach((method, table) -> {
            Map<String, Object> document = new LinkedHashMap<>(table);
            document.put("methodName", method);
            document.put("slug", method);
            write(run.resolve("TABLETEST-" + method + ".yaml"), document);
        });
        Map<String, Object> suiteDocument = new LinkedHashMap<>(suite);
        suiteDocument.putAll(Map.of(
                "className",
                "org.example.FareTest",
                "slug",
                "fare-test",
                "tableTests",
                tablesByMethod.keySet().stream()
                        .sorted()
                        .map(method ->
                                Map.of("path", "TABLETEST-" + method + ".yaml", "methodName", method, "slug", method))
                        .toList()));
        write(run.resolve("TABLETEST-fare-test.yaml"), suiteDocument);
        return run;
    }

    private Path newDirectory(String name) {
        try {
            return Files.createTempDirectory(workingDir, name);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, Map<String, Object> document) {
        try {
            Files.writeString(file, new Dump(DumpSettings.builder().build()).dumpToString(document));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Document parsed(Path page) {
        try {
            return Jsoup.parse(Files.readString(page));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
