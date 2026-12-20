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

/**
 * Reports a file of a run that has a version of the report format that this reporter does not
 * read. The reporter makes no report from such a run, so that it never shows a wrong report.
 */
public final class UnsupportedFormatVersionException extends RuntimeException {

    public UnsupportedFormatVersionException(Path file, Object formatVersion) {
        super("The file " + file + " has the report format version " + formatVersion
                + ". This reporter reads version " + ReportFormat.VERSION
                + ". Use a later version of TableTest Reporter.");
    }
}
