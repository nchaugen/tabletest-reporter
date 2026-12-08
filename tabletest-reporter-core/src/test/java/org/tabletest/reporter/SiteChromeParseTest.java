package org.tabletest.reporter;

import org.tabletest.junit.TableTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Unpublished: internal parsing of the report-config sidecar, not a user-facing rule.
class SiteChromeParseTest {

    private static final ContextLoader LOADER = new ContextLoader();

    @TableTest("""
        Scenario                   | Sidecar                                                       | Stylesheets?   | Scripts?     | Theme Toggle?
        No site section            | 'title: Spec'                                                 | []             | []           | true
        Site link alone            | 'site: {url: /}'                                              | []             | []           | true
        Lists in declared order    | 'site: {stylesheets: [b.css, a.css], scripts: [b.js, a.js]}'  | [b.css, a.css] | [b.js, a.js] | true
        One address, not a list    | 'site: {stylesheets: site.css, scripts: site.js}'             | [site.css]     | [site.js]    | true
        Blank and non-text entries | 'site: {stylesheets: [a.css, "  ", 3], scripts: [[x], a.js]}' | [a.css]        | [a.js]       | true
        Site brings its own button | 'site: {themeToggle: false}'                                  | []             | []           | false
        Toggle declared as text    | 'site: {themeToggle: "false"}'                                | []             | []           | true
        """)
    void readsTheSiteChromeFromTheSiteSection(
            String sidecar, List<String> stylesheets, List<String> scripts, boolean themeToggle) {
        SiteChrome chrome = SiteChrome.parse(LOADER.fromYaml(sidecar));

        assertThat(chrome.stylesheets()).isEqualTo(stylesheets);
        assertThat(chrome.scripts()).isEqualTo(scripts);
        assertThat(chrome.themeToggle()).isEqualTo(themeToggle);
    }
}
