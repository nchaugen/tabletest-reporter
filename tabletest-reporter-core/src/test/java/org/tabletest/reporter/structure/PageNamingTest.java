package org.tabletest.reporter.structure;

import org.jsoup.nodes.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.NamedLines;
import org.tabletest.reporter.junit.Slugger;
import org.tabletest.reporter.junit.TableSlugs;
import org.tabletest.reporter.junit.TitleTransformer;
import org.tabletest.reporter.support.PublishedReport;
import org.tabletest.reporter.support.PublishedRun;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rules that give a page its title and its address. The names come from the JUnit extension;
 * the class is here, and not beside {@link Slugger}, because it is part of the structure group of
 * the published spec.
 */
@DisplayName("Page names")
@Description("""
        A page needs two names: the title a reader sees, and the file name the URL ends in. Both
        come from the test that produced the page. A class or method that carries a @DisplayName
        supplies its own title, and the rules below are what happens when it does not.
        """)
class PageNamingTest {

    @TempDir
    Path workingDir;

    @DisplayName("Titles a page after the test that made it")
    @Description("""
            The name is read as words and written back with a space between them. A run of capital
            letters is one word, so an acronym survives. A run that ends the name joins the word
            before it, which is why getHTTPSURL reads as it does.

            Only the first letter of the title is capitalised. No other letter changes case, which
            is why the underscore name reads Snake name and not Snake Name. A name already written
            with spaces is left alone.
            """)
    @TableTest("""
        Name              | Title?
        LeapYearRules     | Leap Year Rules
        simpleTest        | Simple Test
        XMLParser         | XML Parser
        parseHTMLDocument | Parse HTML Document
        getHTTPSURL       | Get HTTPSURL
        test123Method     | Test123 Method
        A                 | A
        ABC               | ABC
        snake_name        | Snake name
        name with spaces  | name with spaces
        ''                | ''
                          |
        """)
    void titlesAPageAfterTheTestThatMadeIt(String name, String title) {
        assertThat(TitleTransformer.toTitle(name)).isEqualTo(title);
    }

    @DisplayName("Separates the words of a name with hyphens in its URL")
    @Description("""
            A Java method name marks its words with capitals or underscores, and a display name has
            spaces between them. A name that holds a space or an underscore is separated there, and is
            not also split at its capitals.
            """)
    @TableTest("""
        Scenario                    | Name                    | URL?
        CamelCase                   | LeapYearRules           | leap-year-rules
        An acronym beside a word    | parseHTMLDocument       | parse-html-document
        A digit before a word       | test123Method           | test123-method
        A single letter             | A                       | a
        Snake case                  | leap_year_rules         | leap-year-rules
        Snake case with capitals    | TestClass_MethodName    | testclass-methodname
        Spaces                      | Leap Year Rules         | leap-year-rules
        Spaces and underscores      | test_method with spaces | test-method-with-spaces
        Punctuation inside the name | test@example.com        | test-example-com
        Punctuation ending the name | A Custom Test Title!    | a-custom-test-title
        """)
    void separatesTheWordsOfANameWithHyphens(String name, String url) {
        assertThat(Slugger.slugify(name)).isEqualTo(url);
    }

    @DisplayName("Writes the Latin letters of a name in ASCII in its URL")
    @Description("""
            An ASCII address reads the same in a browser, a terminal and a file listing. A letter with
            an accent or a stroke has a plain letter close to it, and a ligature stands for two letters.
            The dotless i of Turkish is written as an i.
            """)
    @TableTest("""
        Scenario                 | Name              | URL?
        Accented letters         | naïve façade      | naive-facade
        Ligature letters         | Grüße aus München | grusse-aus-munchen
        Nordic letters           | ÆØÅ               | aeoa
        Thorn without Latin base | Þingvellir        | thingvellir
        Dotless i                | Satır sayısı      | satir-sayisi
        Compatibility ligature   | ﬁle ﬂow           | file-flow
        """)
    void writesLatinLettersInAscii(String name, String url) {
        assertThat(Slugger.slugify(name)).isEqualTo(url);
    }

    @DisplayName("Keeps the script of a letter that has no ASCII form")
    @Description("""
            Greek, Cyrillic and Japanese letters have no ASCII letter to stand for them. One such
            letter is enough: the URL then keeps every letter of the name as it is written, accents
            included. Two names that differ in those letters alone therefore get two URLs.
            """)
    @TableTest("""
        Scenario                         | Name           | URL?
        Greek script                     | Ελληνικά       | ελληνικά
        Cyrillic script                  | Москва         | москва
        CJK script                       | 日本語のテスト | 日本語のテスト
        Cyrillic camelCase               | проверкаИмени  | проверка-имени
        A Latin word beside it           | HTTP запрос    | http-запрос
        An accented Latin word beside it | Café Москва    | café-москва
        """)
    void keepsAScriptThatHasNoAsciiForm(String name, String url) {
        assertThat(Slugger.slugify(name)).isEqualTo(url);
    }

    @DisplayName("Falls back to a hash for a name with no letter or digit")
    @Description("""
            Two tests whose names hold punctuation alone still need two files. The hash comes from the
            name, so the file keeps its name from one run to the next.
            """)
    @TableTest("""
        Scenario              | Name  | URL?
        Digits and no letters | 123   | 123
        No letters or digits  | '!!!' | unnamed-00008001
        Another with neither  | '???' | unnamed-0000f45f
        An empty name         | ''    | ''
        No name at all        |       |
        """)
    void fallsBackToAHash(String name, String url) {
        assertThat(Slugger.slugify(name)).isEqualTo(url);
    }

