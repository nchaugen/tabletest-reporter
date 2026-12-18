package org.tabletest.reporter.junit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.engine.OutputDirectoryCreator;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.tabletest.junit.TableTest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/**
 * Verifies that the publisher reads a test class loaded by a class loader other than its own. Quarkus
 * 3.22 and later load a {@code @QuarkusTest} class, and the annotations on it, in a class loader of
 * their own, while JUnit loads the publisher in the application class loader.
 */
class SeparateClassLoaderTest {

    private static final String SAMPLE_CLASSES = TableTestPublisherTest.class.getName();

    @TempDir
    Path tempDir;

    @Test
    void shouldPublishTheSameYamlWhenTheTestClassHasItsOwnClassLoader() throws Exception {
        Path ownLoaderOutput = Files.createDirectory(tempDir.resolve("own-loader"));
        Path separateLoaderOutput = Files.createDirectory(tempDir.resolve("separate-loader"));

        publish(ownLoaderOutput, TableTestPublisherTest.AllRowsPassTest.class);
        publish(ownLoaderOutput, TableTestPublisherTest.DeclaredColumnRolesTest.class);
        try (URLClassLoader separateLoader = separateClassLoader()) {
            publish(separateLoaderOutput, loadSample(separateLoader, TableTestPublisherTest.AllRowsPassTest.class));
            publish(
                    separateLoaderOutput,
                    loadSample(separateLoader, TableTestPublisherTest.DeclaredColumnRolesTest.class));
        }

        Map<Path, String> expected = yamlFilesIn(ownLoaderOutput);
        assertFalse(expected.isEmpty(), "The test class loaded normally should publish YAML");
        assertEquals(expected, yamlFilesIn(separateLoaderOutput));
    }

    private static Class<?> loadSample(ClassLoader loader, Class<?> sample) throws ClassNotFoundException {
        Class<?> loaded = loader.loadClass(sample.getName());
        assertFalse(loaded == sample, "The sample class should come from the separate class loader");
        return loaded;
    }

    /**
     * Loads the sample test classes, the TableTest annotations and {@link ColumnRole} itself; leaves
     * JUnit and the publisher to the application class loader, as Quarkus does.
     */
    private static URLClassLoader separateClassLoader() {
        Predicate<String> ownsClass = name -> name.startsWith(SAMPLE_CLASSES)
                || name.startsWith("org.tabletest.junit.")
                || name.equals(ColumnRole.class.getName());
        return new ChildFirstClassLoader(
                new URL[] {
                    locationOf(TableTestPublisherTest.class), locationOf(TableTest.class), locationOf(ColumnRole.class)
                },
                SeparateClassLoaderTest.class.getClassLoader(),
                ownsClass);
    }

    private static URL locationOf(Class<?> type) {
        return type.getProtectionDomain().getCodeSource().getLocation();
    }

    private static void publish(Path outputDir, Class<?> testClass) {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(testClass))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(outputDirectory(outputDir))
                .execute()
                .testEvents()
                .assertStatistics(stats -> stats.failed(0));
    }

    private static OutputDirectoryCreator outputDirectory(Path outputDir) {
        return new OutputDirectoryCreator() {
            @Override
            public Path getRootDirectory() {
                return outputDir;
            }

            @Override
            public Path createOutputDirectory(TestDescriptor testDescriptor) {
                return outputDir;
            }
        };
    }

    private static Map<Path, String> yamlFilesIn(Path dir) throws IOException {
        try (Stream<Path> paths = Files.walk(dir)) {
            return paths.filter(path -> path.toString().endsWith(".yaml"))
                    .collect(Collectors.toMap(dir::relativize, SeparateClassLoaderTest::read));
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException cause) {
            throw new UncheckedIOException(cause);
        }
    }

    /** Loads the classes it owns from its own URLs before it asks its parent, as Quarkus does. */
    private static final class ChildFirstClassLoader extends URLClassLoader {
        private final Predicate<String> ownsClass;

        ChildFirstClassLoader(URL[] urls, ClassLoader parent, Predicate<String> ownsClass) {
            super(urls, parent);
            this.ownsClass = ownsClass;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!ownsClass.test(name)) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                Class<?> owned = loaded != null ? loaded : findClass(name);
                if (resolve) {
                    resolveClass(owned);
                }
                return owned;
            }
        }
    }
}
