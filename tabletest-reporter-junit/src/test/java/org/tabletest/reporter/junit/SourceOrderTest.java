package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import javax.tools.ToolProvider;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class SourceOrderTest {

    @TempDir
    Path tempDir;

    @DisplayName("Reads the order of the tests from the source of a class")
    @Description("""
        The test class is OrderTest. Java gives the methods of a class in no fixed order, so the
        order comes from the compiled class, which keeps the order of the source.
        """)
    @TableTest("""
        Scenario                                | Source                                                                                                                                                                                                                              | Tests In Order?
        Names not in the order of the alphabet  | ['class OrderTest {', '  void totals() {}', '  void items() {}', '  void discounts() {}', '}']                                                                                                                                      | ['totals()', 'items()', 'discounts()']
        Two tests with one name                 | ['class OrderTest {', '  void items(String name) {}', '  void totals() {}', '  void items(int count) {}', '}']                                                                                                                      | ['items(String)', 'totals()', 'items(int)']
        Tests that the class inherits           | ['class OrderTest extends PriceTest {', '  void items() {}', '}', 'class PriceTest {', '  void totals() {}', '  void discounts() {}', '}']                                                                                          | ['totals()', 'discounts()', 'items()']
        A test that the class overrides         | ['class OrderTest extends PriceTest {', '  void totals() {}', '  void items() {}', '}', 'class PriceTest {', '  void totals() {}', '  void discounts() {}', '}']                                                                    | ['discounts()', 'totals()', 'items()']
        A test of an interface                  | ['class OrderTest implements Priced {', '  void items() {}', '}', 'interface Priced {', '  default void totals() {}', '}']                                                                                                          | ['totals()', 'items()']
        Numbers and other members before a test | ['class OrderTest {', '  static final long LIMIT = 5_000_000_000L;', '  static final double RATE = 1.25;', '  String name = "Ærlig " + LIMIT;', '  Runnable task = () -> items();', '  void totals() {}', '  void items() {}', '}'] | ['totals()', 'items()']
        """)
    void readsTheOrderOfTheTests(@Lines List<String> source, @Lines List<String> testsInOrder) throws Exception {
        try (URLClassLoader loader = compiled(source)) {
            Class<?> testClass = loader.loadClass("OrderTest");
            List<Method> tests = testsOf(testClass);

            SourceOrder order = SourceOrder.of(testClass, tests);

            assertThat(tests.stream()
                            .sorted(Comparator.comparing(order::positionOf))
                            .map(SourceOrderTest::signatureOf))
                    .isEqualTo(testsInOrder);
        }
    }

    @Test
    void shouldCountThePositionsFromOne() throws Exception {
        try (URLClassLoader loader = compiled(List.of("class OrderTest { void totals() {} void items() {} }"))) {
            Class<?> testClass = loader.loadClass("OrderTest");

            SourceOrder order = SourceOrder.of(testClass, testsOf(testClass));

            assertThat(order.positionOf(testClass.getDeclaredMethod("totals"))).isEqualTo(1);
            assertThat(order.positionOf(testClass.getDeclaredMethod("items"))).isEqualTo(2);
        }
    }

    @Test
    void shouldStateNoPositionWhenTheClassFileCannotBeRead() throws Exception {
        try (URLClassLoader loader = compiled(List.of("class OrderTest { void totals() {} void items() {} }"))) {
            Class<?> testClass = loader.loadClass("OrderTest");
            Files.delete(tempDir.resolve("OrderTest.class"));

            SourceOrder order = SourceOrder.of(testClass, testsOf(testClass));

            assertThat(testsOf(testClass)).allMatch(test -> order.positionOf(test) == null);
        }
    }

    private URLClassLoader compiled(List<String> source) throws IOException {
        Path file = Files.write(tempDir.resolve("OrderTest.java"), source);
        int exitCode = ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-encoding", "UTF-8", "-d", tempDir.toString(), file.toString());
        assertThat(exitCode).as("The source compiles").isZero();
        return new URLClassLoader(new URL[] {tempDir.toUri().toURL()}, null);
    }

    /** The tests that JUnit finds in a class, by name, so their order says nothing about the source. */
    private static List<Method> testsOf(Class<?> testClass) {
        List<Method> own = declaredIn(testClass);
        Stream<Method> inherited = Stream.concat(
                        Stream.of(testClass.getSuperclass()), Arrays.stream(testClass.getInterfaces()))
                .filter(type -> type != Object.class)
                .filter(Objects::nonNull)
                .flatMap(type -> declaredIn(type).stream())
                .filter(method ->
                        own.stream().noneMatch(test -> signatureOf(test).equals(signatureOf(method))));
        return Stream.concat(own.stream(), inherited)
                .sorted(Comparator.comparing(SourceOrderTest::signatureOf))
                .toList();
    }

    private static List<Method> declaredIn(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> !method.isSynthetic())
                .toList();
    }

    private static String signatureOf(Method method) {
        return Arrays.stream(method.getParameterTypes())
                .map(Class::getSimpleName)
                .collect(Collectors.joining(", ", method.getName() + "(", ")"));
    }
}
