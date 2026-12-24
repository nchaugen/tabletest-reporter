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

import java.util.Map;

/** What a report in a built-in format writes one page for, as the {@code pagePer} key of the sidecar file says. */
public enum PagePer {
    /** A page for each table, and an index page for each class. */
    TABLE,
    /** A page for each test class, with the tables of the class on it. */
    CLASS;

    private static final String KEY = "pagePer";

    /** The setting in the sidecar content, or {@link #TABLE} where it has none. */
    static PagePer parse(Map<String, Object> yaml) {
        Object value = yaml == null ? null : yaml.get(KEY);
        return switch (value == null ? "table" : value.toString()) {
            case "table" -> TABLE;
            case "class" -> CLASS;
            default ->
                throw new IllegalArgumentException(
                        "Invalid " + KEY + ": '" + value + "'. Expected 'table' or 'class'.");
        };
    }
}
