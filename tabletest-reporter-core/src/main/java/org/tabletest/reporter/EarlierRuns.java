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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Names the folders with the results of earlier test runs that a report compares its own run with.
 *
 * @param before the results from before the work, or null when the report compares nothing
 * @param beforeName what a reader calls the run before the work, such as {@code main at 1a2b3c4}, or null
 * @param failedRuns the results of each failed run of the work, the earliest run first
 */
public record EarlierRuns(Path before, String beforeName, List<Path> failedRuns) {

    /** The absent case: the report compares nothing. */
    public static final EarlierRuns NONE = new EarlierRuns(null, null, List.of());

    /** Earlier runs where the run before the work has no name. */
    public EarlierRuns(Path before, List<Path> failedRuns) {
        this(before, null, failedRuns);
    }

    public EarlierRuns {
        beforeName = beforeName == null || beforeName.isBlank() ? null : beforeName.strip();
        failedRuns = failedRuns == null ? List.of() : List.copyOf(failedRuns);
    }

    boolean isPresent() {
        return before != null;
    }

    /**
     * Checks that a report of this format can show the comparison.
     *
     * @throws IllegalArgumentException where it cannot, or where a folder does not exist
     */
    EarlierRuns validatedFor(Format format, boolean singleFile) {
        if (before == null && beforeName == null && failedRuns.isEmpty()) {
            return this;
        }
        if (before == null && failedRuns.isEmpty()) {
            throw new IllegalArgumentException(
                    "A name for the run before needs its results too, for the report to compare with");
        }
        if (before == null) {
            throw new IllegalArgumentException(
                    "A failed run needs the results from before the work too, to tell which rows are new");
        }
        if (format != BuiltInFormat.HTML || singleFile) {
            throw new IllegalArgumentException("Only the html format can show what changed, and not in a single file");
        }
        Stream.concat(Stream.of(before), failedRuns.stream())
                .filter(directory -> !Files.isDirectory(directory))
                .findFirst()
                .ifPresent(directory -> {
                    throw new IllegalArgumentException(
                            "The directory of an earlier run does not exist: " + directory.toAbsolutePath());
                });
        return this;
    }
}
