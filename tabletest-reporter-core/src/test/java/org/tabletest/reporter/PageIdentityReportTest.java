package org.tabletest.reporter;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.TableTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

// Unpublished: reads the optional variant a non-JVM export writes, which no JVM run can publish.
class PageIdentityReportTest {

    @TempDir
    Path tempDir;

    @TableTest("""
        Scenario                    | Page                         | ID?                             | Variant?
        First device of one test    | plan-test/window-iphone.html | MrWineTests.PlanTest#planWindow | iPhone 16
        Second device of one test   | plan-test/window-ipad.html   | MrWineTests.PlanTest#planWindow | iPad Air
        A table with no method name | plan-test/legacy.html        |                                 |
        """)
    void tellsThePagesOfOneTestApartByVariant(String page, String id, String variant) throws IOException {
        Path outDir = report();

        Element html = Jsoup.parse(Files.readString(outDir.resolve(page))).selectFirst("html");

        assertThat(html.hasAttr("data-page-id") ? html.attr("data-page-id") : null)
                .isEqualTo(id);
        assertThat(html.hasAttr("data-page-variant") ? html.attr("data-page-variant") : null)
                .isEqualTo(variant);
    }

    private Path report() throws IOException {
        Path inDir = Files.createDirectory(tempDir.resolve("in"));
        Path suiteDir = Files.createDirectory(inDir.resolve("plan-test"));
        Files.writeString(suiteDir.resolve("TABLETEST-plan-test.yaml"), """
                "className": "MrWineTests.PlanTest"
                "slug": "plan-test"
                "title": "Plan"
                "tableTests":
                  - "path": "TABLETEST-window-iphone.yaml"
                    "methodName": "planWindow"
                    "slug": "window-iphone"
                    "variant": "iPhone 16"
                  - "path": "TABLETEST-window-ipad.yaml"
                    "methodName": "planWindow"
                    "slug": "window-ipad"
                    "variant": "iPad Air"
                  - "path": "TABLETEST-legacy.yaml"
                    "slug": "legacy"
                """);
        for (String slug : new String[] {"window-iphone", "window-ipad", "legacy"}) {
            Files.writeString(suiteDir.resolve("TABLETEST-" + slug + ".yaml"), """
                    "title": "%s"
                    "headers":
                      - "value": "Input"
                    "rows":
                        - - "value": "x"
                    """.formatted(slug));
        }
        Path outDir = Files.createDirectory(tempDir.resolve("out"));
        ReportConfiguration configuration =
                ReportConfigurationResolver.resolve(new ReportOptions("html", null, null, false, null));
        new TableTestReporter(configuration).report(inDir, outDir);
        return outDir;
    }
}
