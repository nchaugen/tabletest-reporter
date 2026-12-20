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

import java.nio.file.Path;
import java.util.Map;

/**
 * Knows the version of the report format that this reporter reads. The format is the one that
 * tabletest-spec defines for the files of a run. A document with no version has version 1.
 */
final class ReportFormat {

    static final int VERSION = 1;

    private ReportFormat() {}

    /**
     * @throws UnsupportedFormatVersionException when the document states another version
     */
    static Map<String, Object> requireSupported(Path file, Map<String, Object> document) {
        Object formatVersion = document.get("formatVersion");
        if (formatVersion != null && !Integer.valueOf(VERSION).equals(formatVersion)) {
            throw new UnsupportedFormatVersionException(file, formatVersion);
        }
        return document;
    }
}
