package org.tabletest.reporter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a template needs to draw a page of the report as a section of a longer page: its anchor,
 * identity, title, status, heading level and description, and the cells and results of a table.
 */
final class PageSection {

    private PageSection() {}

    static Map<String, Object> of(ReportNode node, String anchor, int headingLevel) {
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("anchor", anchor);
        section.put("page", PageIdentity.of(node).toMap());
        section.put("title", NavModel.label(node));
        section.put("type", node.type());
        section.put("status", StatusRollup.of(node).state());
        section.put("level", headingLevel);
        section.put("description", node.resource() != null ? node.resource().get("description") : null);
        if (node instanceof TableNode table) {
            Map<String, Object> resource = RowResults.withStatuses(table.resource());
            section.put("headers", resource.getOrDefault("headers", List.of()));
            section.put("rows", resource.getOrDefault("rows", List.of()));
            section.put("rowResults", resource.getOrDefault("rowResults", List.of()));
        }
        return section;
    }
}
