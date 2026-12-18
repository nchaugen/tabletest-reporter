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

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Node;
import org.commonmark.node.Text;
import org.commonmark.renderer.markdown.MarkdownRenderer;

import java.util.Map;

/**
 * Writes a description as Markdown for a Markdown page: the subset of {@link DescriptionMarkdown}
 * as its own syntax, and every other character escaped so that it shows as typed. A character
 * that some Markdown renderers read as markup and CommonMark does not is written as a character
 * reference, which every renderer shows as the character.
 */
public final class MarkdownDescription {

    private static final MarkdownRenderer RENDERER = MarkdownRenderer.builder().build();

    /** The characters a renderer may read as markup where CommonMark does not, by reference. */
    private static final Map<Character, String> REFERENCES =
            Map.of('<', "&lt;", '>', "&gt;", '|', "&#124;", '~', "&#126;");

    private MarkdownDescription() {}

    /** The description as Markdown. */
    public static String of(String description) {
        Node document = DescriptionMarkdown.parse(description);
        document.accept(new CharacterReferences());
        return RENDERER.render(document).stripTrailing();
    }

    /** Splits each text so that a character of {@link #REFERENCES} becomes its reference. */
    private static final class CharacterReferences extends AbstractVisitor {

        @Override
        public void visit(Text text) {
            String literal = text.getLiteral();
            StringBuilder plain = new StringBuilder();
            for (char character : literal.toCharArray()) {
                String reference = REFERENCES.get(character);
                if (reference == null) {
                    plain.append(character);
                } else {
                    insertTextBefore(text, plain);
                    HtmlInline written = new HtmlInline();
                    written.setLiteral(reference);
                    text.insertBefore(written);
                }
            }
            insertTextBefore(text, plain);
            text.unlink();
        }

        private static void insertTextBefore(Node node, StringBuilder plain) {
            if (!plain.isEmpty()) {
                node.insertBefore(new Text(plain.toString()));
                plain.setLength(0);
            }
        }
    }
}
