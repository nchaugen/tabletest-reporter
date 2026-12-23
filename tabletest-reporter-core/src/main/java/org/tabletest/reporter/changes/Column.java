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

import java.util.List;
import java.util.Map;

/**
 * Knows what the cells of one column of a recorded table are: scenario names, inputs or expected values.
 */
record Column(String header, Kind kind) {

    enum Kind {
        SCENARIO,
        INPUT,
        EXPECTATION
    }

    /** Reads a header cell of a table document. */
    static Column parse(Map<?, ?> headerCell) {
        return new Column(String.valueOf(headerCell.get("value")), kindOf(headerCell.get("roles")));
    }

    boolean isScenario() {
        return kind == Kind.SCENARIO;
    }

    boolean isInput() {
        return kind == Kind.INPUT;
    }

    boolean isExpectation() {
        return kind == Kind.EXPECTATION;
    }

    private static Kind kindOf(Object roles) {
        if (roles instanceof List<?> names && names.contains("scenario")) {
            return Kind.SCENARIO;
        }
        return roles instanceof List<?> names && names.contains("expectation") ? Kind.EXPECTATION : Kind.INPUT;
    }
}
