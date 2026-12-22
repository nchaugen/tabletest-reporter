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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregate status of a report subtree, counted in scenarios (executed table rows). A subtree
 * with no executed scenarios is neutral. Otherwise its state is the worst that one of its
 * scenarios has: broken, a known issue, skipped, or passed when all passed. Instances are
 * combined with {@link #plus} to roll status up from tables to the indexes that contain them.
 */
record ReportStatus(int totalScenarios, int passedScenarios, int knownIssueScenarios, int skippedScenarios) {

    static ReportStatus none() {
        return new ReportStatus(0, 0, 0, 0);
    }

    /**
     * The status of a table, from the {@code rowResults} of its document. A table with no list of
     * results has no executed scenario.
     */
    static ReportStatus ofRowResults(Object rowResults) {
        if (!(rowResults instanceof List<?> results)) {
            return none();
        }
        return results.stream()
                .map(RowResults::statusOf)
                .map(ReportStatus::ofScenario)
                .reduce(none(), ReportStatus::plus);
    }

    /** The status of one scenario, by the word that {@link RowResults} gives for it. */
    private static ReportStatus ofScenario(String status) {
        return new ReportStatus(
                1,
                RowResults.PASSED.equals(status) ? 1 : 0,
                RowResults.KNOWN_ISSUE.equals(status) ? 1 : 0,
                RowResults.SKIPPED.equals(status) ? 1 : 0);
    }

    ReportStatus plus(ReportStatus other) {
        return new ReportStatus(
                totalScenarios + other.totalScenarios,
                passedScenarios + other.passedScenarios,
                knownIssueScenarios + other.knownIssueScenarios,
                skippedScenarios + other.skippedScenarios);
    }

    boolean hasResults() {
        return totalScenarios > 0;
    }

    int brokenScenarios() {
        return totalScenarios - passedScenarios - knownIssueScenarios - skippedScenarios;
    }

    boolean failed() {
        return brokenScenarios() > 0;
    }

    /**
     * Template vocabulary for a status dot: {@code passed}, {@code failed}, {@code known-issue},
     * {@code skipped}, or {@code neutral} when the subtree carries no executed scenarios.
     */
    String state() {
        if (!hasResults()) {
            return "neutral";
        }
        if (failed()) {
            return RowResults.FAILED;
        }
        if (knownIssueScenarios > 0) {
            return RowResults.KNOWN_ISSUE;
        }
        return skippedScenarios > 0 ? RowResults.SKIPPED : RowResults.PASSED;
    }

    Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("state", state());
        map.put("total", totalScenarios);
        map.put("passed", passedScenarios);
        map.put("broken", brokenScenarios());
        map.put("knownIssues", knownIssueScenarios);
        map.put("skipped", skippedScenarios);
        return map;
    }
}
