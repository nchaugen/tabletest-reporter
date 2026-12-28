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

import java.util.Set;
import java.util.stream.Stream;

/**
 * Knows the numbered names that are left for a part of the report whose own name is in use.
 */
final class FreeNames {

    private FreeNames() {}

    /** The name with a number after it, for each number that gives a name that is not taken. */
    static Stream<String> of(String name, Set<String> taken) {
        return Stream.iterate(1, n -> n + 1).map(n -> name + "-" + n).filter(candidate -> !taken.contains(candidate));
    }
}
