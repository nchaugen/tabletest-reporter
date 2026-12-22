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
package org.tabletest.reporter.junit;

/**
 * The result of one test case, as the report format states it.
 */
public enum ResultStatus {
    PASSED(CellRole.PASSED),
    FAILED(CellRole.FAILED),
    KNOWN_ISSUE(CellRole.KNOWN_ISSUE),
    SKIPPED(CellRole.SKIPPED);

    /** Compared by name, because an older {@code tabletest-junit} does not have the class. */
    private static final String KNOWN_ISSUE_EXCEPTION = "org.tabletest.junit.KnownIssueException";

    private final CellRole role;

    ResultStatus(CellRole role) {
        this.role = role;
    }

    /**
     * The status of a test case that JUnit aborted: a known issue when the row of the case is
     * marked as one, and otherwise skipped.
     */
    static ResultStatus ofAborted(Throwable cause) {
        return cause != null && KNOWN_ISSUE_EXCEPTION.equals(cause.getClass().getName()) ? KNOWN_ISSUE : SKIPPED;
    }

    /**
     * @return the role of a row that has this result
     */
    CellRole role() {
        return role;
    }

    /**
     * @return the value of the {@code status} key of a row result
     */
    public String token() {
        return role.token();
    }
}
