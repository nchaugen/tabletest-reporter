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

import io.pebbletemplates.pebble.extension.AbstractExtension;
import io.pebbletemplates.pebble.extension.Filter;
import io.pebbletemplates.pebble.template.EvaluationContext;
import io.pebbletemplates.pebble.template.PebbleTemplate;

import java.util.List;
import java.util.Map;

/**
 * Gives a template the row results that a page lists: {@code rowResults | listedResults} has one
 * entry for a table whose scenarios were all skipped for one reason.
 */
final class ListedResultsExtension extends AbstractExtension {

    private static final String FILTER_NAME = "listedResults";

    @Override
    public Map<String, Filter> getFilters() {
        return Map.of(FILTER_NAME, new ListedResultsFilter());
    }

    private static final class ListedResultsFilter implements Filter {

        @Override
        public Object apply(
                Object rowResults,
                Map<String, Object> args,
                PebbleTemplate self,
                EvaluationContext context,
                int lineNumber) {
            return rowResults instanceof List<?> results ? RowResults.listed(results) : List.of();
        }

        @Override
        public List<String> getArgumentNames() {
            return List.of();
        }
    }
}
