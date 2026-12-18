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
package org.tabletest.reporter.description;

import org.commonmark.node.Document;
import org.commonmark.node.Node;
import org.commonmark.renderer.html.HtmlRenderer;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes a description as HTML: the Markdown subset of {@link DescriptionMarkdown} as elements,
 * with a given class on each top-level block, so a stylesheet can tell a description's blocks from
 * the rest of the page.
 */
public final class HtmlDescription {

    private static final Set<String> BLOCK_TAGS = Set.of("p", "ul", "ol", "pre");

    private HtmlDescription() {}

    /** The description as HTML, each top-level block carrying the given class. */
    public static String of(String description, String cssClass) {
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
}
