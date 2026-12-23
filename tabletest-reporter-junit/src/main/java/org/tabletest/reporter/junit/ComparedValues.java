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

import org.opentest4j.AssertionFailedError;
import org.opentest4j.ValueWrapper;

import java.util.Optional;

/**
 * The two values that a failed assertion compared, as the text that the assertion library gives
 * for them. A value that is null is null, not text.
 */
public record ComparedValues(String expected, String actual) {

    /**
     * @return the values, or nothing when the failure does not state both of them
     */
    static Optional<ComparedValues> of(Throwable failure) {
        return failure instanceof AssertionFailedError failed && failed.isExpectedDefined() && failed.isActualDefined()
                ? Optional.of(new ComparedValues(textOf(failed.getExpected()), textOf(failed.getActual())))
                : Optional.empty();
    }

    /** Only null has no type: a value that cannot be serialised has a type and a text, and no value. */
    private static String textOf(ValueWrapper value) {
        return value.getType() == null ? null : value.getStringRepresentation();
    }
}
