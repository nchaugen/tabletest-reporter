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
package org.tabletest.reporter.pebble;

import io.pebbletemplates.pebble.extension.Filter;
import io.pebbletemplates.pebble.template.EvaluationContext;
import io.pebbletemplates.pebble.template.PebbleTemplate;
import org.tabletest.reporter.cell.AsciiDocLiteralBlock;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Writes an AsciiDoc cell that holds blocks of text as literal blocks — see
 * {@link AsciiDocLiteralBlock} — and gives null for any other cell, which the template then renders
 * as it renders every value.
 */
public class FilterLiteralBlock implements Filter {

    public static final String NAME = "literalBlock";
    private static final String ROLES = "roles";

    @Override
    public Object apply(
            Object input, Map<String, Object> args, PebbleTemplate self, EvaluationContext context, int lineNumber) {
        return AsciiDocLiteralBlock.of(input, rolesOf(args.get(ROLES))).orElse(null);
    }

    private static List<String> rolesOf(Object roles) {
        if (!(roles instanceof Collection<?> collection)) {
            return List.of();
        }
        return collection.stream().map(String::valueOf).toList();
    }

    @Override
    public List<String> getArgumentNames() {
        return List.of(ROLES);
    }
}
