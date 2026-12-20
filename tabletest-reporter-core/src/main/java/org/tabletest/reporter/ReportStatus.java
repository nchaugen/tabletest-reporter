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
import java.util.Map;

/**
 * Aggregate status of a report subtree, counted in scenarios (executed table rows). A subtree
 * with no executed scenarios is neutral. Otherwise it is failed when any of its scenarios is
 * broken, skipped when none is broken and one was skipped, and passed when all passed.
 * Instances are combined with {@link #plus} to roll status up from tables to the indexes that
 * contain them.
 */
record ReportStatus(int totalScenarios, int passedScenarios, int skippedScenarios) {

    static ReportStatus none() {
        return new ReportStatus(0, 0, 0);
    }

    static ReportStatus ofScenarios(int totalScenarios, int passedScenarios) {
        return new ReportStatus(totalScenarios, passedScenarios, 0);
    }

    static ReportStatus ofScenarios(int totalScenarios, int passedScenarios, int skippedScenarios) {
        return new ReportStatus(totalScenarios, passedScenarios, skippedScenarios);
    }

    ReportStatus plus(ReportStatus other) {
        return new ReportStatus(
                totalScenarios + other.totalScenarios,
                passedScenarios + other.passedScenarios,
                skippedScenarios + other.skippedScenarios);
    }

    boolean hasResults() {
        return totalScenarios > 0;
    }

    int brokenScenarios() {
        return totalScenarios - passedScenarios - skippedScenarios;
    }

    boolean failed() {
        return brokenScenarios() > 0;
    }

    /**
     * Template vocabulary for a status dot: {@code passed}, {@code failed}, {@code skipped}, or
     * {@code neutral} when the subtree carries no executed scenarios.
     */
    String state() {
        if (!hasResults()) {
            return "neutral";
        }
        if (failed()) {
            return "failed";
        }
        return skippedScenarios > 0 ? "skipped" : "passed";
    }

    Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("state", state());
        map.put("total", totalScenarios);
        map.put("passed", passedScenarios);
        map.put("broken", brokenScenarios());
        map.put("skipped", skippedScenarios);
        return map;
    }
}
