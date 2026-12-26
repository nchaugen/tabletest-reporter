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
package org.tabletest.reporter.junit;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;

import java.util.Optional;

/**
 * Reads the data row that TableTest states for a test case, from {@code tabletest-junit} 1.4.0. The
 * namespace, the key and the {@code Integer} are the contract of its user guide, under <em>Row of a
 * Test Case for Other Extensions</em>. They are plain names, because a test class of Quarkus has its
 * own copy of each TableTest class: see {@link NamedAnnotation}.
 */
final class StatedRow {

    private static final Namespace NAMESPACE = Namespace.create("org.tabletest");
    private static final String ROW_KEY = "row:";

    private StatedRow() {}

    /**
     * @param methodContext    the context of the test method. JUnit closes the store of a test case
     *                         before it reports the result of the case
     * @param invocationNumber the number that JUnit gives the test case, from 1
     * @return the position of the data row of the test case, from 1, or empty where TableTest states
     * none: an older version, a case of another source, or a table below another source
     */
    static Optional<Integer> of(ExtensionContext methodContext, int invocationNumber) {
        return Optional.ofNullable(methodContext.getStore(NAMESPACE).get(ROW_KEY + invocationNumber, Integer.class));
    }
}