    @DisplayName("Titles the first page after the package that all classes share")
    @Description("""
            The first page stands for the deepest package that all test classes share. Classes in a
            com package and an org package share none. The title of your own is the title in
            tabletest-reporter.yaml.
            """)
    @TableTest("""
        Scenario                                  | Published tables                          | Title of your own | Heading? | Browser title?
        One package                               | [shop.CartTest#total]                     |                   | shop     | shop
        No shared package                         | [com.CartTest#total, org.StockTest#count] |                   | Home     | Home
        A title of your own for one package       | [shop.CartTest#total]                     | The shop          | The shop | The shop
        A title of your own and no shared package | [com.CartTest#total, org.StockTest#count] | The shop          | The shop | The shop
        """)
    void titlesTheFirstPageAfterTheSharedPackage(
            List<String> publishedTables, String titleOfYourOwn, String heading, String browserTitle) {
        String sidecar = titleOfYourOwn == null ? "" : "title: " + titleOfYourOwn + "\n";

        Document firstPage = PublishedReport.pageWithSidecarAt("/", sidecar, publishedTables, workingDir);

        assertThat(firstPage.select("h1").text()).isEqualTo(heading);
        assertThat(firstPage.title()).isEqualTo(browserTitle);
    }

    @DisplayName("Writes the title of the first page in each format")
    @TableTest("""
        Format   | Line with the title?
        html     | <h1>Home</h1>
        markdown | '# Home'
        asciidoc | = ++Home++
        """)
    void writesTheTitleOfTheFirstPageInEachFormat(String format, String line) {
        List<String> classesWithNoSharedPackage = List.of("com.CartTest#total", "org.StockTest#count");

        assertThat(PublishedReport.linesAt("/", format, classesWithNoSharedPackage, workingDir))
                .extracting(String::strip)
                .contains(line);
    }

    @DisplayName("Numbers the pages of tables with one name")
    @Description("""
            The tables of one test class are files in one folder, and the results of the class are a file
            beside them. Two tables can have the same @DisplayName, and each of them still needs a file.
            The rows give each @DisplayName, and the files in the order of the tables.
            """)
    @TableTest("""
        Scenario                         | Test class | Tables                   | Files?
        A name for each table            | Order      | [Total, Discount]        | [total, discount]
        One name for two tables          | Order      | [Total, Discount, Total] | [total-1, discount, total-2]
        Names that differ in punctuation | Order      | [Total, Total!]          | [total-1, total-2]
        A number that another table has  | Order      | [Total, Total, Total 1]  | [total-2, total-3, total-1]
        The name of the class            | Total      | [Total, Discount]        | [total-1, discount]
        A number that the class has      | Total 1    | [Total, Total]           | [total-2, total-3]
        """)
    void numbersThePagesOfTablesWithOneName(String testClass, List<String> tables, List<String> files) {
        List<String> slugs = tables.stream().map(Slugger::slugify).toList();

        assertThat(TableSlugs.numbered(slugs, Slugger.slugify(testClass))).isEqualTo(files);
    }

    @DisplayName("Numbers the pages of classes with one name")
    @Description("""
            The page of a test class is in a folder with the name of the class. Two classes in one package
            can have the same @DisplayName, and each of them still needs a folder. The rows give the
            @DisplayName by the class, and the folder by the class or the package. The first page of the
            report has no folder, so the rows leave its package out.
            """)
    @TableTest("""
        Scenario                               | Test classes                                                                 | Folders?
        A name for each class                  | [shop.CartTest: Basket, shop.StockTest: Stock]                               | [shop.CartTest: basket, shop.StockTest: stock]
        One name for two classes               | [shop.CartTest: Basket, shop.StockTest: Basket]                              | [shop.CartTest: basket-1, shop.StockTest: basket-2]
        Names that differ in punctuation       | [shop.CartTest: Basket, shop.StockTest: Basket!]                             | [shop.CartTest: basket-1, shop.StockTest: basket-2]
        A number that another class has        | [shop.CartTest: Basket, shop.OldTest: Basket 1, shop.StockTest: Basket]      | [shop.CartTest: basket-2, shop.OldTest: basket-1, shop.StockTest: basket-3]
        The name of a package beside the class | [shop.CartTest: Basket, shop.basket.StockTest: Stock]                        | [shop.CartTest: basket-1, shop.basket: basket, shop.basket.StockTest: basket/stock]
        One name for classes in two packages   | [shop.cart.CartTest: Basket, shop.stock.StockTest: Basket]                   | [shop.cart: cart, shop.cart.CartTest: cart/basket, shop.stock: stock, shop.stock.StockTest: stock/basket]
        One name for two nested classes        | [shop.CartTest: Cart, shop.CartTest$Add: Basket, shop.CartTest$Drop: Basket] | [shop.CartTest: cart, shop.CartTest$Add: cart/basket-1, shop.CartTest$Drop: cart/basket-2]
        """)
    void numbersThePagesOfClassesWithOneName(
            @NamedLines Map<String, String> testClasses, @NamedLines Map<String, String> folders) {
        Path report =
                PublishedReport.outputOfRun(PublishedRun.outputOfTitledClasses(testClasses, workingDir), workingDir);

        assertThat(PublishedReport.foldersByClassOrPackageIn(report)).isEqualTo(folders);
    }
}
