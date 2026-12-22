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

import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.platform.commons.support.AnnotationSupport;

import java.lang.reflect.Method;
import java.util.Set;

/**
 * Knows the order of the annotations that give a test method its cases. JUnit runs the cases of
 * each annotation in that order, so a source above the table gives the first cases of the run.
 */
final class CaseSources {

    /** By name, since a test class can carry its own copy of these types: see {@link NamedAnnotation}. */
    private static final Set<String> TABLE_SOURCES = Set.of(
            "org.tabletest.junit.TableArgumentsProvider", "io.github.nchaugen.tabletest.junit.TableArgumentsProvider");

    /**
     * @return true if an annotation above {@code @TableTest}, such as {@code @MethodSource}, gives
     * cases too
     */
    static boolean hasSourceAboveTable(Method method) {
        return AnnotationSupport.findRepeatableAnnotations(method, ArgumentsSource.class).stream()
                .findFirst()
                .filter(first -> !TABLE_SOURCES.contains(first.value().getName()))
                .isPresent();
    }
}
