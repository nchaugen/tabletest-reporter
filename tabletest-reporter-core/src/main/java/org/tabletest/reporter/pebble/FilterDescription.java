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
import org.commonmark.node.Document;
import org.commonmark.node.Node;
import org.commonmark.renderer.html.HtmlRenderer;
import org.tabletest.reporter.DescriptionMarkdown;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
    private static final Set<String> BLOCK_TAGS = Set.of("p", "ul", "ol", "pre");

    @Override
    public Object apply(
            Object input, Map<String, Object> args, PebbleTemplate self, EvaluationContext context, int lineNumber) {
        PebbleExtension.requireNotNull(args, FORMAT, lineNumber, self);
        if (input == null) {
            return "";
        }
        return "html".equals(args.get(FORMAT)) ? html(input.toString(), cssClassOf(args)) : input.toString();
    }

    private static String html(String description, String cssClass) {
        HtmlRenderer renderer = HtmlRenderer.builder()
                .escapeHtml(true)
                .softbreak(" ")
                .attributeProviderFactory(context -> (node, tagName, attributes) -> {
                    if (node.getParent() instanceof Document && BLOCK_TAGS.contains(tagName)) {
                        attributes.put("class", cssClass);
                    }
                })
                .build();
        return blocksOf(DescriptionMarkdown.parse(description))
                .map(block -> renderer.render(block).stripTrailing())
                .collect(Collectors.joining());
    }

    private static Stream<Node> blocksOf(Document document) {
        return Stream.iterate(document.getFirstChild(), block -> block != null, Node::getNext);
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
