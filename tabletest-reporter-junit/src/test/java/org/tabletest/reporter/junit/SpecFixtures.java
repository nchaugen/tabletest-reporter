package org.tabletest.reporter.junit;

import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Finds and reads the fixture files of tabletest-spec that {@code scripts/sync-fixtures.sh} copies
 * into the test resources. A fixture file is JSON, which the YAML reader of this module reads as
 * it is, so the tests need no JSON library.
 */
final class SpecFixtures {

    private SpecFixtures() {}

    /**
     * The fixture files of one kind in name order, failing when there are none, so that zero
     * cases is never a pass.
     */
    static List<Path> filesOf(String kind) {
        URL folder = SpecFixtures.class.getResource("/spec-fixtures/" + kind);
        if (folder == null) {
            throw new IllegalStateException("No " + kind + " fixtures: run scripts/sync-fixtures.sh");
        }
        try (Stream<Path> files = Files.list(Path.of(folder.toURI()))) {
            List<Path> fixtures = files.filter(
                            file -> file.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList();
            if (fixtures.isEmpty()) {
                throw new IllegalStateException("No fixture files in " + folder);
            }
            return fixtures;
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot list the fixtures in " + folder, error);
        } catch (URISyntaxException error) {
            throw new IllegalStateException("Cannot find the fixtures in " + folder, error);
        }
    }

    /** The cases of one fixture file, each as the map of its fields. */
    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> casesIn(Path file) {
        try {
            Load json = new Load(LoadSettings.builder().build());
            return (List<Map<String, Object>>) json.loadFromString(Files.readString(file));
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot read the fixture file " + file, error);
        }
    }
}
