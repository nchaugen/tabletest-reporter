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
import org.tabletest.reporter.description.DescriptionMarkdown;
import org.tabletest.reporter.description.HtmlDescription;

import java.util.List;
import java.util.Map;

/**
 * Renders a description for the format of the page that shows it. HTML gets the Markdown subset
 * of {@link DescriptionMarkdown} as HTML, with the given class on each top-level block; Markdown
 * and AsciiDoc get the text as written, for their own renderer to read. Every page template
 * renders a description through this filter.
 */
public class FilterDescription implements Filter {

    public static final String NAME = "description";
    private static final String FORMAT = "format";
    private static final String CLASS = "class";
    private static final String DEFAULT_CLASS = "description";

    @Override
    public Object apply(
            Object input, Map<String, Object> args, PebbleTemplate self, EvaluationContext context, int lineNumber) {
        PebbleExtension.requireNotNull(args, FORMAT, lineNumber, self);
        if (input == null) {
            return "";
        }
        return "html".equals(args.get(FORMAT))
                ? HtmlDescription.of(input.toString(), cssClassOf(args))
                : input.toString();
    }

    private static String cssClassOf(Map<String, Object> args) {
        Object cssClass = args.get(CLASS);
        return cssClass == null ? DEFAULT_CLASS : cssClass.toString();
    }

    @Override
    public List<String> getArgumentNames() {
        return List.of(FORMAT, CLASS);
    }
}
