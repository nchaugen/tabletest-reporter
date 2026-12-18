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
import org.commonmark.node.Code;
import org.commonmark.node.Document;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.ListBlock;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.SourceSpan;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Understands the Markdown subset a description may use: paragraphs, lists, code spans, emphasis,
 * links to a web or relative address, and fenced code blocks. Every other construct is read as
 * the plain text it was typed as, so a format renders the subset and nothing else.
 */
public final class DescriptionMarkdown {

    private static final Parser PARSER = Parser.builder()
            .enabledBlockTypes(Set.of(ListBlock.class, FencedCodeBlock.class))
            .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES)
            .build();

    private static final Pattern URL_SCHEME = Pattern.compile("^([A-Za-z][A-Za-z0-9+.-]*):");
    private static final Set<String> WEB_SCHEMES = Set.of("http", "https");

    private DescriptionMarkdown() {}

    /** The description as a Markdown document that holds the subset alone. */
    public static Document parse(String description) {
        Document document = (Document) PARSER.parse(description);
        document.accept(new OutsideTheSubsetAsText(description));
        return document;
    }

    /**
     * The words of the description without its Markdown: the text, the code, and a space where a
     * line or a block ends.
     */
    public static String plainText(String description) {
        StringBuilder words = new StringBuilder();
        parse(description).accept(new AbstractVisitor() {
            @Override
            public void visit(Text text) {
                words.append(text.getLiteral());
            }

            @Override
            public void visit(Code code) {
                words.append(code.getLiteral());
            }

            @Override
            public void visit(FencedCodeBlock code) {
                words.append(' ').append(code.getLiteral()).append(' ');
            }

            @Override
            public void visit(SoftLineBreak lineBreak) {
                words.append(' ');
            }

            @Override
            public void visit(Paragraph paragraph) {
                visitChildren(paragraph);
                words.append(' ');
            }
        });
        return words.toString().strip().replaceAll("\\s+", " ");
    }

    /** Whether a link to the given address stays a link: a web address, or one with no scheme. */
    static boolean isLinkable(String destination) {
        Matcher scheme = URL_SCHEME.matcher(destination);
        return !scheme.find() || WEB_SCHEMES.contains(scheme.group(1).toLowerCase(Locale.ROOT));
    }

    /**
     * Replaces each inline construct outside the subset by the text it was typed as. The block
     * constructs outside it never form, because the parser has them turned off.
     */
    private static final class OutsideTheSubsetAsText extends AbstractVisitor {

        private final String description;

        OutsideTheSubsetAsText(String description) {
            this.description = description;
        }

        @Override
        public void visit(Image image) {
            replace(image, new Text(typedText(image)));
        }

        @Override
        public void visit(Link link) {
            if (isLinkable(link.getDestination())) {
                visitChildren(link);
            } else {
                replace(link, new Text(typedText(link)));
            }
        }

        @Override
        public void visit(HtmlInline html) {
            replace(html, new Text(html.getLiteral()));
        }

        @Override
        public void visit(HardLineBreak lineBreak) {
            replace(lineBreak, new SoftLineBreak());
        }

        private String typedText(Node node) {
            List<SourceSpan> spans = node.getSourceSpans();
            SourceSpan last = spans.get(spans.size() - 1);
            return description.substring(spans.get(0).getInputIndex(), last.getInputIndex() + last.getLength());
        }

        private static void replace(Node node, Node replacement) {
            node.insertBefore(replacement);
            node.unlink();
        }
    }
}
