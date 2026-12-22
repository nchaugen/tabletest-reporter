package org.tabletest.junit;

import org.opentest4j.TestAbortedException;

/**
 * Stands in for the exception that {@code tabletest-junit} throws for a failing case of a row marked
 * as a known issue. The version that these tests run with is older than that exception.
 */
public final class KnownIssueException extends TestAbortedException {

    public KnownIssueException(String reason) {
        super(reason);
    }
}
