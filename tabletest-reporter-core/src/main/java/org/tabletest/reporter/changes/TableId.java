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

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Knows which test a recorded table belongs to, so that two runs can be compared by it.
 *
 * @param testClass the test class
 * @param method the test method
 * @param variant what tells apart the tables of one test, such as the device a run used, or null
 */
public record TableId(String testClass, String method, String variant) {

    /** The place of the table on the page What changed, for a link such as {@code what-changed.html#<address>}. */
    public String address() {
        return Stream.of(testClass, method, variant)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("."))
                .replaceAll("\\s+", "-");
    }

    /** Whether the other table comes from the same test class, run in the same variant. */
    boolean isInTheClassOf(TableId other) {
        return withoutMethod().equals(other.withoutMethod());
    }

    private TableId withoutMethod() {
        return new TableId(testClass, null, variant);
    }
}
