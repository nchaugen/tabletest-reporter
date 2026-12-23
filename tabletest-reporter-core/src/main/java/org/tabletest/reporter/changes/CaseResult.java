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
package org.tabletest.reporter.changes;

import java.util.Map;

/**
 * What one recorded test case ended with.
 */
sealed interface CaseResult {

    record Passed() implements CaseResult {}

    /** A failure or a known issue whose assertion states the two values that it compared. */
    record ComparedValues(String expected, String actual, String message) implements CaseResult {}

    /** A failure or a known issue with a message only. */
    record FailedWithMessage(String message) implements CaseResult {}

    /** The case did not run to its end, so it says nothing about the code. */
    record DidNotRun() implements CaseResult {}

    /** Reads a row result of a table document. */
    static CaseResult parse(Map<?, ?> rowResult) {
        if (Boolean.TRUE.equals(rowResult.get("passed"))) {
            return new Passed();
        }
        if ("skipped".equals(rowResult.get("status"))) {
            return new DidNotRun();
        }
        String message = textOf(rowResult.get("errorMessage"));
        return rowResult.containsKey("expected") && rowResult.containsKey("actual")
                ? new ComparedValues(textOf(rowResult.get("expected")), textOf(rowResult.get("actual")), message)
                : new FailedWithMessage(message);
    }

    private static String textOf(Object value) {
        return value == null ? null : value.toString();
    }
}
