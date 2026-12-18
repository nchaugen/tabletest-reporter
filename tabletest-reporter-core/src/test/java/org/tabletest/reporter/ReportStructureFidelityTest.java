package org.tabletest.reporter;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.TableTestPublisher;
import org.tabletest.reporter.support.SampleRun;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins {@link ReportStructure} against production: the pages the helper builds for a named test
 * class must be the pages the reporter builds from the YAML the JUnit extension writes when that
 * same class really runs. Without it the helper could drift from the extension — in how a page is
 * named, where its file lands, or what the class file says about its tables — and every published
 * structure rule would document the helper rather than the reporter.
 */
// Unpublished: a fidelity check on a test helper, not a rule about the reporter.
class ReportStructureFidelityTest {

    @TempDir
    Path workingDir;

    @Test
    void helperBuildsTheSamePagesARealRunDoes() {
        assertSamePages(
                StructureSample.class,
                List.of(
                        StructureSample.class.getName() + "#orderItems",
                        StructureSample.class.getName() + "#orderTotals"));
    }

    @Test
    void helperBuildsTheSamePagesARealRunDoesForANestedClass() {
        assertSamePages(
                NestedStructureSample.class, List.of(NestedStructureSample.class.getName() + "$WhenEmpty#items"));
    }

    private void assertSamePages(Class<?> sampleClass, List<String> sameTables) {
        Map<String, Object> fromRealRun =
                ReportStructure.pageTreeOf(ReportTree.process(SampleRun.outputFor(sampleClass, workingDir)));

        Map<String, Object> fromHelper = ReportStructure.pageTreeFor(sameTables, workingDir);

        assertThat(fromHelper).isEqualTo(fromRealRun);
    }
}

/**
 * Run only through {@link SampleRun}. The samples are top-level classes, because the helper reads
 * each {@code $} in a class name as a nested test class, and their names do not end in
 * {@code Test}, so the surrounding test run does not pick them up.
 */
@ExtendWith(TableTestPublisher.class)
class StructureSample {

    @TableTest("""
        Item  | Quantity
        Chair | 2
        """)
    void orderItems(String item, int quantity) {
        assertThat(item).isNotBlank();
        assertThat(quantity).isPositive();
    }

    @TableTest("""
        Order | Total
        A-1   | 99
        """)
    void orderTotals(String order, int total) {
        assertThat(order).isNotBlank();
        assertThat(total).isPositive();
    }
}

/** A class with no table of its own, around a nested class that has one. */
@ExtendWith(TableTestPublisher.class)
class NestedStructureSample {

    @Nested
    class WhenEmpty {

        @TableTest("""
            Item  | Quantity
            Chair | 2
            """)
        void items(String item, int quantity) {
            assertThat(item).isNotBlank();
            assertThat(quantity).isPositive();
        }
    }
}
