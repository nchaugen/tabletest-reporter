package org.tabletest.reporter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

@DisplayName("Earlier runs")
class EarlierRunsTest {

    @TempDir
    Path workingDir;

    @DisplayName("Refuses a comparison that the report cannot show")
    @Description("The folder `results` exists. Blank means that the option was not given, or that nothing is refused.")
    @TableTest("""
        Scenario              | Format   | Single File | Before  | Name Of Before | Failed Run | Refused Because?
        Run before given      | html     | false       | results |                |            |
        Name given too        | html     | false       | results | main           |            |
        Failed run given too  | html     | false       | results |                | results    |
        Nothing to compare    | asciidoc | false       |         | {'', '  '}     |            |
        Failed run on its own | html     | false       |         |                | results    | A failed run needs the results from before the work too
        Name on its own       | html     | false       |         | main           |            | A name for the run before needs its results too
        Text format           | markdown | false       | results |                |            | Only the html format can show what changed
        Single file           | html     | true        | results |                |            | Only the html format can show what changed
        No such run before    | html     | false       | typo    |                |            | The directory of an earlier run does not exist
        No such failed run    | html     | false       | results |                | typo       | The directory of an earlier run does not exist
        """)
    void refusesAComparisonItCannotShow(
            String format,
            boolean singleFile,
            String before,
            String nameOfBefore,
            String failedRun,
            String refusedBecause)
            throws Exception {
        Files.createDirectories(workingDir.resolve("results"));
        EarlierRuns earlierRuns = new EarlierRuns(
                before == null ? null : workingDir.resolve(before),
                nameOfBefore,
                failedRun == null ? List.of() : List.of(workingDir.resolve(failedRun)));

        Throwable refusal = catchThrowable(() -> ReportConfigurationResolver.resolve(
                new ReportOptions(format, null, null, singleFile, null, null, null, earlierRuns)));

        assertThat(refusal == null ? "" : refusal.getMessage())
                .startsWith(refusedBecause == null ? "" : refusedBecause);
        assertThat(refusal == null).isEqualTo(refusedBecause == null);
    }
}
