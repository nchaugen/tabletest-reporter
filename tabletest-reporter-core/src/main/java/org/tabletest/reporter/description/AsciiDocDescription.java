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

import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListBlock;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Writes a description as AsciiDoc for an AsciiDoc page: the subset of {@link DescriptionMarkdown}
 * in AsciiDoc syntax, and every word that Asciidoctor would read as markup inside a passthrough,
 * so that it shows as typed. Asciidoctor's typographic replacements, such as a curved apostrophe,
 * still apply.
 */
public final class AsciiDocDescription {

    private static final Pattern WORD_OR_SPACE = Pattern.compile("\\S+|\\s+");
    private static final Pattern MARKUP_ANYWHERE =
            Pattern.compile("[*_`#^~+{}\\[\\]\\\\]|<<|>>|::|;;|\\(\\(|://|\\S@\\S+\\.\\S");
    private static final Pattern MARKUP_AT_LINE_START = Pattern.compile(
            "[=.\\-*>/|<:+\\['].*|\\d+[.)]|[a-zA-Z][.)]|[ivxIVX]+[.)]|(NOTE|TIP|IMPORTANT|WARNING|CAUTION):");
    private static final Pattern DASH_LINE = Pattern.compile("(?m)^-{4,}$");

    private AsciiDocDescription() {}

    /** The description as AsciiDoc. */
    public static String of(String description) {
        return blocks(DescriptionMarkdown.parse(description));
    }

    private static String blocks(Node parent) {
        StringBuilder out = new StringBuilder();
        Node previous = null;
        for (Node block : children(parent)) {
            if (previous != null) {
                out.append(previous instanceof ListBlock && block instanceof ListBlock ? "\n\n//-\n\n" : "\n\n");
            }
            out.append(block(block));
            previous = block;
        }
        return out.toString();
    }

    private static String block(Node block) {
        return switch (block) {
            case Paragraph paragraph ->
                inline(paragraph, new StringBuilder(), null).toString();
            case ListBlock list -> list(list);
            case FencedCodeBlock code -> codeBlock(code);
            default -> "";
        };
    }

    private static String list(ListBlock list) {
        List<String> items = new ArrayList<>();
        if (list instanceof OrderedList ordered
                && ordered.getMarkerStartNumber() != null
                && ordered.getMarkerStartNumber() != 1) {
            items.add("[start=" + ordered.getMarkerStartNumber() + "]");
        }
        String marker = (list instanceof BulletList ? "*" : ".").repeat(depthOf(list));
        for (Node item : children(list)) {
            items.add(listItem((ListItem) item, marker));
        }
        return String.join("\n", items);
    }

    private static int depthOf(ListBlock list) {
        int depth = 0;
        for (Node node = list; node != null; node = node.getParent()) {
            if (node.getClass() == list.getClass()) {
                depth++;
            }
        }
        return depth;
    }

    private static String listItem(ListItem item, String marker) {
        StringBuilder out = new StringBuilder(marker).append(' ');
        List<Node> parts = children(item);
        int rest = 0;
        if (!parts.isEmpty() && parts.get(0) instanceof Paragraph first) {
            inline(first, out, null);
            rest = 1;
        } else {
            out.append("{empty}");
        }
        for (Node part : parts.subList(rest, parts.size())) {
            out.append(part instanceof ListBlock ? "\n" : "\n+\n").append(block(part));
        }
        return out.toString();
    }

    private static String codeBlock(FencedCodeBlock code) {
        String literal = code.getLiteral().endsWith("\n")
                ? code.getLiteral().substring(0, code.getLiteral().length() - 1)
                : code.getLiteral();
        String delimiter = "-".repeat(Math.max(4, longestDashLine(literal) + 1));
        String info = code.getInfo() == null ? "" : code.getInfo().strip();
        String language = info.isEmpty() ? "" : "[source," + info.split("\\s+")[0] + "]\n";
        return language + delimiter + "\n" + literal + "\n" + delimiter;
    }

    private static int longestDashLine(String literal) {
        Matcher dashes = DASH_LINE.matcher(literal);
        int longest = 0;
        while (dashes.find()) {
            longest = Math.max(longest, dashes.group().length());
        }
        return longest;
    }

