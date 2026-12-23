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
 * What the old code gave for the inputs of a test case, as far as the recorded runs tell.
 */
sealed interface OldResult {

    /** The old code gave the results that the case expects now. */
    record Same() implements OldResult {}

    /** The old code gave another value for these columns, by the position of the column. */
    record Gave(Map<Integer, Object> values) implements OldResult {}

    /** The old code failed, and the failure does not tell for which column. */
    record Failed(String message) implements OldResult {}

    /** No recorded run has a result for the inputs. */
    record NotRecorded() implements OldResult {}
}
