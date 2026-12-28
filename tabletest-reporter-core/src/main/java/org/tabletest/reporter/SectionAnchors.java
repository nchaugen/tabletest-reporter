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

/**
 * Knows the anchor of each section of a single-file report.
 */
final class SectionAnchors {

    private static final String START_OF_THE_PAGE = "top";

    private SectionAnchors() {}

    static SectionAnchors of(ReportNode root) {
        return new SectionAnchors();
    }

    /** The anchor of the section for a node. The root is not a section: it is the page itself. */
    String anchorOf(ReportNode node) {
        String path = node.pagePath();
        return path.isEmpty() ? START_OF_THE_PAGE : path.replace("/", "__");
    }

    String hrefOf(ReportNode node) {
        return "#" + anchorOf(node);
    }
}
