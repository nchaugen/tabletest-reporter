# TableTest Reporter

TableTest Reporter generates documentation from your [TableTest](https://github.com/nchaugen/tabletest) tests. It turns your test tables into a readable specification you can publish beside your project docs, as a self-contained HTML site or as AsciiDoc or Markdown for a site generator you already run.

## Contents

- [Quick Start](#quick-start)
- [Requirements](#requirements)
- [Getting Started](#getting-started)
  - [Add the reporter plugin](#add-the-reporter-plugin)
  - [Write your tests](#write-your-tests)
  - [Run your tests](#run-your-tests)
  - [Generate the documentation](#generate-the-documentation)
- [Formats](#formats)
  - [Choosing a format](#choosing-a-format)
  - [Listing available formats](#listing-available-formats)
  - [The HTML format](#the-html-format)
  - [The AsciiDoc format](#the-asciidoc-format)
  - [The Markdown format](#the-markdown-format)
- [Styling Columns](#styling-columns)
  - [The roles the reporter derives](#the-roles-the-reporter-derives)
  - [The roles a test can declare](#the-roles-a-test-can-declare)
  - [A role of your own](#a-role-of-your-own)
  - [Styling for HTML](#styling-for-html)
  - [Styling for AsciiDoc](#styling-for-asciidoc)
- [Custom Templates](#custom-templates)
  - [Convention-based discovery](#convention-based-discovery)
  - [Configuring a custom template directory](#configuring-a-custom-template-directory)
  - [Template extension example](#template-extension-example)
  - [Template replacement example](#template-replacement-example)
  - [The template context](#the-template-context)
  - [What an extension template can reach](#what-an-extension-template-can-reach)
  - [Defining a format of your own](#defining-a-format-of-your-own)
- [Output Structure](#output-structure)
  - [How names become filenames](#how-names-become-filenames)
- [Configuring the Report](#configuring-the-report)
  - [The sidecar file (`tabletest-reporter.yaml`)](#the-sidecar-file-tabletest-reporteryaml)
  - [Build options](#build-options)
  - [Test-side options (JUnit configuration parameters)](#test-side-options-junit-configuration-parameters)
- [Publishing Your Documentation](#publishing-your-documentation)
  - [GitHub Pages via Actions](#github-pages-via-actions)
  - [A page of changes for each pull request](#a-page-of-changes-for-each-pull-request)
  - [Other hosting options](#other-hosting-options)
  - [Publishing into an existing site](#publishing-into-an-existing-site)
- [For Plugin Developers](#for-plugin-developers)

## Quick Start

1. [Add the reporter plugin](#add-the-reporter-plugin) to your build
2. [Write your tests](#write-your-tests) as TableTest tables
3. [Run your tests](#run-your-tests), which write the YAML files
4. [Generate the documentation](#generate-the-documentation) from that output

The Gradle plugin handles every part of this. A Maven build declares the reporter dependency and
turns on JUnit extension autodetection itself, which the Maven setup below shows.

## Requirements

- Java 17+ to run your tests (the JUnit extension targets 17)
- Java 21+ to generate the report (CLI, Maven plugin, or Gradle plugin — this is your build
  JVM, which need not match the Java version your project targets)
- JUnit 5.12+ or JUnit 6
- [TableTest](https://github.com/nchaugen/tabletest) 1.0.0+ for your tests
- Gradle 8.14+ if you use the Gradle plugin

Popular frameworks like Spring Boot (3.5.0+) and Quarkus (3.21.2+) include compatible JUnit versions.

The compatibility test suite exercises these versions on every change. It covers JUnit 5.12.0, the
newest 5.x, 6.0.0 and the newest 6.x. It also covers Spring Boot 3.5.0 and current, and Quarkus
3.21.2, the newest 3.x and the newest 4.x. Its projects target Java 17, 21 and 25.

## Getting Started

### Add the reporter plugin

#### Gradle setup

Add the plugin to your `build.gradle.kts`:

```kotlin
plugins {
  id("org.tabletest.reporter") version "1.8.0"
}
```

The plugin automatically:
- Adds `tabletest-reporter-junit` to your `testImplementation` configuration
- Configures `junit.jupiter.extensions.autodetection.enabled=true` on test tasks

That's it! No additional configuration needed for standard projects.

#### Maven setup

Add the dependency and plugin to your `pom.xml`, and enable JUnit extension autodetection:

```xml
<dependencies>
    <dependency>
        <groupId>org.tabletest</groupId>
        <artifactId>tabletest-reporter-junit</artifactId>
        <version>1.8.0</version>
        <scope>test</scope>
    </dependency>
</dependencies>

<build>
  <plugins>
    <plugin>
      <groupId>org.apache.maven.plugins</groupId>
      <artifactId>maven-surefire-plugin</artifactId>
      <version>3.5.2</version>
      <configuration>
        <properties>
          <configurationParameters>
            junit.jupiter.extensions.autodetection.enabled=true
          </configurationParameters>
        </properties>
      </configuration>
    </plugin>
    <plugin>
      <groupId>org.tabletest</groupId>
      <artifactId>tabletest-reporter-maven-plugin</artifactId>
      <version>1.8.0</version>
    </plugin>
  </plugins>
</build>
```

The `report` goal generates documentation from the collected test data.

#### Manual setup (advanced)

You may want manual control over the JUnit extension setup, for the CLI runner or for a
configuration of your own. This applies to Maven, to Gradle and to the CLI alike.

<details>
<summary><b>Add the dependency and configure autodetection yourself</b></summary>

**Add Dependency:**

Maven:
```xml
<dependency>
    <groupId>org.tabletest</groupId>
    <artifactId>tabletest-reporter-junit</artifactId>
    <version>1.8.0</version>
    <scope>test</scope>
</dependency>
```

Gradle:
```kotlin
testImplementation("org.tabletest:tabletest-reporter-junit:1.8.0")
```

**Enable Automatic Extension Detection:**

The extension uses JUnit's ServiceLoader mechanism. Enable autodetection using one of these approaches:

| Build Tool | Scenario                          | Recommended Approach                       |
|------------|-----------------------------------|--------------------------------------------|
| **Any**    | Standard projects                 | `junit-platform.properties`                |
| **Maven**  | Simple setup (no Surefire config) | Maven property                             |
| **Maven**  | Already using Surefire plugin     | Surefire config                            |
| **Maven**  | Quarkus projects                  | Maven property (avoids conflict)           |
| **Gradle** | Standard projects                 | Gradle test task config                    |
| **CLI**    | Running tests directly            | Command-line argument                      |

**Option: JUnit Platform Properties**

Create `src/test/resources/junit-platform.properties`:

```properties
junit.jupiter.extensions.autodetection.enabled=true
```

**Option: Maven Property**

```xml
<properties>
    <junit.jupiter.extensions.autodetection.enabled>true</junit.jupiter.extensions.autodetection.enabled>
</properties>
```

**Option: Gradle Test Task**

```kotlin
tasks.test {
    useJUnitPlatform()
    systemProperty("junit.jupiter.extensions.autodetection.enabled", "true")
}
```

</details>

### Write your tests

Write your TableTest tests as usual. The reporter uses standard JUnit annotations to enhance the generated documentation:

```java
@DisplayName("User Authentication")
@Description("Tests for user login and authentication scenarios")
class AuthenticationTest {

    @DisplayName("Login Validation")
    @Description("Validates login with various username/password combinations")
    @TableTest("""
        Scenario | Username | Password | Expected?
        Success  | admin    | secret   | true
        Failure  | guest    | wrong    | false
        """)
    void testLogin(String username, String password, boolean shouldSucceed) {
        // test implementation
    }
}
```

**What gets collected:**
- **Titles:** From `@DisplayName` annotations (class and method level)
- **Descriptions:** From TableTest `@Description` annotations. A description can use a small
  part of Markdown: see [Markdown in a description](#markdown-in-a-description)
- **Table structure:** Headers, rows, and column roles (scenario vs expectation columns)
- **Test results:** Pass/fail status for each row

**Pass and fail indicators**

Each row gets a pass or fail indicator: the `.passed` and `.failed` CSS roles. A row has passed
when every test case of the row passed, and failed when one of them failed. A row with a value
set runs as several test cases, and one indicator states them together.

```java
@TableTest("""
    Scenario | Username | Password | Expected?
    Success  | admin    | secret   | true      ← .passed role applied
    Failure  | guest    | wrong    | false     ← .passed/.failed role applied
    """)
```

A table needs no scenario column for the indicators. TableTest states the row of each test case,
and the reporter reads it. The name of the case plays no part.

If a method has a second source of test cases, such as `@MethodSource`, put `@TableTest` first.
The rows of a table below another source get no indicator.

With a `tabletest-junit` older than 1.4.0, the reporter knows the row of a test case from the
position of the case in the run. A value set that holds one value in two spellings, such as
`{0xF, 15}` for a number, runs fewer cases than it shows. That row and the rows below it can then
lack an indicator.

A test case that JUnit aborts is a skipped case: for example, a case with an assumption that does
not hold. Its row gets the `.skipped` role. The report counts a skipped scenario apart from a
broken scenario, and lists it below the table with the reason for the skip.

A `@TableTest` method that is disabled, by `@Disabled` or by a condition such as `@EnabledOnOs`,
gets a page too. All its rows are skipped, and the page states the reason once. When the whole class
is disabled, JUnit does not tell the reporter, and the tables of the class are not in the report.

A **known issue** is a scenario that failed as its test said it would. The report counts it apart
from a broken scenario, and lists it below the table with its reason. Its row gets the
`.known-issue` role. To mark a row as a known issue, put a comment on the line above it:

```
Value | Rounded?
12    | 10
// @known-issue: a five rounds down
15    | 20
```

This needs `tabletest-junit` 1.3.0 or later, or `tabletest-swift` 0.5.0 or later. With an older
version the line is an ordinary comment, and the row is a broken scenario. See
[Known Issues](https://github.com/nchaugen/tabletest/blob/main/USERGUIDE.md#known-issues) in the
user guide of TableTest.

A column can also carry a **role**, which changes how the HTML report draws it — a block of
source text, a tree, a set of named files. See [Styling Columns](#styling-columns).

### Markdown in a description

A description can use a small part of Markdown, as [CommonMark](https://commonmark.org/) writes it:

| Write | For |
|---|---|
| a blank line | a new paragraph; any other line break joins the lines |
| `- `, `* ` or `+ ` at the start of a line | a bullet list; indent a line to nest a list in it |
| `1. ` at the start of a line | a numbered list; after a line of text, the list must start at 1 |
| `` `Order.total` `` | a code span |
| `*text*` or `_text_` | emphasis |
| `**text**` or `__text__` | strong emphasis |
| `[the guide](https://tabletest.org/)` | a link to a web address, or to an address relative to the page |
| a line of three backticks before and after | a code block |

Every format renders these, each in its own syntax. Any other Markdown shows as the text you
typed: a heading, a block quote, an image, a table, and HTML. A link to any other kind of address,
such as `mailto:`, shows as text too.

- A Markdown page writes the subset back as CommonMark. It escapes any other character that would
  become markup. It writes `<`, `>`, `|` and `~` as character references (`&lt;`), because some
  Markdown renderers read them as markup and CommonMark does not.
- An AsciiDoc page writes the subset as AsciiDoc: `_emphasis_`, `*strong*`, `` `+code+` ``,
  `link:` and a `----` listing block. A word that Asciidoctor would read as markup goes in a
  passthrough, such as `+my_field+`. Asciidoctor's typographic replacements still apply, so `--`
  becomes a dash.
- The search box of an HTML report finds a description by its words, without the Markdown.

An asterisk or an underscore marks emphasis only where it opens and closes a word, so a file
pattern such as `*.java` and a name such as `my_field` stay as typed. To show a marker character
as typed elsewhere, put a backslash before it: `\*`. In a Java text block, write `\\*`.

The same applies to the `intro` and to a feature's `description` in
[`tabletest-reporter.yaml`](#spec-metadata).

### Run your tests

Run your tests normally. The extension automatically generates YAML files in `<buildDir>/junit-jupiter/`:

```bash
# Maven
mvn test

# Gradle
./gradlew test
```

Each TableTest method produces a YAML file with prefix `TABLETEST-`. File names are web-friendly kebab-case versions of your test names:
- `"Login Validation"` → `TABLETEST-login-validation.yaml`
- `testUserPermissions` → `TABLETEST-test-user-permissions.yaml`
- `leap_year_rules` → `TABLETEST-leap-year-rules.yaml`

The files have the report format that [tabletest-spec](https://github.com/nchaugen/tabletest-spec)
defines, at format version 1. A tool of your own can write the same files, and the reporter
makes a report from them. The reporter makes no report from a run with a file of a later
format version.

### Generate the documentation

Run the reporter to generate the documentation. It finds where your test framework writes its YAML
files. Most standard Maven and Gradle
projects therefore need no input directory at all. Run the plugin. See [Input Directory Resolution](#input-directory-resolution) for details on how detection works and when manual configuration is needed.

#### Generating with Maven

Where you configured the `report` goal in your plugin executions, as [Maven setup](#maven-setup)
shows, the build
generates the documentation itself. Otherwise, run it by hand:

```bash
mvn tabletest-reporter:report
```

The plugin writes the documentation to `target/generated-docs/tabletest/`.

**Configuration options:**
```xml
<configuration>
  <format>asciidoc</format>  <!-- or 'markdown', 'html' -->
  <inputDirectory>${project.build.directory}/junit-jupiter</inputDirectory>
  <outputDirectory>${project.build.directory}/generated-docs/tabletest</outputDirectory>
  <indexDepth>infinite</indexDepth>  <!-- levels in index (1, 2, ..., or 'infinite') -->
  <generatedAt>2026-07-20T14:32:09Z</generatedAt>  <!-- pin the report's timestamp, see below -->
  <configFile>${project.basedir}/tabletest-reporter.yaml</configFile>  <!-- the sidecar file, see Configuring the Report -->
  <siteStylesheets><stylesheet>../site/site.css</stylesheet></siteStylesheets>  <!-- the hosting site's look, see Configuring the Report -->
  <siteScripts><script>../site/site.js</script></siteScripts>
  <siteHeader>site/header.html</siteHeader>  <!-- HTML to insert at the start of the body -->
  <themeToggle>false</themeToggle>  <!-- leave out the light/dark button -->
  <inputDirectories>  <!-- several modules merged into one spec, see Build options -->
    <dir>${project.build.directory}/junit-jupiter</dir>
    <dir>${project.basedir}/../other-module/target/junit-jupiter</dir>
  </inputDirectories>
</configuration>
```

Or use command-line properties:
```bash
mvn tabletest-reporter:report -Dtabletest.report.format=markdown
```

#### Generating with Gradle

Run the task:
```bash
./gradlew reportTableTests
```

The task writes the documentation to `build/generated-docs/tabletest/`.

**Configuration options:**
```kotlin
tableTestReporter {
  format.set("markdown")  // default: "asciidoc"
  inputDir.set(layout.buildDirectory.dir("junit-jupiter"))
  outputDir.set(layout.buildDirectory.dir("generated-docs/tabletest"))
  indexDepth.set("infinite")  // levels in index (1, 2, ..., or "infinite")
  generatedAt.set("2026-07-20T14:32:09Z")  // pin the report's timestamp, see below
  configFile.set(layout.projectDirectory.file("tabletest-reporter.yaml"))  // the sidecar file, see Configuring the Report
  siteStylesheets.add("../site/site.css")  // the hosting site's look, see Configuring the Report
  siteScripts.add("../site/site.js")
  siteHeader.set(layout.projectDirectory.file("site/header.html"))
  themeToggle.set(false)  // leave out the light/dark button
  inputDirs.from(layout.buildDirectory.dir("junit-jupiter"))  // several modules merged into one spec, see below
}
```

## Formats

### Choosing a format

The three built-in formats are not interchangeable, and picking one is picking a publishing
route. One rule decides which features a format gets. A feature that changes the **data** a page carries
reaches every format that can express it. A feature that changes how a page **looks** reaches HTML
alone.

| Format | What it is for | What it carries |
|---|---|---|
| `html` | the publishable destination — put it on a web server as it stands | self-contained pages, inline CSS and JavaScript, sidebar, search, breadcrumbs, footer, whitespace markers, every column role |
| `asciidoc` | source for an Asciidoctor or Antora pipeline | the table, the titles, the descriptions, and roles (`[.lines]`, `[.value-set]`) for the downstream renderer to style |
| `markdown` | interchange that renders anywhere — GitHub, Docusaurus, MkDocs | the table, the titles, the descriptions; plain, with no roles |

**Neither text format carries breadcrumbs, navigation or a footer.** That is deliberate rather
than missing. A site generator builds those from its own page tree, and it decides where your spec is nested. A
trail the reporter wrote would therefore name different ancestors than the site's, and both would
render. You may want a fact the generator cannot know, such as when the report was generated. Put it in
the `frontMatter` block of an extension template — see [Custom Templates](#custom-templates).

**The default is `asciidoc`** where you name no format, in every entry point. If you intend to
publish the result directly, set `html` explicitly.

A format of your own is a pair of templates rather than a setting, so it lives with the templates
— see [Defining a format of your own](#defining-a-format-of-your-own).

### Listing available formats

You can list all available output formats (built-in and custom) using the following commands:

**Maven:**
```bash
mvn tabletest-reporter:list-formats
```

**Gradle:**
```bash
./gradlew listTableTestReportFormats
```

**CLI:**
```bash
tabletest-reporter --list-formats
```

The output shows all available formats, sorted alphabetically. By default, you'll see the built-in formats:
```
asciidoc
html
markdown
```

When using custom templates with additional formats, those will also appear in the list.

### The HTML format

The `html` format renders self-contained living documentation, and needs no Asciidoctor step.
Each page is a standalone `.html` file, with its CSS and JavaScript inside it and no external
reference. The output tree therefore works directly on any static host, GitHub Pages included.

```bash
tabletest-reporter -f html -i target/junit-jupiter -o target/generated-docs/tabletest
```

Each table page includes:
- wide, autowidth tables in a horizontal-scroll wrapper with a sticky header row and first column
- nested collections rendered structurally (lists, sets, and maps with distinct markers)
- a pass/fail badge, per-row and per-cell status colouring, and collapsible failure details
- expectation- and scenario-column emphasis, a roles legend, per-page row filter, and a
  "failing only" toggle
- a light/dark theme toggle and a print stylesheet

Every entry carries a status dot. The page also states its scenario pass rate, rolled up from the
tables beneath it: "N of M scenarios broken", or "All N scenarios hold".

The tree writes out every page below it, and folds all but the top level away. A spec of forty
rules therefore opens on a list of its features, and not on every rule at once. A folded entry
stays in the page, so a browser search finds it, and a printed copy shows every level open.

Every page also carries a breadcrumb trail of the pages above it: root package, then class, then
table. A menu button opens a navigation drawer, holding the whole-report tree with status dots
throughout. The branch that holds the current page arrives open and marked. You can jump
anywhere from any page. The drawer slides in over the content, so a wide table keeps the full
page width.

The drawer also holds a search box, and that box searches the whole report: every page's title,
description, headers and cell values. It lists the matching pages, with their status dots, to
jump to. One `tabletest-search-index.js` backs the search, written once to the output root and
linked from each page by a relative prefix. Search therefore works offline, over `file://`, and
under any subpath, and makes no external request.

Every link and asset reference is relative, so the generated tree deploys unchanged under a
project subpath. GitHub *project* Pages, served from `/<repo>/`, is such a subpath. The
`tabletest-search-index.js` asset sits at the output root, beside the root `index.html`.

#### Showing what changed since an earlier run

The reporter can compare the run with an earlier one. The report then gets a page *What
changed*, and the root index links to it. The page shows the new, changed and removed rows, and what
the old code gave for each of them beside the expected value.

Git has the old code, so you do not need to keep anything while you work. Take the old code to a folder
of its own. Run its own tests there, and then your tests:

```bash
git worktree add --detach ../old-code $(git merge-base HEAD origin/main)
mvn -f ../old-code/pom.xml test -Dmaven.test.failure.ignore=true
mv ../old-code/target/junit-jupiter ../old-code/results-before

rm -r ../old-code/src/test && cp -R src/test ../old-code/src/test
mvn -f ../old-code/pom.xml test -Dmaven.test.failure.ignore=true
```

Then run your tests on your code, and make the report with the results of the two other runs:

```bash
mvn test tabletest-reporter:report -Dtabletest.report.format=html \
  -Dtabletest.report.before=../old-code/results-before -Dtabletest.report.beforeName=main \
  -Dtabletest.report.failedRuns=../old-code/target/junit-jupiter

git worktree remove --force ../old-code
```

The page is `target/generated-docs/tabletest/what-changed.html`. A `<format>` in your `pom.xml` wins
over the one on the command line.

With Gradle, the results are in `build/junit-jupiter`, and the format is `format.set("html")` in the
build file:

```bash
git worktree add --detach ../old-code $(git merge-base HEAD origin/main)
./gradlew -p ../old-code test --continue
mv ../old-code/build/junit-jupiter ../old-code/results-before

rm -r ../old-code/src/test && cp -R src/test ../old-code/src/test
./gradlew -p ../old-code test --continue

./gradlew test reportTableTests --before=../old-code/results-before --before-name=main \
  --failed-run=../old-code/build/junit-jupiter
git worktree remove --force ../old-code
```

To see the page for every pull request, let CI make it: see
[A page of changes for each pull request](#a-page-of-changes-for-each-pull-request).

**Where your tests do not compile with the old code**, because they call something new, the second run
gives no results. Leave it out, and copy the results of a run in which your new test fails. Make the
copy outside `target`, because `mvn clean` deletes that folder:

```bash
cp -R target/junit-jupiter ../results-failed
```

These are the options. The reporter searches each folder with all its subfolders, so one
folder can hold the results of several modules:

| Option | Maven | Gradle | CLI |
|---|---|---|---|
| The results of the old tests on the old code, which tell what is new | `<before>` | `before` or `--before` | `--before` |
| What you call that run, such as `main at 1a2b3c4`. The page then says *Compared with main at 1a2b3c4*. Optional | `<beforeName>` | `beforeName` or `--before-name` | `--before-name` |
| The results of your tests on the old code, or of a run that failed while you worked. They tell what the old code gave for a new row. Optional. The earliest run comes first | `<failedRuns>`, or `-D` with commas between | `failedRuns` or `--failed-run`, repeated | `--failed-run`, repeated |

Each table on the page has an address, made from its test class and method:
`what-changed.html#com.example.FareTest.chargesAFare`. A `#` after the title of the table links to it.
Spaces in a name become `-`.

A description that changed, of a table or of a test class, stands on the page with its lost and new
words marked. A change of line breaks or of the markup alone does not count.

A row shows the message of a failure where the earlier run does not say which column the failure is
about. A row says *not recorded* where no earlier run holds its result. A new table without any old result
has no such column. A table that you deleted shows as removed, but not when you deleted its whole
test class. The comparison needs the `html` format, and does not work with `--single-file`.

#### Reading a report from the keyboard

Tab reaches every row of both trees, Enter follows one, and Space opens or closes a feature.
The browser does all of that, and no script runs. These keys are new on top of it:

| Key | Does |
|---|---|
| <kbd>↓</kbd> <kbd>↑</kbd> | move between the rows you can see, in the drawer or an index page's own tree |
| <kbd>→</kbd> | open a feature, then step into it |
| <kbd>←</kbd> | close a feature, or step out to the one above |
| <kbd>Home</kbd> <kbd>End</kbd> | the first or last row you can see |
| <kbd>/</kbd> | open the drawer and jump to the search box |
| <kbd>m</kbd> | open or close the drawer |
| <kbd>Esc</kbd> | leave the search box, or close the drawer |
| <kbd>?</kbd> | list these keys on the page |

The arrow keys act only on a row that already holds focus. They still scroll a long rule page
everywhere else. A closed drawer is `inert`, so it stays out of the tab order until you open it.
An open drawer holds focus until you leave it.

Note for Safari readers. Safari does not move focus to a link with Tab. Turn that on in
Settings → Advanced → "Press Tab to highlight each item on a webpage". Hold <kbd>Option</kbd>
while you press Tab to reach a link without changing the setting. The arrow keys above work
either way.


#### Single-file mode

Add `--single-file` (`-s`) to assemble the whole report into **one** self-contained
`.html` instead of a directory tree:

```bash
tabletest-reporter -f html --single-file -i target/junit-jupiter -o target/generated-docs/tabletest
```

The file inlines every table as an anchored section, and embeds the search index. The sidebar and
the search jump to anchors in the page. An anchor is the path of the page, such as `order__totals`. A
nested class with the name of a table beside it gets a number, as in `order__totals-1`. The one `index.html` therefore has no sibling asset, and
no external reference at all. This is the most portable form: attach it
to a release, email or ticket where a directory of files is awkward. The multi-file tree
remains the default (better for GitHub Pages and per-page linking). Single-file mode
currently applies to the `html` format only.

To customise the markup, drop your own `table.html.peb` / `index.html.peb` into a template
directory — an exact filename match overrides the built-in template, as
[Custom Templates](#custom-templates) describes.

### The AsciiDoc format

The `asciidoc` format is source for an Asciidoctor or Antora pipeline, not a finished page. It
carries the data of a report and leaves the presentation to the renderer you run over it.

- A collection opens as a bulleted block, or a description list, **below** the cell. A table cell
  cannot hold one in AsciiDoc.
- Every literal is wrapped in `++` pass-through markers, so the value reaches the renderer as you
  wrote it. A pipe inside a value is escaped, because a pipe ends a cell.
- Whitespace you would otherwise have to count is written with glyphs: an open box for a space, an
  arrow for a tab.
- A column role reaches the value as an element role — `[.lines]`, `[.value-set]` — for your
  stylesheet to act on. [Styling for AsciiDoc](#styling-for-asciidoc) shows how.
- A `@Lines` cell is a literal block, so its lines show exactly as written: indentation, blank
  lines and markup characters included. A `@NamedLines` cell is a description list, with a
  literal block under each name. Two lines change on the way. Whitespace at the end of a line is
  written with glyphs. A blank first or last line holds a no-break space, because Asciidoctor
  drops a blank line at either end of a block.
- `frontMatter` is written as document attributes above the page.

Presentation the HTML report draws itself — the connectors of `@Tree`, the numbers of
`@Numbered` — does not reach AsciiDoc. Asciidoctor already opens each level of a tree below its
parent. The role is published, so a stylesheet can act on it.

### The Markdown format

The `markdown` format is interchange. It renders anywhere a reader is likely to open it: GitHub,
Docusaurus, MkDocs.

- A collection stays **inside** the cell, in the notation you wrote it in — square brackets for a
  list, braces for a set, `key: value` pairs for a map, nested to any depth. Markdown is the only
  format that can do this, so a reader meets the value spelled the way they would spell it.
- A pipe inside a value is escaped, because a pipe ends a cell.
- Whitespace is written with the same glyphs AsciiDoc uses.
- **No roles at all.** Markdown has nowhere to put a mark, so a scenario column, an expectation
  column and a value set are indistinguishable from any other column.
- `frontMatter` is written as a fenced YAML block above the page.

## Styling Columns

Every published cell carries the roles of its column. A role is a label the reporter writes onto
the cell, and a stylesheet decides what it looks like. Some roles the reporter works out for
itself; others a test declares.

Where a role ends up depends on the format:

| Format | A role becomes | You style it with |
|---|---|---|
| `html` | a CSS class on the cell | the `extra_stylesheet` block |
| `asciidoc` | an element role on the value | a stylesheet you give Asciidoctor |
| `markdown` | nothing — markdown has nowhere to put a mark | — |

### The roles the reporter derives

Five roles need no annotation from you. The reporter works each one out from the table, or from
what happened when the row ran:

| Role | Marks | Where it comes from |
|---|---|---|
| `scenario` | the column | the leading column your test does not declare, or the parameter you marked `@Scenario` |
| `expectation` | the column | a header ending in `?`, or matching [a pattern of your own](#test-side-options-junit-configuration-parameters) |
| `passed` | every cell of the row | the row passed when it ran |
| `failed` | every cell of the row | the row broke when it ran |
| `value-set` | the one cell | a set value met a parameter that is not a set, so the row ran once per value |

These are published exactly as a declared role is, and you restyle them the same way — the two
styling sections below apply to them without any difference.

### The roles a test can declare

Four roles are annotations you put on a test parameter. Each one changes how the HTML report
draws that column:

| Role | The cell holds | What the HTML report draws |
|---|---|---|
| `@Lines` | a list of lines — one block of text | a stacked monospace block, not a bulleted list |
| `@Tree` | a nested collection | each level opened below its parent, with a guide line |
| `@NamedLines` | a map from name to lines | each name as a caption over its own block |
| `@Numbered` | nothing of its own — it stacks on either of the two above | line numbers down the block |

An AsciiDoc report writes a `@Lines` or `@NamedLines` cell as literal blocks; see
[The AsciiDoc format](#the-asciidoc-format).

**`@Lines`.** A table keeps every row on one line, so a multi-line value is written as a list of
lines. The parameter takes those lines joined by newlines:

```java
@TableTest("""
    Scenario   | Source                             | Table Count?
    One table  | ["a | b", "1 | 2"]                 | 1
    Two tables | ["a | b", "1 | 2", "", "c", "3"]   | 2
    """)
void countsTables(@Lines String source, int tableCount) {
    assertEquals(tableCount, parser.parse(source).size());
}
```

Declare the parameter as a `List<String>` instead, and it takes the lines themselves. The published
cell does not change either way. The reporter publishes the value the row ran with, so the cell is
still the list of lines you wrote.

**`@Tree`.** The default map rendering puts a key beside its value, which walks a deep tree
sideways across the page. `@Tree` turns it downwards instead, with a guide line down each level
and a tick on each entry. The cell value does not change — only how it is drawn.

**`@NamedLines`.** A file and its contents is the case it serves, so the cell reads as a small
directory:

```java
@TableTest("""
    Scenario                   | Your template directory                                       | Table page?
    The name of the table page | [table.md.peb: ['# {{ title }} of note', 'Written by hand.']] | ['# Leap years of note', 'Written by hand.']
    Two names that both match  | [b-table.md.peb: ['# From B'], a-table.md.peb: ['# From A']]  | ['# From A']
    """)
void rendersWithYourTemplate(
        @NamedLines Map<String, List<String>> yourTemplateDirectory, @Lines List<String> tablePage) { ... }
```

The parameter is a plain `Map<String, List<String>>`, and there is no converter. Note that **a map
key is never converted**. Declaring `Map<Path, …>` therefore compiles, and then fails at the first
read. Resolve the name yourself where you write the files out.

**`@Numbered`.** Ask for it beside either of the block roles: `@Lines @Numbered` or `@NamedLines
@Numbered`. It earns its place on a block long enough that a reader needs to point at a line. On
two or three lines the digits are as wide as the text beside them, which is why it is off unless
you ask.

### A role of your own

Annotate an annotation with `@ColumnRole` and put it on a parameter:

```java
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
@ColumnRole
public @interface Ingredient {}
```

The reporter publishes the role as the annotation's simple name in kebab case, so `@SourceLines`
publishes `source-lines`. Name the token yourself with `@ColumnRole("...")` instead.

A role must be lower-case words joined by single hyphens. A role that names one the reporter
derives publishes anyway: the column takes that role's styling, and the reporter never treats it
as one.

### Styling for HTML

The built-in roles have no privileged path. The reporter draws a value from its shape — a list, a
set, a map or a literal — and puts the column's roles on the cell as CSS classes. Every built-in
role is then a rule in the stylesheet against that class, and nothing more. `@Numbered`, in full,
is:

```css
td.cell.numbered .coll.list { counter-reset: line; }
td.cell.numbered .coll.list > li { counter-increment: line; }
```

In the HTML report, `@Lines`, `@Tree`, `@NamedLines` and `@Numbered` are each an annotation plus
a stylesheet rule, and you can write the same thing. Add your rules through the `extra_stylesheet` block, in a
template that extends the built-in one. Name it with the hyphen form, because a template cannot
extend itself:

```pebble
{# my-table.html.peb #}
{% extends "table.html.peb" %}
{% block extra_stylesheet %}
td.cell.ingredient .literal { font-variant: small-caps; letter-spacing: 0.04em; }
{% endblock %}
```

Point the reporter at that template directory, and every cell of an `@Ingredient` column is drawn
your way.

**To restyle a built-in role**, write its selector again in the same block. The reporter emits
`extra_stylesheet` after the built-in stylesheet, so a rule of equal specificity that comes later
wins:

```css
td.cell.numbered .coll.list > li::before { content: counter(line) ". "; color: #999; }
```

**A colour on the scenario column must be solid.** That column stays in place while the others scroll
under it, and they show through a translucent background. Lay the colour over the page colour:

```css
td.cell.scenario { background: linear-gradient(rgba(46, 160, 67, 0.14), rgba(46, 160, 67, 0.14)), var(--tt-paper); }
```

The limit is worth knowing. Your CSS restyles the markup the reporter emits for the value's shape.
It cannot make the reporter emit different markup — for that, replace the page template, which
[Custom Templates](#custom-templates) covers.

### Styling for AsciiDoc

A role reaches an AsciiDoc report too, as an element role on the value, so you can style an
AsciiDoc report by the same roles. The route differs: this one styles the HTML **Asciidoctor**
produces, through a stylesheet you give Asciidoctor, and it applies once you have converted the
report. The built-in `html` format is styled through `extra_stylesheet` instead — the section
below covers that one.

**Understanding CSS Class Placement**

TableTest Reporter generates AsciiDoc with custom roles (`.scenario`, `.expectation`, `.passed`, `.failed`) that become CSS classes in HTML output. The reporter puts these classes on **an inline element inside a table cell**, such as a `span`, a `ul` or an `ol`. It does not put them on the `th` or the `td`.

To style cells based on their content's roles, use the CSS `:has()` selector:

```css
/* Scenario column - light yellow background */
:is(th, td):has(.scenario) {
    background-color: #fffacd;
    font-style: italic;
}

/* Expectation columns - light blue background */
:is(th, td):has(.expectation) {
    background-color: #add8e6;
}

/* Passed rows - light green background */
:is(th, td):has(.passed) {
    background-color: #90ee90;
}

/* Failed rows - light red background */
:is(th, td):has(.failed) {
    background-color: #ffcccb;
}

/* Expectation cells in passed rows - bold green */
:is(th, td):has(.expectation.passed) {
    background-color: #32cd32;
    font-weight: bold;
}

/* Expectation cells in failed rows - bold red */
:is(th, td):has(.expectation.failed) {
    background-color: #ff6347;
    font-weight: bold;
}
```

**Note:** use `:has(.classname)` and name no element type. A role can land on a different element,
depending on what the cell holds.

**Asciidoctor Maven Plugin Configuration**

Configure the [asciidoctor-maven-plugin](https://docs.asciidoctor.org/maven-tools/latest/) to use your custom stylesheet:

```xml
<plugin>
    <groupId>org.asciidoctor</groupId>
    <artifactId>asciidoctor-maven-plugin</artifactId>
    <version>3.2.0</version>
    <configuration>
        <sourceDirectory>${project.build.directory}/generated-docs/tabletest</sourceDirectory>
        <outputDirectory>${project.build.directory}/generated-html/tabletest</outputDirectory>
        <backend>html5</backend>
        <preserveDirectories>true</preserveDirectories>
        <attributes>
            <stylesheet>tabletest.css</stylesheet>
            <stylesdir>${project.basedir}/src/main/resources</stylesdir>
            <copycss>true</copycss>
        </attributes>
    </configuration>
</plugin>
```

Key attributes:
- `stylesheet` - Name of your CSS file
- `stylesdir` - Directory containing your CSS file
- `copycss` - Embeds CSS in each HTML file (set to `false` and use `linkcss` for external stylesheet)

See the [Asciidoctor stylesheet documentation](https://docs.asciidoctor.org/asciidoc/latest/docinfo/stylesheet/) for more options.

**Working Example**

A complete working example is available in the project's compatibility tests: [`compatibility-tests/junit-6-maven/`](compatibility-tests/junit-6-maven/)

## Custom Templates

TableTest Reporter uses [Pebble templates](https://pebbletemplates.io/) to generate documentation. You can customise the output by providing your own templates.

**Two approaches:**

1. **Template Extension** - Override specific parts (e.g., add front matter for Jekyll/Hugo)
2. **Template Replacement** - Completely replace the built-in templates

### Convention-based discovery

Custom templates are discovered automatically by naming convention:

- `*-table.adoc.peb` or `*-table.md.peb` - Custom table templates
- `*-index.adoc.peb` or `*-index.md.peb` - Custom index templates
- `*-class.html.peb`, `*-class.adoc.peb` or `*-class.md.peb` - Custom template for a page with all the tables of a class, which [`pagePer: class`](#one-page-for-each-class-pageper) writes
- `*-changes.html.peb` - Custom template for the page [What changed](#showing-what-changed-since-an-earlier-run)

The reporter picks up `custom-table.adoc.peb` or `jekyll-table.md.peb` by itself, for example.

**Precedence:**
1. Exact match (e.g., `table.adoc.peb`) - complete replacement
2. Pattern match (e.g., `custom-table.adoc.peb`) - extension template
3. Built-in template - default

### Configuring a custom template directory

**Maven Plugin:**
```xml
<configuration>
  <templateDirectory>${project.basedir}/templates</templateDirectory>
</configuration>
```

**Gradle Plugin:**
```kotlin
tableTestReporter {
  templateDir.set(file("templates"))
}
```

**CLI:**
```bash
java -jar tabletest-reporter-cli.jar \
  --template-dir templates \
  -f markdown \
  -i target/junit-jupiter \
  -o target/generated-docs/tabletest
```

### Template extension example

Extend built-in templates by overriding specific blocks. Create `jekyll-table.md.peb`:

```pebble
{% extends "table.md.peb" %}
{% block frontMatter %}---
layout: default
title: {{ title }}
---

{% endblock %}
```

Available blocks for tables:
- `frontMatter` - Content before the document (e.g., Jekyll/Hugo front matter)
- `title` - Table title
- `description` - Table description
- `table` - Entire table
  - `tableHeaders` - Table header row
  - `tableRows` - Table body rows
- `failures` - Failed row details section
- `footer` - Content after the document

Available blocks for indexes:
- `frontMatter` - Content before the document
- `title` - Index title
- `description` - Index description
- `contents` - List of child pages
- `footer` - Content after the document

The page of a class has the blocks of an index, and `tables` for the tables of the class.

### Template replacement example

Completely replace the built-in template. Create `table.adoc.peb`:

```asciidoc
= {{ title }}

Custom header content here.

[cols="{{ '1' | replicate(headers.size) | join(',') }}"]
|===
{% for header in headers %}
|{{ header.value }}
{% endfor %}

{% for row in rows %}
{% for cell in row %}
|{{ cell.value }}
{% endfor %}

{% endfor %}
|===

Generated on {{ generatedAt.label }}
```

### The template context

Every key below is available to a replacement template, and to a block you override in an
extension template.

**On every page, in every format:**

| Key | Holds |
|---|---|
| `title` | the page's display name |
| `description` | the page's description, where it has one |
| `name` | the page's own name, as it appears in the URL |
| `breadcrumbs` | the ancestor trail, each entry `label`, `href`, `current`; the page itself is last and has no `href` |
| `nav` | the whole report: `nav.home` (`label`, `href`, `current`) and `nav.tree` of nested entries |
| `assetRoot` | the relative prefix from this page back to the report root, e.g. `../../` |
| `generatedAt` | `datetime` (ISO 8601) and `label` (readable) for the run, or null |
| `site` | `label` and `url` of the hosting site, or null when no `site` is declared |

**A table page adds:**

| Key | Holds |
|---|---|
| `headers` | header cells, each with `value` and `roles` |
| `rows` | rows of cells, each with `value` and `roles` |
| `rowResults` | one entry per scenario, with `displayName`, `passed`, `status` (`passed`, `failed`, `known-issue` or `skipped`) and `errorMessage`: the message of a failure, or the reason for a known issue or a skip. A failed scenario also has `expected` and `actual`, the two values that the assertion compared, when the assertion library states them. Where the test run says which cell the failure is about, it has `expectedColumn`, the position of the column from 1, and `actualValue`, the value that the code gave in place of the cell |
| `featureDescription` | the description of the page this rule sits under, where it has one |

**An index page adds:**

| Key | Holds |
|---|---|
| `contents` | child pages, nested: `name`, `title`, `path`, `href` (the `path` with the file), `type` (`index` or `table`), `status`, and `contents` for its own children |
| `status` | the rollup below this page: `state` (`passed`, `failed`, `known-issue`, `skipped` or `neutral`), `total`, `passed`, `broken`, `knownIssues`, `skipped` |

The root index also has `changes` when the report compares two runs: `title`, `href` and `summary`, a
list of short texts such as `3 new rows`.

**The page of a class**, with [`pagePer: class`](#one-page-for-each-class-pageper), has the keys of an
index page, with nested classes only in `contents`. It adds `sections`, one entry per table with the
same keys as in a single-file report, and `tableStatus`, the rollup of those tables.

**A single-file report** has `title`, `description`, `nav`, `assetRoot`, `generatedAt`, `site`,
`searchData`, and `sections` — one entry per page, with `anchor`, `title`, `type`, `status`,
`level`, `description`, and `headers` / `rows` / `rowResults` for a table. It has **no**
`breadcrumbs`.

### What an extension template can reach

A template that extends a built-in one reads every context key above, inside the block it
overrides. It can also import the built-in macros and call them:

```pebble
{% extends "index.html.peb" %}
{% import "macros.html.peb" %}
{% block footer %}
  <p>Reviewed quarterly.</p>
  {{ docFooter(generatedAt, site) }}
{% endblock %}
```

Three things to know about the blocks themselves:

- **The three text-format blocks are not in the HTML templates.** The AsciiDoc and Markdown
  templates leave `frontMatter`, `title`, `description`, `table`, `tables`, `failures` and `contents`. The
  HTML templates leave `extra_stylesheet`, `footer`, `site_head`, `site_header` and `site_footer`.
- **A block must sit at the top level of the page template to be overridable.** A block written
inside a macro renders its default and ignores the override, without a word. A macro reaches the
page through `{% import %}`, which is not inheritance.
- **Quote a value that ends in an expression.** Pebble trims the newline straight after a `}}`, so
  a line ending in one joins the line below it. An unquoted
  `generated: {{ generatedAt.datetime }}` therefore puts the closing `---` on the value line, and
  the front matter stops parsing. Any character after the braces prevents it, and quotes are valid
  YAML for a timestamp.

#### Composing a value from several context keys

Most projects want [the `frontMatter` config section](#front-matter-for-a-site-generator-frontmatter)
instead — it needs no template at all. Write the block yourself when you need more than keys and
values, such as a value composed from several context keys:

```pebble
{% extends "table.md.peb" %}
{% block frontMatter %}---
title: "{{ title }}"
generated: "{{ generatedAt.datetime }}"
---

{% endblock %}
```

For AsciiDoc the same block carries document attributes instead:

```pebble
{% extends "table.adoc.peb" %}
{% block frontMatter %}:generated: {{ generatedAt.datetime }}
{% endblock %}
```

### Defining a format of your own

A format is a pair of templates. Name the pair after a format that exists and you replace it, as
above. Name it after one that does not, and you have defined a format. Put the templates in your
template directory, and the reporter can write XML, JSON, or whatever else you template.

**Requirements:**
- Both `table.{format}.peb` and `index.{format}.peb` must be present
- Format name becomes the file extension (e.g., "xml" → ".xml")

**Example: XML Format**

Create `table.xml.peb`:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<table title="{{ title }}">
    {% if description %}<description>{{ description }}</description>{% endif %}
    <headers>
    {% for header in headers %}
        <header>{{ header.value }}</header>
    {% endfor %}
    </headers>
    <rows>
    {% for row in rows %}
        <row>
        {% for cell in row %}
            <cell>{{ cell.value }}</cell>
        {% endfor %}
        </row>
    {% endfor %}
    </rows>
</table>
```

Create `index.xml.peb`:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<index name="{{ title ? title : name }}">
    {% if description %}<description>{{ description }}</description>{% endif %}
    {% for item in contents %}
    <item path="{{ item.path }}">{{ item.title }}</item>
    {% endfor %}
</index>
```

**Usage:**

Specify the custom format when running the reporter:

**Maven:**
```xml
<configuration>
  <format>xml</format>
  <templateDirectory>${project.basedir}/templates</templateDirectory>
</configuration>
```

**Gradle:**
```kotlin
tableTestReporter {
  format.set("xml")
  templateDir.set(file("templates"))
}
```

**CLI:**
```bash
java -jar tabletest-reporter-cli.jar \
  --template-dir templates \
  -f xml \
  -i target/junit-jupiter \
  -o target/generated-docs/tabletest
```

If an unknown format is specified, you'll get a helpful error message listing all available formats (both built-in and discovered custom formats).

## Output Structure

The reporter generates documentation that mirrors your test package structure. The output starts at the point where your package structure branches.

**Single test class** (`com.example.AuthenticationTest`):
```
generated-docs/tabletest/
├── index.adoc                    # Package index for 'example'
└── authentication-test/
    ├── index.adoc                # Test class index
    ├── login-validation.adoc     # Test method
    └── password-reset.adoc       # Test method
```

**Multiple classes in one package** (`com.example.AuthenticationTest` and `com.example.OrderTest`):
```
generated-docs/tabletest/
├── index.adoc                    # Package index for 'example'
├── authentication-test/
│   ├── index.adoc                # Test class index
│   ├── login-validation.adoc
│   └── password-reset.adoc
└── order-test/
    ├── index.adoc
    └── place-order.adoc
```

**Multiple packages** (`com.example.*` and `com.tools.*`):
```
generated-docs/tabletest/
├── index.adoc                    # Package index for 'com'
├── example/
│   ├── index.adoc                # Package index for 'example'
│   └── authentication-test/
│       ├── index.adoc
│       └── login-validation.adoc
└── tools/
    ├── index.adoc                # Package index for 'tools'
    └── parser-test/
        ├── index.adoc
        └── parse-json.adoc
```

The structure eliminates redundant directory levels—only the branching parts of your package hierarchy appear in the output. Directory and file names are kebab-case versions of your package, class, and method names.

### How names become filenames

The reporter reduces a `@DisplayName`, a Kotlin backtick name, or a camelCase method name to one
lowercase name. That name serves as a filename and as a URL segment. The reporter splits words on spaces, on underscores, and on camelCase boundaries. Every other run of punctuation or symbols becomes one hyphen.

Names outside plain ASCII are handled as follows:

| Name | Filename | Rule |
|---|---|---|
| `Leap Year Rules` | `leap-year-rules` | words split on spaces |
| `parseHTMLDocument` | `parse-html-document` | camelCase and acronyms split |
| `naïve façade` | `naive-facade` | accents fold to the base letter |
| `Grüße aus München` | `grusse-aus-munchen` | ligatures expand: `ß`→`ss`, `æ`→`ae`, `œ`→`oe` |
| `ÆØÅ` | `aeoa` | stroked letters fold: `ø`→`o`, `ł`→`l`, `đ`→`d`, `ð`→`d`, `ħ`→`h`, `ŧ`→`t` |
| `Satır sayısı` | `satir-sayisi` | the dotless `ı` becomes `i` |
| `Þingvellir` | `thingvellir` | `þ`→`th`, having no Latin base letter |
| `ﬁle ﬂow` | `file-flow` | compatibility forms reduce to what they stand for |
| `Москва` | `москва` | a name with no ASCII form keeps its own script |
| `日本語のテスト` | `日本語のテスト` | likewise for CJK, Greek, Devanagari, and the rest |
| `HTTP запрос` | `http-запрос` | one letter with no ASCII form is enough to keep the script |
| `Café Москва` | `café-москва` | such a name keeps its accents too |

A name written in its own script publishes as it stands. Such names are legal filenames on every
supported platform, and legal URLs once a browser percent-encodes them. GitHub Pages serves UTF-8
paths. A name with no letter and no digit falls back to `unnamed-` plus a stable hash of the name. Two
such names therefore still get two pages.

Two tables in the same class that reduce to the same filename are disambiguated with a numeric suffix (`-1`, `-2`).
A number that gives the filename of another table, or of the class, is skipped.
So are the folders of two test classes in the same package, in the order of their class names. A class that shares its name with a
package beside it gets a number, and the package keeps its name.

## Configuring the Report

Five of the report's settings live together in one optional sidecar file. The rest are options of
the build that runs the reporter.

### The sidecar file (`tabletest-reporter.yaml`)

Put `tabletest-reporter.yaml` in the project directory, or point at it with Maven `<configFile>`,
Gradle `configFile`, or the CLI `--config`. It holds five independent settings, and every one of
them is optional. The reporter reads the file when it generates the report, so changing any of
them needs no new test run. A project with no such file reports exactly as it did before.

#### Spec metadata

Without a sidecar file, the root index of a spec takes its title from the deepest common package
segment, such as "junit" or "example". An intermediate index page shows a lowercase package name.

Drop an optional `tabletest-reporter.yaml` in the project directory. It gives the spec a real
title and intro, retitles an intermediate page, and sets an explicit reading order for the
features:

```yaml
title: "TableTest Core — Specification"
intro: >
  Generated from the executable TableTest suite. Every scenario below runs in CI;
  a broken row means the documented behaviour regressed.
features:
  - name: formatter          # matches an index page by its path segment / slug, in any case
    title: "Table Formatter"
    description: >           # a paragraph introducing the feature on its own index page
      How a table is laid out, in the order the formatter works in.
    features:                # list order is the reading order (not alphabetical)
      - { name: extraction,   title: "Value Extraction" }
      - { name: displaywidth, title: "Display Width" }
  - name: examples
    title: "Worked Examples"
```

Everything is optional. A declared feature renders first, in the order you gave it. An undeclared
sibling follows, alphabetically.

The tables of a test class need no entry here. The report lists them in the order of the test
class, so move a test method to move its table.

The reporter draws a `description` under the feature's title on its index page, the way it draws a
test class's `@Description`. Use it for what the whole group has in common. An individual rule
then does not repeat it. A feature that matches no page is logged and skipped, so a
typo never fails the report.

#### Front matter for a site generator (`frontMatter`)

A site generator reads an AsciiDoc or Markdown report. It decides how each page looks, and where
that page sits in the site. Front matter is what you tell the generator. Declare it once:

```yaml
frontMatter:
  layout: report          # any key you like, written as declared
  type: docs
  title: $title           # filled by the reporter: the page's own title
  weight: $position       # filled by the reporter: its place in the reading order
  generated: $timestamp   # filled by the reporter: when the run happened
```

Markdown pages open with a fenced block and AsciiDoc pages with document attributes:

```markdown
---
layout: report
title: Leap years
weight: 2
generated: "2026-08-23T09:19:33Z"
---
```

```asciidoc
:layout: report
:title: Leap years
:weight: 2
:generated: 2026-08-23T09:19:33Z
```

**An HTML page carries none.** It is a finished page, and not source for a generator.

**Write the token as the value, never as the key.** Generators do not agree on what to call a
page's position. Hugo calls it `weight`, Docusaurus `sidebar_position`, a Jekyll theme `nav_order`,
and Antora `page-weight`. Antora exposes a custom attribute under no other prefix. Name the key
whatever your generator reads:

```yaml
frontMatter:
  sidebar_position: $position    # Docusaurus
  page-weight: $position         # Antora
  nav_order: $position           # Jekyll
```

There are three tokens: `$title`, `$position` and `$timestamp`. The reporter writes everything else as you declared it. A value that only looks like a token stays as it stands, and the reporter warns. A typo therefore never fails a report. Write `$$` for a literal value that begins with a dollar sign.

A derived value that does not apply to a page leaves its key out, rather than writing it empty. A
position on the root index is such a value, because the root has no siblings. Keys keep the order
you declared them in. A value is quoted only where YAML would otherwise read it back as something
else.

**`$position` is the one worth knowing about.** The `features:` section above declares the reading
order of your spec. A site generator sorts the pages alphabetically without it, and loses your curation at the boundary. With it, the published site reads in the order you chose.

The `frontMatter` template block still works and takes precedence — see
[Custom Templates](#custom-templates) for when you need more than keys and values.

#### Linking back to your site (`site`)

Every link inside a generated report is relative within its own tree. A reader who reaches
the spec from your site therefore has no way back to it. Add a `site` section to the same
`tabletest-reporter.yaml` to put one link in the footer of every HTML page:

```yaml
site:
  label: "TableTest"                 # the link text; defaults to the address itself
  url: "https://tabletest.org/"      # used exactly as written
```

The reporter never resolves the address against the report's own tree. A root-relative `/` or
`/docs/` therefore works for a site that hosts the spec below it, and an absolute URL works from
anywhere. Without a `site` section the footer holds the attribution alone, as before.

Each of the three HTML page templates leaves the footer as a `footer` block, and the link has a
`siteLink(site)` macro of its own. A template of yours can override the block, or call the macro
to place the same link elsewhere. See [Custom Templates](#custom-templates).

#### Adding your site's look and navigation (`site`)

A site that hosts the HTML report can put its own navigation and its own look on every page, so
the report sits among its other pages. Declare the site's stylesheets and scripts in the same
`site` section, and the reporter writes the tags. Nothing has to change the pages after the
reporter writes them.

```yaml
site:
  stylesheets: ["../site/site.css"]   # a <link> after the reporter's own style, in this order
  scripts: ["../site/site.js"]        # a <script defer> at the end of each page, in this order
  themeToggle: false                  # leave out the reporter's light/dark button
```

- **A relative address resolves against the report root.** You write one address, and a page at
  any depth loads the same file. An address with a scheme (`https://…`) or one that starts with a
  slash reaches the page as written.
- **The reporter does not check that the file exists.** Your site can write its files before or
  after the report, so a script can draw navigation that changes without a new report.
- **A stylesheet of the site comes after the reporter's own style**, so a rule of the site wins.
  **A script of the site ends the page**, after the reporter's scripts, so the page is complete
  when it runs.
- **`themeToggle: false` leaves out the button, not the mode.** Use it when your site brings its own
  light/dark button. The page still applies the reader's last choice. The contract between the two
  buttons is the `data-theme` attribute on `<html>` (`light` or `dark`; without it, the page
  follows the reader's system) and the browser's `localStorage` key `tabletest-theme`, which
  holds `light` or `dark`.
- **Your button writes `tabletest-theme`, not only `data-theme`.** The reporter's theme script runs
  in the body, after your head file, and sets `data-theme` from that key. To follow the reader's
  system again, remove the key and the attribute.
- **Your rules can use the report's colours and type.** The reporter declares them as custom
  properties on `:root`, and the light, dark and print palettes all set the same names. A site
  rule such as `body { background: white; }` replaces the report's paper; write
  `body { background: var(--tt-paper); }` to keep it.

  | Property | Is |
  |---|---|
  | `--tt-paper` | the page background |
  | `--tt-raised` | a raised surface: a table header, the drawer, a dialog |
  | `--tt-ink`, `--tt-ink-soft` | the main text, the secondary text |
  | `--tt-rule`, `--tt-rule-strong` | a light line, a line that must show |
  | `--tt-accent`, `--tt-accent-wash` | links and marks, and a pale fill of that colour |
  | `--tt-pass`, `--tt-fail`, `--tt-fail-wash` | a verdict that holds, one that broke, and a pale fill for it |
  | `--tt-marker`, `--tt-shade` | quiet markers and placeholders, the shadow over a scrolled edge |
  | `--tt-font-sans`, `--tt-font-mono` | the text typeface, the code and cell typeface |

  The names are a contract: a name that goes or changes is a major version. A value can change in
  any release. **The report reads only the `--tt-` names**, so a site's own `--accent` or `--paper`
  does not restyle the report. The names without the prefix, which 1.6.0 published, still hold the
  same values for a rule that reads them. They are deprecated and go in 2.0.
- **Your own pages can use the report's look too.** An HTML report writes `tabletest-tokens.css`
  at the report root, with the same names and values. Link it from any page of your site:

  ```html
  <link rel="stylesheet" href="/spec/tabletest-tokens.css">
  ```

  Each colour holds a light and a dark value, written as `light-dark(light, dark)`. It takes the
  one that matches the CSS `color-scheme` of the element that uses it. So set `color-scheme` from
  your site's own light/dark choice, as most site themes already do. A page that keeps the
  reader's choice in `data-theme` on `<html>`, as the report's pages do, needs nothing more: the
  file sets `color-scheme` from that attribute. A page that sets no `color-scheme` gets the light
  colours. `light-dark()` needs Chrome 123, Firefox 120 or Safari 17.5, and a script that reads a
  colour with `getPropertyValue` gets the `light-dark(…)` text, not one colour. The file has no
  print colours. The report's own pages do not depend on the file, and they work in older
  browsers too.

  The file's first line names the version of the token set, `/* tabletest-tokens 1 */`, and
  `tabletest-pages.json` carries the same number as `"tokens": 1`, so a site's build can check it.
  A single-file report and the Markdown and AsciiDoc formats write no tokens file. A
  `tokens.css.peb` in your template directory replaces the file.

**A build option wins over the sidecar.** A tool that runs the reporter for a site can pass the
same settings without editing the project's `tabletest-reporter.yaml`. An option replaces the
sidecar's value when it is set, and leaves it in place when it is not:

| Setting | Maven | Gradle | CLI |
|---|---|---|---|
| Stylesheets | `<siteStylesheets>` | `siteStylesheets` | `--site-stylesheet`, repeated |
| Scripts | `<siteScripts>` | `siteScripts` | `--site-script`, repeated |
| Mode button | `<themeToggle>false</themeToggle>` | `themeToggle.set(false)` | `--no-theme-toggle` (`--theme-toggle` keeps it) |

**For plain HTML without a script**, such as a static top bar, name a file for each place. The files
named in `tabletest-reporter.yaml` resolve against that file's directory. The reporter inserts each
file as written:

```yaml
site:
  head: site/head.html        # at the end of <head>, after the site's stylesheets
  header: site/header.html    # at the start of <body>
  footer: site/footer.html    # at the end of <body>, before the site's scripts
```

Each build option replaces the matching sidecar setting. The other includes still use the
sidecar. A relative path resolves against the CLI's working directory or the Maven or Gradle
project directory.

| Include | Maven | Gradle | CLI |
|---|---|---|---|
| End of `<head>` | `<siteHead>` | `siteHead` | `--site-head` |
| Start of `<body>` | `<siteHeader>` | `siteHeader` | `--site-header` |
| End of `<body>` | `<siteFooter>` | `siteFooter` | `--site-footer` |

In Gradle, set the property from the task's output provider when another task writes an include.
Gradle runs that task before rendering and regenerates the report when the include changes.

The header file is the first thing in `<body>`, and the report's margins sit inside `<main>`, so a
top bar can span the whole page. The reporter's own rules reach only `<main>`, the navigation
drawer and the keyboard-help dialog, so your header and footer keep your site's look.

One file serves every page, and it can ask for three values the reporter fills in for each page:

| In the file | On the page | For example |
|---|---|---|
| `$root` | the relative path from the page up to the report root | `<a href="$root../">Home</a>` links correctly from any depth |
| `$path` | the page's own path without its extension, empty for the root page | `<nav data-here="$path">` lets a script mark the current page |
| `$id` | the page's ID (see below), empty for a table with no method name | `<div data-spec-id="$id">` gives a script of the site the ID to look up |
| `$$` | one dollar sign | |

The values are escaped for HTML, so a token can stand inside an attribute. They are not encoded
for a URL: an ID holds a `#`, which ends the query of a link. A script that puts the ID into a URL
encodes it first, with `encodeURIComponent`. A missing include leaves its place empty and logs a
warning. This also applies when a build option names a missing file.

**A script of the site reads the page it runs on** from the `<html>` element. In a single-file
report, each `<section>` carries the same attributes:

```html
<html lang="en" data-page-kind="table" data-page-path="orders/order-test/order-items"
      data-page-id="com.example.orders.OrderTest#orderItems" data-report-root="../../">
```

| Attribute | Value |
|---|---|
| `data-page-kind` | `table`, `suite` (a test class) or `folder` |
| `data-page-id` | the page's ID: `<className>#<methodName>` for a table, the class name for a suite, the package for a folder (such as `com.example.orders`) |
| `data-page-path` | the page's own path without its extension, empty for the root page |
| `data-page-variant` | only on a table page whose test publishes several pages: for an overloaded JUnit method, its parameter types, such as `(int, String)` |
| `data-report-root` | only on `<html>`: the way from the page up to the report root, such as `../../`, and `./` on the root page and in a single-file report |

A site that keeps its links relative to the report root resolves them against `data-report-root`.
This works when the site does not know the base path it is served under:

```js
const root = new URL(document.documentElement.dataset.reportRoot, location.href);
const link = new URL("../guide/hosting/", root);
```

**A site's script can add its own links to a page.** Each HTML page leaves an empty slot for
them, such as the places in an app where a rule acts, or the guide pages that explain it. An
empty slot takes no space:

```html
<div class="site-slot" data-site-slot="page-links"></div>
```

| Slot | Where | Pages |
|---|---|---|
| `page-links` | at the end of the masthead, under the description | a table or class page; in a single-file report, each table and class section, before its table |
| `index-links` | after the masthead, above the list of contents | a folder page; in a single-file report, the top of the report and the end of each folder section |

The slot names and places are a contract: a new slot is a minor version, and a slot that goes or
moves is a major version. The script finds the page through the `data-page-*` attributes, and in a
single-file report through the attributes of the slot's section.

**Put your links in the link box**, and the report's stylesheet styles them like the rest of the
page. Several boxes can share one slot. The markup and its class names are a contract with the same
version rule as the slots:

```html
<aside class="site-links" data-links="atlas">
  <h2 class="site-links-heading">Where in the app</h2>
  <ul>
    <li><a href="…"><img src="…" alt=""><span class="site-link-title">Settings › Backup</span>
        <span class="site-link-detail">The Export button, 1 step away</span></a></li>
  </ul>
</aside>
```

- The `img` and the detail are optional. A picture shows at 48 by 48 pixels.
- `data-links` names whatever fills the box, so your stylesheet can style one kind of box.

**Give a script its data as JavaScript, not JSON.** A browser blocks `fetch` of a JSON file on a
`file://` page, so a report opened from disk would lose the links. Write the data as a script and
load it with `site.scripts`, before the script that fills the slot:

```js
// site/links.js, written by your site's build
window.siteLinks = {"com.example.orders.OrderTest#orderItems": [{"title": "Orders", "href": "../guide/orders/"}]};
```

The ID comes from the test, so it stays the same when a title or a display name changes. It
changes when the test class moves to another package or the method is renamed. An ID names a test,
not a page: the overloads of one method share it, and `variant` tells their pages apart. A site
names a page by its ID and its variant together.

**A site's build reads the list of pages** from `tabletest-pages.json` at the report root. The
reporter writes it in every format. A single-file report is one file by promise, so it writes no
list, and it deletes the list of an earlier report in the folder:

```json
{
  "version": 1,
  "pages": [
    {"kind":"folder","id":"com.example.orders","path":"","href":"index.html","title":"orders","status":"pass"},
    {"kind":"suite","id":"com.example.orders.OrderTest","path":"order-test","href":"order-test/index.html","title":"Orders","status":"pass"},
    {"kind":"table","id":"com.example.orders.OrderTest#orderItems","path":"order-test/order-items","href":"order-test/order-items.html","title":"Order items","status":"fail"}
  ]
}
```

| Key | Value |
|---|---|
| `kind`, `id`, `path`, `variant` | as in the `data-page-*` attributes above; `id` and `variant` only where the page has one |
| `href` | the file that opens the page, relative to the report root, in the format of the run; for a table on the page of its class, the file and the place on it |
| `title` | the title a reader sees |
| `status` | `pass`, `fail`, `known-issue` when a row has a known issue and none failed, `skip` when a row was skipped and none is worse, or `none` when no row ran |

A report that [shows what changed](#showing-what-changed-since-an-earlier-run) has one more key,
`changes`, beside `pages`. It names the page and links to each table on it, a removed table too:

```json
"changes": {"href":"what-changed.html","before":"main at 1a2b3c4","tables":[
  {"id":"com.example.orders.OrderTest#orderItems","href":"what-changed.html#com.example.orders.OrderTest.orderItems"}
]}
```

`before` is the name that you gave the earlier run, and is absent without one. A table has a `variant`
where its page has one.

A script on a report page does not need the list: it reads its own page from `<html>`.

Markdown and AsciiDoc pages carry none of this: a site generator builds their chrome itself. Each
of the three HTML page templates leaves these places as blocks: `site_head` for the stylesheets and
the head file, `site_header` for the header file, and `site_footer` for the footer file and the
scripts. A template of yours can override any of them.

#### Selecting what publishes (`publish`)

By default every table that ran publishes. Add a `publish` section to the same
`tabletest-reporter.yaml` to hold pages back. It applies at
report time, so changing what publishes needs no new test run. No test-framework tag is involved:

```yaml
publish:
  exclude:
    - parsing                            # this feature page and everything below it
    - converting/convert-with            # one table page
    - "**/kotlin-*"                      # any page whose name starts with "kotlin-"
  include:
    - converting/convert-with/precedence # re-admitted, though its class is excluded
```

Paths name pages the way the report's URLs do: the page names from the root index down,
separated by `/`. A name matches in any case, so `drinkwindow` and `DrinkWindow` name the same
page; a feature `name` matches the same way. Within a name, `*` matches any part of it; a whole segment of `**`
matches any number of levels. Excluding a page takes its whole subtree with it, and a
feature page left with nothing published under it disappears too. `include` wins over
`exclude`, so a single rule table can still publish from an otherwise internal class. A
path matching no page is logged and skipped, like a mistyped feature name.

#### One page for each class (`pagePer`)

By default the report writes a page for each table. Add `pagePer: class` to have all the tables of a
test class on the page of the class:

```yaml
pagePer: class
```

- The page shows the title and the description of the class once. Each table has its own title below
  them, also where the class has only one table.
- In HTML, a class with several tables has a list of them at the top of its page, and one filter for
  all their rows.
- A `@Nested` class has a page of its own.
- The address of a table is a place on the page, such as `order-test/index.html#table-place-order`. In
  `tabletest-pages.json` it is the `href` of the table. An old link to the page of a table no longer
  works.
- In Markdown, the place is an HTML anchor, `<a id="table-place-order"></a>`, above the title of the
  table.
- In HTML, each table carries its own [`data-page-*` attributes and `page-links` slot](#adding-your-sites-look-and-navigation-site),
  as in a single-file report.

This holds for HTML, AsciiDoc and Markdown. A format of your own writes a page for each table.
`pagePer: table` is the default.

If you have a template of your own for a table or an index page, add one for the page of a class. The
reporter does not use the other two for it.

### Build options

These are options of the build that runs the reporter, and not of the sidecar file.

#### Pinning the report's timestamp (`generatedAt`)

Every page states when the report was generated. The reporter reads the clock, so two runs of
the same tests write two different pages. A build that compares its own output then sees a change
every time. Pin the instant, and the same tests give you the same bytes:

```bash
mvn tabletest-reporter:report -Dtabletest.report.generatedAt=2026-07-20T14:32:09Z
./gradlew reportTableTests                      # generatedAt.set("2026-07-20T14:32:09Z")
tabletest-reporter --generated-at 2026-07-20T14:32:09Z -i target/junit-jupiter
```

The value is an ISO-8601 instant. Any other value fails the build, and never falls back to the
clock. The reporter does not read `SOURCE_DATE_EPOCH` itself, because a report that changes with
its environment is the fault being fixed. A reproducible build passes its own value in:

```bash
mvn tabletest-reporter:report \
  -Dtabletest.report.generatedAt="$(date -u -d "@$SOURCE_DATE_EPOCH" +%Y-%m-%dT%H:%M:%SZ)"
```

A report states the timestamp in UTC, whatever zone the build ran in. The label a reader sees
drops the sub-second precision.

#### Old pages in the output directory

The reporter deletes a page that the last report in the directory has and the new one does not: the page of
a test that has a new name, is gone, did not run, or is now [excluded](#selecting-what-publishes-publish). It knows
the last report from its `tabletest-pages.json`, so it never deletes a file that it did not write. It deletes
only pages in the format of the new report. Give each report a directory of its own: a second report in the
same directory and format replaces the first.

#### Multi-module builds (one spec from several modules)

A single spec can span the modules of a multi-module build. The report tree comes from the
test class names inside the YAML, not from where the files sit, so modules merge into one
package hierarchy. The reporter skips a listed directory that does not exist, and warns. A partial build therefore still publishes what it has.

**Maven** — let the plugin walk the reactor:
```bash
mvn tabletest-reporter:aggregate
```
The `aggregate` goal runs on the aggregator project and writes one report to its output directory.
It finds each module's TableTest output the way the `report` goal finds its own: the JUnit output
directory a module configures, or that module's `target/junit-jupiter`.

Name the directories yourself instead, which is the route to take where the goal cannot run inside
the reactor. Use `<inputDirectories>` on the `report` goal, as the
[Maven configuration options](#generating-with-maven) show, or:
```bash
mvn tabletest-reporter:report -Dtabletest.report.inputDirectories=target/junit-jupiter,../other/target/junit-jupiter
```

**Gradle** — list the subprojects' directories:
```kotlin
tableTestReporter {
  inputDirs.from(
    layout.buildDirectory.dir("junit-jupiter"),
    project(":other-module").layout.buildDirectory.dir("junit-jupiter")
  )
}
```

**CLI** — repeat `-i`:
```bash
tabletest-reporter -i core/target/junit-jupiter -i junit/target/junit-jupiter
```

Where two modules published the same test class, the most recently written output wins —
the same rule that settles repeated runs within one directory. The report then has only the
tables of that output.

#### Input directory resolution

When you run the reporter, it needs to find the YAML files generated during your test run. In most cases, this is handled automatically.

**Resolution order:**

1. **Explicit configuration** — name an input directory, through plugin config or the CLI `-i`
option, and the reporter uses it directly
2. **Build tool detection** — The Maven and Gradle plugins read the JUnit output directory from your build configuration:
   - **Maven:** From Surefire's `configurationParameters` (`junit.platform.reporting.output.dir` property)
   - **Gradle:** From the test task's system properties or JVM argument providers
3. **Properties file** — From `junit.platform.reporting.output.dir` in `src/test/resources/junit-platform.properties`
4. **Convention fallback** — `<buildDir>/junit-jupiter` (e.g., `target/junit-jupiter` or `build/junit-jupiter`)

At each step, the reporter checks whether the candidate directory contains `TABLETEST-*.yaml` files. The first directory with matching files is selected.

**When auto-detection works (no configuration needed):**

- Standard Maven projects using Surefire (output goes to `target/junit-jupiter/`)
- Standard Gradle projects (output goes to `build/junit-jupiter/`)
- Projects configuring `junit.platform.reporting.output.dir` via Surefire, Gradle test task properties, or `junit-platform.properties`
- Gradle projects using custom output directories via `jvmArgumentProviders` or system properties (the Gradle plugin detects these automatically)

**When you need to specify the input directory explicitly:**

- **Non-standard engine IDs** — JUnit writes to `<buildDir>/<engine-id>/` by default. If your engine is not `junit-jupiter`, the convention fallback won't match
- **IDE-specific output directories** — When running tests from an IDE, outputs may go to a different location than the build tool expects
- **Custom `OutputDirectoryCreator` implementations** — If you've customised where JUnit writes report files
- **CLI without a build directory** — The CLI falls back to `target/junit-jupiter` or `build/junit-jupiter`; if neither exists, you must specify `-i`

**Configuring the input directory:**

Maven:
```bash
mvn tabletest-reporter:report -Dtabletest.report.inputDirectory=/path/to/yaml/files
```

Gradle:
```kotlin
tableTestReporter {
  inputDir.set(file("/path/to/yaml/files"))
}
```

CLI:
```bash
java -jar tabletest-reporter-cli.jar -i /path/to/yaml/files
```

### Test-side options (JUnit configuration parameters)

Configure TableTest Reporter through [JUnit Platform configuration
parameters](https://docs.junit.org/current/running-tests/configuration-parameters.html).

**`tabletest.reporter.expectation.pattern`**

Defines a regular expression pattern to identify expectation columns in your test tables. By default, the reporter treats a column ending with `?` as an expectation.

Default: `.*\?$` (columns ending with question mark)

Example in `junit-platform.properties`:

```properties
# Prefix convention: "Expected Result", "Expected Value"
tabletest.reporter.expectation.pattern=^Expected.*

# Suffix convention: "resultExpected", "valueExpected"
tabletest.reporter.expectation.pattern=.*[Ee]xpected$

# Parenthetical notation: "value (expected)"
tabletest.reporter.expectation.pattern=.*\\(expected\\)$
```

## Publishing Your Documentation

The `html` format publishes as it stands. Every page is self-contained, and every link is
relative. Copy the output directory to a static host, with no build step. The
AsciiDoc and Markdown formats are intermediate sources for a toolchain you already run:

- **HTML:** Copy the output directory to any static host — no conversion step
- **AsciiDoc:** Use Asciidoctor Maven/Gradle plugins to convert to HTML
- **Markdown:** Use your static site generator (Jekyll, Hugo, MkDocs, etc.)

### GitHub Pages via Actions

Living documentation is only worth publishing if it keeps up with the code, which means
generating it in CI rather than committing it. The workflow below runs the tests, generates
the HTML report, and deploys it to Pages. The reporter builds the report from a test run, so the `test` phase must run in the same invocation as the `report` goal.

```yaml
name: Publish living documentation

on:
  push:
    branches: [main]
  # Optional: rebuild on a schedule so the docs track the code even without a push
  schedule:
    - cron: '30 6 * * *'

permissions:
  contents: read
  pages: write
  id-token: write

# Let a running deployment finish rather than cancelling it
concurrency:
  group: "pages"
  cancel-in-progress: false

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '21'   # the reporter's JUnit extension needs 21+
          cache: 'maven'
      - name: Generate living documentation
        run: >
          mvn test org.tabletest:tabletest-reporter-maven-plugin:report
          -Dtabletest.report.format=html
          --no-transfer-progress
      - uses: actions/configure-pages@v4
      - uses: actions/upload-pages-artifact@v3
        with:
          path: target/generated-docs/tabletest

  deploy:
    needs: build
    runs-on: ubuntu-latest
    environment:
      name: github-pages
      url: ${{ steps.deployment.outputs.page_url }}
    steps:
      - id: deployment
        uses: actions/deploy-pages@v4
```

For a multi-module build, swap the generate step for the `aggregate` goal so every module
lands in one spec:

```yaml
      - name: Generate living documentation
        run: >
          mvn test org.tabletest:tabletest-reporter-maven-plugin:aggregate
          -Dtabletest.report.format=html
          --no-transfer-progress
```

GitHub serves Project Pages from `/<repo>/`, which the report handles with no configuration —
all its links and assets are relative.

### A page of changes for each pull request

This workflow makes the page [What changed](#showing-what-changed-since-an-earlier-run) for a pull
request, and stores the report as an artifact of the run. GitHub checks out a merge commit, so its
first parent `HEAD^1` is the old code. No results from the main branch are stored.

```yaml
name: What changed

on: pull_request

permissions:
  contents: read

jobs:
  what-changed:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
        with:
          fetch-depth: 2   # the merge commit and its parents
      - uses: actions/setup-java@v6
        with:
          distribution: 'temurin'
          java-version: '21'
          cache: 'maven'
      - name: Run the old tests on the old code
        run: |
          git worktree add --detach ../old-code HEAD^1
          mvn -B -f ../old-code/pom.xml test -Dmaven.test.failure.ignore=true
          mv ../old-code/target/junit-jupiter ../old-code/results-before
      - name: Run the new tests on the old code
        run: |
          rm -r ../old-code/src/test && cp -R src/test ../old-code/src/test
          # Without results where the new tests do not compile with the old code
          mvn -B -f ../old-code/pom.xml test -Dmaven.test.failure.ignore=true || mkdir -p ../old-code/target/junit-jupiter
      - name: Run the new tests on the new code and make the report
        run: >
          mvn -B test org.tabletest:tabletest-reporter-maven-plugin:report
          -Dmaven.test.failure.ignore=true
          -Dtabletest.report.format=html
          -Dtabletest.report.before=../old-code/results-before
          "-Dtabletest.report.beforeName=$GITHUB_BASE_REF"
          -Dtabletest.report.failedRuns=../old-code/target/junit-jupiter
      - uses: actions/upload-artifact@v7
        with:
          name: what-changed
          path: target/generated-docs/tabletest
```

Download the artifact and open `what-changed.html`. This job ignores failed tests, because the page
shows them, so keep the job that runs your tests as well.

### Other hosting options

| Where | How | Good for |
|---|---|---|
| **GitHub Pages** | The workflow above | The default: a browsable URL that tracks `main` |
| **Build artifact** | `actions/upload-artifact` on the output directory | Private repos, or docs not meant to be public |
| **Per-PR preview** | Deploy the output to a preview environment keyed by PR number | Reviewing how a change reads before it merges |
| **Release asset** | Attach the `--single-file` HTML to the release | A frozen spec for a released version |
| **Netlify / Vercel** | Point at the output directory as the publish directory | Preview URLs and custom domains without Pages |

Single-file mode (`--single-file`) is the one to reach for whenever a directory of files is
awkward — release assets, email, ticket attachments.

### Publishing into an existing site

Everything above hosts the report as a site of its own. The other route is to generate a text
format straight into a site you already run, and let its generator lay the pages out. Which route
you are on decides which options you need:

| Route | Format | What you configure |
|---|---|---|
| The report **is** the site, or sits beside one | `html` | `site:` — the one link back out of an otherwise self-contained tree, and the site's own stylesheets, scripts and light/dark button |
| The report is **content for** your site | `markdown` or `asciidoc` | `frontMatter:` — what the generator needs to place and title each page |

For the second route, point the output at your content directory and declare the front matter your
generator reads:

```xml
<configuration>
  <format>markdown</format>
  <outputDirectory>${project.basedir}/../site/content/spec</outputDirectory>
  <configFile>${project.basedir}/tabletest-reporter.yaml</configFile>
</configuration>
```

```yaml
# Hugo
frontMatter:
  title: $title
  weight: $position
  generated: $timestamp

# Docusaurus
frontMatter:
  title: $title
  sidebar_position: $position

# Antora — a custom attribute reaches the UI model only under the page- prefix
frontMatter:
  page-title: $title
  page-weight: $position
```

`$position` is what carries the reading order declared in `features:` across the boundary. Without it a generator sorts your pages alphabetically, and loses your curation.

**Do not use `site:` on this route.** Your generator already draws the navigation. A second trail
beside its own would disagree about where the page sits, and the site decides that, not the
report. For the same reason neither text format carries breadcrumbs or a footer of its own; see
[Choosing a Format](#choosing-a-format).

---

## For Plugin Developers

**CLI Usage:**

Use the CLI on its own where you are building tooling of your own:

```bash
java -jar tabletest-reporter-cli.jar \
  -f markdown \
  -i target/junit-jupiter \
  -o target/generated-docs/tabletest \
  --index-depth 2 \  # levels in index (1, 2, ..., or 'infinite')
  --generated-at 2026-07-20T14:32:09Z \  # pin the report's timestamp (default: the clock)
  --config tabletest-reporter.yaml \  # spec metadata + publish selection (default: ./tabletest-reporter.yaml)
  --site-stylesheet ../site/site.css \  # the hosting site's look; repeat for several
  --site-script ../site/site.js \  # the hosting site's scripts; repeat for several
  --site-header site/header.html \  # HTML to insert at the start of the body
  --no-theme-toggle  # leave out the light/dark button (--theme-toggle keeps it)
```

**Building from Source:**

```bash
# Build core, CLI, and Maven plugin
mvn clean install

# Build Gradle plugin (separate subproject)
cd tabletest-reporter-gradle-plugin
gradle publishToMavenLocal
```

**Setting Up Git Hooks:**

The project includes git hooks for commit message validation and other checks that are handy when working with code agents. After cloning, enable them:

```bash
git config core.hooksPath git-hooks
```

This configures git to use the versioned hooks in the `git-hooks/` directory instead of `.git/hooks/`.

