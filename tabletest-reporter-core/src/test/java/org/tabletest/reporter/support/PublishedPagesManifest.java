package org.tabletest.reporter.support;

import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Reads the list of pages a report wrote for a hosting site's build, so a rule can state what the
 * list says about one page.
 */
public final class PublishedPagesManifest {

    private static final String FILE_NAME = "tabletest-pages.json";

    private PublishedPagesManifest() {}

    /** The whole manifest a report wrote. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> of(Path outputDirectory) {
        try {
            String json = Files.readString(outputDirectory.resolve(FILE_NAME));
            return (Map<String, Object>) new Load(LoadSettings.builder().build()).loadFromString(json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The version of the token set the manifest names, or null where it names none or there is no manifest. */
    public static Integer tokenSetOf(Path outputDirectory) {
        return Files.exists(outputDirectory.resolve(FILE_NAME))
                ? (Integer) of(outputDirectory).get("tokens")
                : null;
    }

    /** The one entry for the page at the given path. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> entryAt(String path, Path outputDirectory) {
        return ((List<Map<String, Object>>) of(outputDirectory).get("pages"))
                .stream()
                        .filter(entry -> path.equals(entry.get("path")))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("The manifest lists no page at " + path));
    }

    /** The one entry for the page with the given ID. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> entryFor(String id, Path outputDirectory) {
        return ((List<Map<String, Object>>) of(outputDirectory).get("pages"))
                .stream()
                        .filter(entry -> id.equals(entry.get("id")))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("The manifest lists no page with the ID " + id));
    }
}
