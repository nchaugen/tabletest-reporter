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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

final class SourceLoader {

    private static final ContextLoader CONTEXT_LOADER = new ContextLoader();

    private SourceLoader() {}

    static List<Source> loadSources(Path dir, List<Path> files) {
        return files.stream()
                .map(file -> new Source(file, readDocument(dir.resolve(file)), lastModified(dir.resolve(file))))
                .toList();
    }

    private static Instant lastModified(Path resource) {
        try {
            return Files.getLastModifiedTime(resource).toInstant();
        } catch (IOException e) {
            return Instant.EPOCH;
        }
    }

    private static Map<String, Object> readDocument(Path resource) {
        return ReportFormat.requireSupported(resource, readYaml(resource));
    }

    private static Map<String, Object> readYaml(Path resource) {
        try {
            Map<String, Object> yaml = CONTEXT_LOADER.fromYaml(resource);
            return yaml != null ? yaml : Map.of();
        } catch (Exception e) {
            throw new RuntimeException("Failed to read file " + resource, e);
        }
    }
}
