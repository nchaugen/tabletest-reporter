package org.tabletest.reporter.pebble;

import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FilterDescriptionTest {

    @TableTest("""
        Scenario                  | Format   | Text                          | Rendered?
        One paragraph             | html     | A rule.                       | '<p class="description">A rule.</p>'
        Two paragraphs            | html     | ['First.', '', 'Second.']     | '<p class="description">First.</p><p class="description">Second.</p>'
        A character HTML reserves | html     | 'table.<format>.peb & more'   | '<p class="description">table.&lt;format&gt;.peb &amp; more</p>'
        No text                   | html     |                               | ''
        Markdown                  | markdown | ['A *rule*.', '', '- `item`'] | ['A *rule*.', '', '- `item`']
        AsciiDoc                  | asciidoc | ['A *rule*.', '', '- `item`'] | ['A _rule_.', '', '* `+item+`']
        A format of your own      | xml      | ['A *rule*.', '', '- `item`'] | ['A *rule*.', '', '- `item`']
        """)
    void rendersADescriptionForItsFormat(String format, @Lines String text, @Lines String rendered) {
        assertThat(render(text, format, null)).isEqualTo(rendered == null ? "" : rendered);
    }

    @TableTest("""
        Scenario           | Class                           | Rendered?
        The default class  |                                 | '<p class="description">A rule.</p>'
        A class of its own | description feature-description | '<p class="description feature-description">A rule.</p>'
        """)
    void marksEachHtmlParagraphWithItsClass(String cssClass, String rendered) {
        assertThat(render("A rule.", "html", cssClass)).isEqualTo(rendered);
    }

    @TableTest("""
        Scenario                   | Text                         | Rendered?
        A list inside a list       | ['- outer', '  - inner']     | ['<ul class="description">', '<li>outer', '<ul>', '<li>inner</li>', '</ul>', '</li>', '</ul>']
        A code block of a language | ['```java', 'int a;', '```'] | ['<pre class="description"><code class="language-java">int a;', '</code></pre>']
        A list after a paragraph   | ['Kinds:', '- one']          | ['<p class="description">Kinds:</p><ul class="description">', '<li>one</li>', '</ul>']
        """)
    void marksOnlyTheTopLevelBlocksWithTheClass(@Lines String text, @Lines String rendered) {
        assertThat(render(text, "html", null)).isEqualTo(rendered);
    }

    private static Object render(String text, String format, String cssClass) {
        Map<String, Object> args = new HashMap<>();
        args.put("format", format);
        if (cssClass != null) {
            args.put("class", cssClass);
        }
        return new FilterDescription().apply(text, args, null, null, 0);
    }
}
