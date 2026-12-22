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
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Knows the status of a row result of a table document: passed, failed, known issue or skipped.
 * A result with no {@code status} key, or with a status this reporter does not know, has the status that
 * its {@code passed} key says.
 */
final class RowResults {

    static final String PASSED = "passed";
    static final String FAILED = "failed";
    static final String KNOWN_ISSUE = "known-issue";
    static final String SKIPPED = "skipped";

    private static final Set<String> STATUSES = Set.of(PASSED, FAILED, KNOWN_ISSUE, SKIPPED);

    private RowResults() {}

    static String statusOf(Object result) {
        if (!(result instanceof Map<?, ?> fields)) {
            return FAILED;
        }
        if (fields.get("status") instanceof String status && STATUSES.contains(status)) {
            return status;
        }
        return Boolean.TRUE.equals(fields.get("passed")) ? PASSED : FAILED;
    }

    /**
     * @return the table with the status stated on each of its row results, so that a template
     * reads {@code result.status} for a document of any writer
     */
    static Map<String, Object> withStatuses(Map<String, Object> document) {
        if (!(document.get("rowResults") instanceof List<?> results)) {
            return document;
        }
        Map<String, Object> stated = new LinkedHashMap<>(document);
        stated.put("rowResults", results.stream().map(RowResults::withStatus).toList());
        return stated;
    }

    private static Object withStatus(Object result) {
        if (!(result instanceof Map<?, ?> fields)) {
            return result;
        }
        Map<Object, Object> stated = new LinkedHashMap<>(fields);
        stated.put("status", statusOf(result));
        return stated;
    }
}
