package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs every slug fixture of tabletest-spec against {@link Slugger}: one container for each
 * fixture file, one test for each case. The Swift writer runs the same fixtures, so a name gives
 * the same slug from both.
 */
class SlugFixturesTest {

    @TestFactory
    Stream<DynamicContainer> slugFixtures() {
        return SpecFixtures.filesOf("slug").stream().map(SlugFixturesTest::container);
    }

    private static DynamicContainer container(Path file) {
        return DynamicContainer.dynamicContainer(
                file.getFileName().toString(),
                SpecFixtures.casesIn(file).stream().map(SlugFixturesTest::test));
    }

    private static DynamicTest test(Map<String, Object> fixture) {
        String name = (String) fixture.get("input");
        return DynamicTest.dynamicTest(
                (String) fixture.get("name"),
                () -> assertThat(Slugger.slugify(name))
                        .describedAs("The slug of '%s'", name)
                        .isEqualTo(fixture.get("expect")));
    }
}