    /**
     * Writes the inline content of a node to the end of {@code out}, and returns {@code out}.
     * {@code end} is the character written right after the content, or null where none is.
     */
    private static StringBuilder inline(Node parent, StringBuilder out, Character end) {
        List<Node> nodes = children(parent);
        for (int index = 0; index < nodes.size(); index++) {
            Node node = nodes.get(index);
            if (node instanceof Text || node instanceof SoftLineBreak) {
                StringBuilder run = new StringBuilder();
                while (index < nodes.size()
                        && (nodes.get(index) instanceof Text || nodes.get(index) instanceof SoftLineBreak)) {
                    run.append(nodes.get(index) instanceof Text text ? text.getLiteral() : "\n");
                    index++;
                }
                index--;
                text(run.toString(), out, firstCharacterAfter(nodes.get(index), end));
            } else {
                Character after = firstCharacterAfter(node, end);
                switch (node) {
                    case Emphasis emphasis -> marked(out, "_", between('_', emphasis), after);
                    case StrongEmphasis strong -> marked(out, "*", between('*', strong), after);
                    case Code code -> marked(out, "`", passthrough(code.getLiteral(), true, true), after);
                    case Link link ->
                        out.append("link:")
                                .append(address(link.getDestination()))
                                .append('[')
                                .append(between('[', link, ']'))
                                .append(']');
                    default -> {}
                }
            }
        }
        return out;
    }

    /** Writes a run of plain text, with each word that Asciidoctor would read as markup in a passthrough. */
    private static void text(String run, StringBuilder out, Character after) {
        Matcher pieces = WORD_OR_SPACE.matcher(run);
        while (pieces.find()) {
            String piece = pieces.group();
            if (Character.isWhitespace(piece.charAt(0))) {
                out.append(piece);
                continue;
            }
            boolean lineStart = out.isEmpty() || out.charAt(out.length() - 1) == '\n';
            if (MARKUP_ANYWHERE.matcher(piece).find()
                    || (lineStart && MARKUP_AT_LINE_START.matcher(piece).matches())) {
                boolean last = pieces.end() == run.length();
                out.append(passthrough(piece, boundedBefore(out), !last || boundedAfter(after)));
            } else {
                out.append(piece);
            }
        }
    }

    /**
     * Text that Asciidoctor shows as typed, with its HTML characters escaped. The short form
     * {@code +text+} needs a boundary on each side and no plus sign inside; the macro
     * {@code pass:c[text]} works anywhere.
     */
    private static String passthrough(String text, boolean boundedBefore, boolean boundedAfter) {
        boolean shortForm = boundedBefore
                && boundedAfter
                && !text.isEmpty()
                && !text.contains("+")
                && !Character.isWhitespace(text.charAt(0))
                && !Character.isWhitespace(text.charAt(text.length() - 1))
                && !text.endsWith("\\");
        return shortForm ? "+" + text + "+" : "pass:c[" + text.replace("]", "\\]") + "]";
    }

    /** Writes text between two marks, in the constrained form where its boundaries allow it. */
    private static void marked(StringBuilder out, String mark, String content, Character after) {
        boolean constrained = boundedBefore(out)
                && boundedAfter(after)
                && !content.isEmpty()
                && !Character.isWhitespace(content.charAt(0))
                && !Character.isWhitespace(content.charAt(content.length() - 1));
        String marks = constrained ? mark : mark + mark;
        out.append(marks).append(content).append(marks);
    }

    private static boolean boundedBefore(StringBuilder out) {
        if (out.isEmpty()) {
            return true;
        }
        char previous = out.charAt(out.length() - 1);
        return !isWordCharacter(previous) && ";:}\\\"'`".indexOf(previous) < 0;
    }

    private static boolean boundedAfter(Character after) {
        return after == null || (!isWordCharacter(after) && "\"'`".indexOf(after) < 0);
    }

    private static boolean isWordCharacter(char character) {
        return Character.isLetterOrDigit(character) || character == '_';
    }

    /** The inline content of a node written between two marks of the given character. */
    private static String between(char mark, Node node) {
        return between(mark, node, mark);
    }

    private static String between(char opening, Node node, char closing) {
        return inline(node, new StringBuilder().append(opening), closing).substring(1);
    }

    /** The first character written after the node; {@code end} where the node ends its parent. */
    private static Character firstCharacterAfter(Node node, Character end) {
        Node next = node.getNext();
        return switch (next) {
            case null -> end;
            case Text text ->
                text.getLiteral().isEmpty() ? null : text.getLiteral().charAt(0);
            case SoftLineBreak lineBreak -> '\n';
            case Emphasis emphasis -> '_';
            case StrongEmphasis strong -> '*';
            case Code code -> '`';
            default -> 'l';
        };
    }

    private static String address(String destination) {
        return destination.replace(" ", "%20").replace("[", "%5B").replace("]", "%5D");
    }

    private static List<Node> children(Node parent) {
        return Stream.iterate(parent.getFirstChild(), node -> node != null, Node::getNext)
                .toList();
    }
}
