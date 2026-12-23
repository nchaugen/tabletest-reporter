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

import java.util.Optional;

/**
 * A row of the run now with the row of the run before that it comes from. One of the two is absent
 * for a new or a removed row. The cells of both are in the order of the columns now.
 */
record RowChange(Optional<RecordedRow> before, Optional<RecordedRow> now) {

    Change change() {
        if (before.isEmpty()) {
            return Change.NEW;
        }
        if (now.isEmpty()) {
            return Change.REMOVED;
        }
        return before.get().cells().equals(now.get().cells()) ? Change.UNCHANGED : Change.CHANGED;
    }
}
