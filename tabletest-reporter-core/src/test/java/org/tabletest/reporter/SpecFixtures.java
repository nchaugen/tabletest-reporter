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

import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Finds the fixtures of tabletest-spec that this module holds a copy of.
 * {@code scripts/sync-fixtures.sh} makes the copy, and the {@code SPEC_VERSION} file beside it
 * names the spec version of the copy.
 */
final class SpecFixtures {

    private SpecFixtures() {}

    /**
     * The fixture files of one kind in name order, failing when there are none, so that zero
     * cases is never a pass.
     */
    static List<Path> filesOf(String kind) {
        URL folder = SpecFixtures.class.getResource("/spec-fixtures/" + kind);
        if (folder == null) {
            throw new IllegalStateException("No " + kind + " fixtures: run scripts/sync-fixtures.sh");
        }
        try (Stream<Path> files = Files.list(Path.of(folder.toURI()))) {
            List<Path> fixtures = files.filter(
                            file -> file.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList();
            if (fixtures.isEmpty()) {
                throw new IllegalStateException("No fixture files in " + folder);
            }
            return fixtures;
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot list the fixtures in " + folder, error);
        } catch (URISyntaxException error) {
            throw new IllegalStateException("Cannot find the fixtures in " + folder, error);
        }
    }

    /** The cases of one fixture file, each as the map of its fields. */
    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> casesIn(Path file) {
        try {
            Load json = new Load(LoadSettings.builder().build());
            return (List<Map<String, Object>>) json.loadFromString(Files.readString(file));
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot read the fixture file " + file, error);
        }
    }
}
