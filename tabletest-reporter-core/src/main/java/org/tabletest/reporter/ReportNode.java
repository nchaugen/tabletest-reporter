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

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Represents a node in the report structure tree.
 * Nodes can be either index pages (with children) or table leaf pages.
 */
public sealed interface ReportNode permits IndexNode, TableNode {
    String name();

    String outPath();

    Map<String, Object> resource();

    String type();

    /** The page's own path inside the report, without its extension: empty for the root page. */
    default String pagePath() {
        return Path.of("./" + outPath()).normalize().toString().replace('\\', '/');
    }

    /**
     * The page's file, relative to the report root: {@code index<ext>} in its own folder for an
     * index page, {@code <path><ext>} for a table page. Writing the page and listing it in the
     * manifest both use this one rule.
     */
    default String file(String extension) {
        String path = pagePath();
        return switch (this) {
            case IndexNode index -> (path.isEmpty() ? "index" : path + "/index") + extension;
            case TableNode table -> path + extension;
        };
    }

    /** The title a reader sees for the page: its own title, else its name, else "Home" for the root. */
    default String displayTitle() {
        Object title = resource() != null ? resource().get("title") : null;
        if (title != null) {
            return title.toString();
        }
        return name() != null ? name() : "Home";
    }
}

/**
 * An index node representing a package or test class directory.
 * Contains links to child nodes (other indexes or tables).
 */
/**
 * An index page.
 *
 * @param qualifiedName the package, class or folder the page stands for, with dots between its
 *     parts, such as {@code com.example.orders}: the same however deep the report starts, or null
 *     for a root that stands for nothing
 */
record IndexNode(
        String name, String outPath, Map<String, Object> resource, List<ReportNode> contents, String qualifiedName)
        implements ReportNode {

    public IndexNode {
        contents = List.copyOf(contents);
    }

    IndexNode(String name, String outPath, Map<String, Object> resource, List<ReportNode> contents) {
        this(name, outPath, resource, contents, null);
    }

    /** The same index page with other contents, as a tree transform that drops pages needs. */
    IndexNode withContents(List<ReportNode> contents) {
        return new IndexNode(name, outPath, resource, contents, qualifiedName);
    }

    /** The same index page with another resource and other contents, as a curating transform needs. */
    IndexNode with(Map<String, Object> resource, List<ReportNode> contents) {
        return new IndexNode(name, outPath, resource, contents, qualifiedName);
    }

    /**
     * Template compatibility: Pebble templates check node type.
     */
    public String type() {
        return "index";
    }
}

/**
 * A table leaf node representing a single TableTest method's report.
 * Always has an associated YAML resource map.
 */
/**
 * A table page.
 *
 * @param testId the test the table comes from, as {@code <className>#<methodName>}, or null when
 *     the input names no method
 * @param variant what tells apart the pages of one test, such as the device a run used, or null
 */
record TableNode(String name, String outPath, Map<String, Object> resource, String testId, String variant)
        implements ReportNode {

    public TableNode {
        if (resource == null) {
            throw new IllegalArgumentException("TableNode must have a resource");
        }
    }

    TableNode(String name, String outPath, Map<String, Object> resource) {
        this(name, outPath, resource, null, null);
    }

    /** The same table page with another resource, as a tree transform that curates a page needs. */
    TableNode withResource(Map<String, Object> resource) {
        return new TableNode(name, outPath, resource, testId, variant);
    }

    /**
     * Template compatibility: Pebble templates check node type.
     */
    public String type() {
        return "table";
    }
}
