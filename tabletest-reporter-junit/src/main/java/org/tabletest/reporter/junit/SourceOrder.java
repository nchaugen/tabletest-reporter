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

import java.io.IOException;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Knows the order in which the source of a test class holds its tests. Reflection gives the methods
 * of a class in no fixed order, so the order comes from the class files. The tests that a class
 * inherits come before its own.
 */
final class SourceOrder {

    private final Map<Method, Integer> positions;

    private SourceOrder(Map<Method, Integer> positions) {
        this.positions = positions;
    }

    /** The order of the given tests, or an order with no positions when a class file cannot be read. */
    static SourceOrder of(Class<?> testClass, List<Method> tests) {
        try {
            List<Method> ordered = inSourceOrder(testClass, tests);
            return new SourceOrder(IntStream.range(0, ordered.size())
                    .boxed()
                    .collect(Collectors.toMap(ordered::get, index -> index + 1)));
        } catch (UnknownOrderException cause) {
            return new SourceOrder(Map.of());
        }
    }

    /** The place of a test among the tests of its class, from 1, or null when the order is not known. */
    Integer positionOf(Method test) {
        return positions.get(test);
    }

    private static List<Method> inSourceOrder(Class<?> testClass, List<Method> tests) {
        List<Class<?>> hierarchy = hierarchyOf(testClass);
        Map<Class<?>, List<String>> methodsByClass = tests.stream()
                .map(Method::getDeclaringClass)
                .distinct()
                .collect(Collectors.toMap(Function.identity(), SourceOrder::methodsInClassFileOf));
        return tests.stream()
                .sorted(Comparator.comparing((Method test) -> hierarchy.indexOf(test.getDeclaringClass()))
                        .thenComparing(test -> test.getDeclaringClass().getName())
                        .thenComparing(test -> placeIn(methodsByClass.get(test.getDeclaringClass()), test)))
                .toList();
    }

    /** The superclasses of a class from the top, then the class itself. An interface is not in it. */
    private static List<Class<?>> hierarchyOf(Class<?> testClass) {
        List<Class<?>> hierarchy = Stream.<Class<?>>iterate(testClass, type -> type != null, Class::getSuperclass)
                .collect(Collectors.toList());
        Collections.reverse(hierarchy);
        return hierarchy;
    }

    private static List<String> methodsInClassFileOf(Class<?> type) {
        try {
            return ClassFile.of(type).map(ClassFile::methods).orElseThrow(UnknownOrderException::new);
        } catch (IOException cause) {
            throw new UnknownOrderException();
        }
    }

    private static int placeIn(List<String> methods, Method test) {
        int place = methods.indexOf(test.getName() + descriptorOf(test));
        return Optional.of(place).filter(found -> found >= 0).orElseThrow(UnknownOrderException::new);
    }

    private static String descriptorOf(Method method) {
        return MethodType.methodType(method.getReturnType(), method.getParameterTypes())
                .toMethodDescriptorString();
    }

    private static final class UnknownOrderException extends RuntimeException {}
}
