package org.tabletest.reporter.structure;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Slugger;
import org.tabletest.reporter.junit.TitleTransformer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The naming rules, read against the public API the extension names a page with. Lives in the
 * report-structure test package rather than beside {@link Slugger} in the extension's own, so
 * these rules join the structure group of the published spec instead of forming a group of their
 * own. Both classes under test are public, so the package is free to choose.
 */
@DisplayName("Page names")
@Description("""
        A page needs two names: the title a reader sees, and the file name the URL ends in. Both
        come from the test that produced the page. A class or method that carries a @DisplayName
        supplies its own title, and the rules below are what happens when it does not.
        """)
class PageNamingTest {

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
}
