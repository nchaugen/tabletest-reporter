package org.tabletest.reporter.support;

import org.jsoup.nodes.Document;
import org.tabletest.reporter.BuiltInFormat;
import org.tabletest.reporter.Format;
import org.tabletest.reporter.TemplateEngine;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The cell a one-column, one-row table publishes for one written cell, in whichever built-in
 * format is asked for, so a rule about cell rendering states all three side by side instead of
 * splitting into one rule per format.
 *
 * <p>Each format is stripped of the chrome that is the same for every cell and carries nothing
 * about the value: markdown's surrounding pipes and padding, AsciiDoc's {@code a|} cell opener,
 * and in HTML the {@code <td>} itself. What is left is what that format made of the value —
 * including HTML's {@code literal} span, whose classes are how HTML says the value needs care.
 *
 * <p>A null cell stands for a blank one. A one-column table cannot hold it, because a row of
 * nothing is no row at all, so a blank cell is published as the first of two cells. A published
 * cell that holds nothing comes back as null, which is what a blank expectation cell reads as.
 */
public final class PublishedCell {

    private static final String ASCIIDOC_CELL = "a|";
    private static final String TABLE_END = "|===";
    private static final String BLANK_BESIDE_A_VALUE = "Value | Beside\n      | x\n";

    private PublishedCell() {}

    /** The published cell, for a value the format renders on one line. */
    public static String of(String formatName, String cell) {
        List<String> lines = linesOf(formatName, cell);
        if (lines.size() != 1) {
            throw new AssertionError("The published cell spans %d lines: %s".formatted(lines.size(), lines));
        }
        return lines.getFirst();
    }

    /** The published cell as its lines, for a value a format spreads over several. */
    public static List<String> linesOf(String formatName, String cell) {
        if (cell == null) {
            return Collections.singletonList(blankCell(formatName));
        }
        List<String> rendered = renderedLines(formatName, "Value\n" + cell + "\n");
        return switch (formatName) {
            case "html" -> List.of(htmlCell(String.join("\n", rendered)));
            case "markdown" -> List.of(betweenPipes(rendered.getLast()));
            case "asciidoc" -> asciiDocCell(rendered);
            default -> throw new IllegalArgumentException("No built-in format named " + formatName);
        };
    }

    /** The first cell of a row whose first cell is blank and whose second is not, or null if it holds nothing. */
    private static String blankCell(String formatName) {
        List<String> rendered = renderedLines(formatName, BLANK_BESIDE_A_VALUE);
        String published = switch (formatName) {
            case "html" -> htmlCell(String.join("\n", rendered));
            case "markdown" -> firstCellBetweenPipes(rendered.getLast());
            case "asciidoc" -> rendered.get(rendered.lastIndexOf(TABLE_END) - 2).substring(ASCIIDOC_CELL.length());
            default -> throw new IllegalArgumentException("No built-in format named " + formatName);
        };
        return published.isEmpty() ? null : published;
    }

    /**
     * The AsciiDoc cell, opener and value, of a one-column table whose column declares the given
     * roles — as a parameter annotation such as {@code @Lines} declares them. Blank lines inside
     * the cell are kept, because a block of text can hold them.
     */
    public static List<String> asciiDocCellWithRoles(String cell, List<String> roles) {
        String rendered = new TemplateEngine()
                .renderTable(BuiltInFormat.ASCIIDOC, RenderBridge.contextFor("Value\n" + cell + "\n", "V", roles));
        List<String> lines = rendered.lines().toList();
        int opener = lastIndexOfCellOpener(lines);
        List<String> cellLines = lines.subList(opener, lines.lastIndexOf(TABLE_END));
        int end = cellLines.size();
        while (end > 0 && cellLines.get(end - 1).isBlank()) {
            end--;
        }
        return List.copyOf(cellLines.subList(0, end)).stream()
                .map(line -> line.startsWith(ASCIIDOC_CELL) ? line.substring(ASCIIDOC_CELL.length()) : line)
                .toList();
    }

    private static List<String> renderedLines(String formatName, String source) {
        String rendered =
                new TemplateEngine().renderTable(formatNamed(formatName), RenderBridge.contextFor(source, "V"));
        return rendered.lines().filter(line -> !line.isBlank()).toList();
    }

    /** The inner markup of the row's only data cell, with the {@code <td>} chrome dropped. */
    private static String htmlCell(String rendered) {
        Document document = HtmlValidator.parse(rendered);
        document.outputSettings().prettyPrint(false);
        return document.select("tbody td").first().html();
    }

    private static String betweenPipes(String row) {
        return row.substring(1, row.length() - 1).trim();
    }

    private static String firstCellBetweenPipes(String row) {
        return row.substring(1, row.indexOf('|', 1)).trim();
    }

    /** The cell opener may carry the value or stand alone above the block that is the value. */
    private static List<String> asciiDocCell(List<String> rendered) {
        int opener = lastIndexOfCellOpener(rendered);
        String openerValue = rendered.get(opener).substring(ASCIIDOC_CELL.length());
        return openerValue.isEmpty()
                ? rendered.subList(opener + 1, rendered.lastIndexOf(TABLE_END))
                : List.of(openerValue);
    }

    private static int lastIndexOfCellOpener(List<String> rendered) {
        for (int line = rendered.size() - 1; line >= 0; line--) {
            if (rendered.get(line).startsWith(ASCIIDOC_CELL)) {
                return line;
            }
        }
        throw new AssertionError("The published AsciiDoc table has no data cell");
    }

    private static Format formatNamed(String formatName) {
        return Arrays.stream(BuiltInFormat.values())
                .filter(format -> format.formatName().equals(formatName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No built-in format named " + formatName));
    }
}
