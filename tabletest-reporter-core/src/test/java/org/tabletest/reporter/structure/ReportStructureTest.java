package org.tabletest.reporter.structure;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.ReportStructure;
import org.tabletest.reporter.junit.Tree;
import org.tabletest.reporter.support.PublishedReport;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rules the report's page tree follows, stated as the classes that published and the pages
 * that result. Built through {@link ReportStructure}; {@link ReportTreeTest} keeps the
 * whole-node assertions as conformance.
 */
@DisplayName("The page tree")
@Description("""
        Nobody chooses the shape of a report. The shape follows the packages of the test classes
        that published. Each row below writes a published table as the class that ran it and the
        method that holds it.

        The indexDepth option says how many levels of the tree each index page lists. That option
        has a feature of its own, beside this one.
        """)
class ReportStructureTest {

    @TempDir
    Path workingDir;

    @DisplayName("Makes one page for each package, class, and table")
    @Description("""
            A nested test class is a page below its outer class. The outer class has a page even
            when it publishes no table of its own, named as any other class page is.
            """)
    @TableTest("""
        Scenario                        | Published tables                                                 | Page tree?
        One class with one table        | ['pkg.OrderTest#items']                                          | [pkg: [[order-test: [items]]]]
        One class with two tables       | ['pkg.OrderTest#items', 'pkg.OrderTest#totals']                  | [pkg: [[order-test: [items, totals]]]]
        Two classes in one package      | ['pkg.OrderTest#items', 'pkg.ProductTest#price']                 | [pkg: [[order-test: [items]], [product-test: [price]]]]
        Two classes in sibling packages | ['pkg.orders.OrderTest#items', 'pkg.products.ProductTest#price'] | [pkg: [[orders: [[order-test: [items]]]], [products: [[product-test: [price]]]]]]
        A nested test class             | ['pkg.OrderTest$WhenEmpty#items', 'pkg.ProductTest#price']       | [pkg: [[order-test: [[when-empty: [items]]]], [product-test: [price]]]]
        """)
    void mirrorsThePackageHierarchy(List<String> publishedTables, @Tree Map<String, Object> pageTree) {
        assertThat(ReportStructure.pageTreeFor(publishedTables, workingDir)).isEqualTo(pageTree);
    }

    @DisplayName("Lists the tables of a class in the order of its source")
    @Description("""
            The author of a test class chooses the order of its tables, so a reader meets the rules
            in that order. The results of a run state the order. The results of an earlier version
            do not. Each list of published tables is in the order of the source.
            """)
    @TableTest("""
        Scenario                         | Published tables                                                               | Results state the order | Page tree?
        Tables with no nested class      | ['pkg.OrderTest#totals', 'pkg.OrderTest#items', 'pkg.OrderTest#discounts']     | true                    | [pkg: [[order-test: [totals, items, discounts]]]]
        A nested class before the tables | ['pkg.OrderTest$Empty#message', 'pkg.OrderTest#totals', 'pkg.OrderTest#items'] | true                    | [pkg: [[order-test: [totals, items, [empty: [message]]]]]]
        Results of an earlier version    | ['pkg.OrderTest#totals', 'pkg.OrderTest#items', 'pkg.OrderTest#discounts']     | false                   | [pkg: [[order-test: [discounts, items, totals]]]]
        """)
    void listsTablesInTheOrderOfTheSource(
            List<String> publishedTables, boolean resultsStateTheOrder, @Tree Map<String, Object> pageTree) {
        assertThat(ReportStructure.pageTreeFor(publishedTables, resultsStateTheOrder, workingDir))
                .isEqualTo(pageTree);
    }

    @DisplayName("Opens the report at the deepest shared package")
    @Description("""
            Every page shares the packages above the root, so a reader walking through them never
            makes a choice there.

            Classes that share no package leave the root page with no package to name it. The
            reporter leaves that page unnamed and the report titles it from the spec metadata. The
            row below writes it (root), which is the name the rows use for a page that has none.
            """)
    @TableTest("""
        Scenario                          | Published tables                                                                 | Page tree?
        Every class in one package        | ['com.example.orders.OrderTest#items']                                           | [orders: [[order-test: [items]]]]
        A class in a sibling package      | ['com.example.orders.OrderTest#items', 'com.example.products.ProductTest#price'] | [example: [[orders: [[order-test: [items]]]], [products: [[product-test: [price]]]]]]
        Classes sharing no package at all | ['com.a.FooTest#foo', 'org.b.BarTest#bar']                                       | ['(root)': [[com: [[a: [[foo-test: [foo]]]]]], [org: [[b: [[bar-test: [bar]]]]]]]]
        """)
    void rootsTheReportAtTheDeepestSharedPackage(List<String> publishedTables, @Tree Map<String, Object> pageTree) {
        assertThat(ReportStructure.pageTreeFor(publishedTables, workingDir)).isEqualTo(pageTree);
    }

    @DisplayName("Gives a table named index a file of its own")
    @Description("""
            A class page is the index file in the class's folder, and a table page is a file named
            after the table in the same folder. A table named index would take the class page's
            file, so it gets a number, as two tables with one name do.
            """)
    @TableTest("""
        Scenario | Format   | Pages written?
        HTML     | html     | [index.html, order-test/index-1.html, order-test/index.html]
        Markdown | markdown | [index.md, order-test/index-1.md, order-test/index.md]
        """)
    void givesATableNamedIndexAFileOfItsOwn(String format, List<String> pagesWritten) {
        Path output = PublishedReport.outputOf(format, false, List.of("pkg.OrderTest#index"), workingDir);

        assertThat(PublishedReport.filesIn(output).stream()
                        .filter(file -> !file.startsWith("tabletest-"))
                        .toList())
                .isEqualTo(pagesWritten);
    }
}
