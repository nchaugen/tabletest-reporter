/*
 * Copyright 2025-present Nils Christian Haugen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.tabletest.reporter;

import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;
import org.snakeyaml.engine.v2.common.ScalarStyle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the report-read fixtures of tabletest-spec against the reader (SPEC chapter 5). A fixture
 * states the files of a run and the suite and table pages that a reader finds in them, or the
 * error that the reader gives. The test writes the files as YAML, reads the folder, and compares
 * the pages of the pages manifest.
 */
class ReportReadFixturesTest {

    /** The status words of the pages manifest, by the words of the spec. */
    private static final Map<String, String> SPEC_STATUS =
            Map.of("pass", "passed", "fail", "failed", "known-issue", "known-issue", "skip", "skipped", "none", "none");

    @TempDir
    Path runs;

    private final AtomicInteger runCount = new AtomicInteger();

    @TestFactory
    Stream<DynamicContainer> reportReadFixtures() {
        return SpecFixtures.filesOf("report-read").stream().map(this::container);
    }

    private DynamicContainer container(Path file) {
        return DynamicContainer.dynamicContainer(
                file.getFileName().toString(),
                SpecFixtures.casesIn(file).stream().map(this::test));
    }

    @SuppressWarnings("unchecked")
    private DynamicTest test(Map<String, Object> fixture) {
        Map<String, Object> expect = (Map<String, Object>) fixture.get("expect");
        return DynamicTest.dynamicTest((String) fixture.get("name"), () -> {
            Path run = writeRun((List<Map<String, Object>>) fixture.get("input"));
            if (expect.containsKey("error")) {
                assertThat(expect.get("error")).isEqualTo("unsupported-version");
                assertThatThrownBy(() -> ReportTree.process(run)).isInstanceOf(UnsupportedFormatVersionException.class);
            } else {
                List<Page> expected = ((List<Map<String, Object>>) expect.get("pages"))
                        .stream().map(Page::of).toList();
                assertThat(withTheTitlesStated(pagesOf(ReportTree.process(run)), expected))
                        .describedAs("rule %s", fixture.get("rule"))
                        .containsExactlyInAnyOrderElementsOf(expected);
            }
        });
    }

    /** The suite and table pages of a report. A reader can make more pages, such as a folder page. */
    private static List<Page> pagesOf(ReportNode root) {
        if (root == null) {
            return List.of();
        }
        return PagesManifest.ofPages(
                        root, BuiltInFormat.MARKDOWN, PageLayout.of(root, BuiltInFormat.MARKDOWN, PagePer.TABLE))
                .pages()
                .stream()
                .filter(page -> !"folder".equals(page.get("kind")))
                .map(page -> new Page(
                        (String) page.get("kind"),
                        (String) page.get("id"),
                        (String) page.get("title"),
                        SPEC_STATUS.get((String) page.get("status")),
                        (String) page.get("variant")))
                .toList();
    }

    /**
     * A fixture states a title of null where the document has none: the title is then the
     * choice of the reader, so the comparison leaves it out.
     */
    private static List<Page> withTheTitlesStated(List<Page> pages, List<Page> expected) {
        Set<String> untitled = expected.stream()
                .filter(page -> page.title() == null)
                .map(Page::key)
                .collect(Collectors.toSet());
        return pages.stream()
                .map(page -> untitled.contains(page.key()) ? page.withoutTitle() : page)
                .toList();
    }

    private Path writeRun(List<Map<String, Object>> files) {
        Path run = runs.resolve("run-" + runCount.incrementAndGet());
        files.forEach(file -> write(run.resolve((String) file.get("path")), documentOf(file)));
        return createdFolder(run);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> documentOf(Map<String, Object> file) {
        return Stream.of("suite", "table", "document")
                .map(file::get)
                .filter(Objects::nonNull)
                .map(document -> (Map<String, Object>) document)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The file " + file.get("path") + " has no document"));
    }

    private static void write(Path file, Map<String, Object> document) {
        Dump yaml = new Dump(DumpSettings.builder()
                .setDefaultScalarStyle(ScalarStyle.DOUBLE_QUOTED)
                .build());
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, yaml.dumpToString(withCellValues(document)), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot write the fixture file " + file, error);
        }
    }

    private static Path createdFolder(Path run) {
        try {
            return Files.createDirectories(run);
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot create the folder " + run, error);
        }
    }

    /** The document with each cell value as the value that the YAML holds, not as a value tree. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> withCellValues(Map<String, Object> document) {
        Map<String, Object> written = new LinkedHashMap<>(document);
        if (document.get("headers") instanceof List<?> headers) {
            written.put("headers", cellsOf((List<Map<String, Object>>) headers));
        }
        if (document.get("rows") instanceof List<?> rows) {
            written.put(
                    "rows",
                    ((List<List<Map<String, Object>>>) rows)
                            .stream().map(ReportReadFixturesTest::cellsOf).toList());
        }
        return written;
    }

    private static List<Map<String, Object>> cellsOf(List<Map<String, Object>> cells) {
        return cells.stream()
                .map(cell -> {
                    Map<String, Object> written = new LinkedHashMap<>(cell);
                    written.put("value", valueOf(cell.get("value")));
                    return written;
                })
                .toList();
    }

    /** The value of a value tree: a string, null, a list, a set or a map. */
    @SuppressWarnings("unchecked")
    private static Object valueOf(Object tree) {
        if (!(tree instanceof Map<?, ?> tagged)) {
            return tree;
        }
        if (tagged.get("list") instanceof List<?> elements) {
            List<Object> list = new ArrayList<>();
            elements.forEach(element -> list.add(valueOf(element)));
            return list;
        }
        if (tagged.get("set") instanceof List<?> elements) {
            Set<Object> set = new LinkedHashSet<>();
            elements.forEach(element -> set.add(valueOf(element)));
            return set;
        }
        Map<Object, Object> map = new LinkedHashMap<>();
        ((List<List<Object>>) tagged.get("map")).forEach(pair -> map.put(pair.get(0), valueOf(pair.get(1))));
        return map;
    }

    private record Page(String kind, String id, String title, String status, String variant) {

        static Page of(Map<String, Object> page) {
            return new Page(
                    (String) page.get("kind"),
                    (String) page.get("id"),
                    (String) page.get("title"),
                    (String) page.get("status"),
                    (String) page.get("variant"));
        }

        String key() {
            return kind + " " + id;
        }

        Page withoutTitle() {
            return new Page(kind, id, null, status, variant);
        }
    }
}
