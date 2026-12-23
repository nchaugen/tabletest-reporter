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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a page of the report is and where it sits, in the terms a hosting site uses to name it: its
 * kind, its ID, its path, and the variant that tells apart the pages of one test.
 *
 * <p>The ID comes from the test, so it stays the same when a title or a display name changes. A
 * table's ID is the test it comes from, {@code <className>#<methodName>}; a suite's ID is its test
 * class; a folder's ID is its package, or for a Swift export its module and folders, with dots
 * between the parts, so it stays the same when the report starts at another package. The path is the page's own path without its extension, empty
 * for the root page, and the same in every format.
 *
 * @param kind {@code table}, {@code suite} or {@code folder}, or {@code changes} for the page that
 *     compares two runs
 * @param id the page's ID, or null for a table whose input names no method and for the page of
 *     changes
 * @param path the page's own path without its extension
 * @param variant what tells apart the pages of one test, or null
 */
record PageIdentity(String kind, String id, String path, String variant) {

    /** The identity of the given page of a report. */
    static PageIdentity of(ReportNode node) {
        String path = node.pagePath();
        return switch (node) {
            case TableNode table -> new PageIdentity("table", table.testId(), path, table.variant());
            case IndexNode index -> {
                String className = classNameOf(index);
                yield className != null
                        ? new PageIdentity("suite", className, path, null)
                        : new PageIdentity(
                                "folder", index.qualifiedName() != null ? index.qualifiedName() : path, path, null);
            }
        };
    }

    /** The template context entry: the four values, a missing one as null. */
    Map<String, Object> toMap() {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("kind", kind);
        context.put("id", id);
        context.put("path", path);
        context.put("variant", variant);
        return context;
    }

    private static String classNameOf(IndexNode index) {
        return index.resource() != null && index.resource().get("className") instanceof String className
                ? className
                : null;
    }
}
