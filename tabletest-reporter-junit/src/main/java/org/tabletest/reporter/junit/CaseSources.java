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
import java.util.List;
import java.util.Optional;

/**
 * Knows the order of the annotations that give a test method its cases. JUnit runs the cases of
 * each annotation in that order, so a source above the table gives the first cases of the run.
 */
final class CaseSources {

    /**
     * The sources of the two table annotations. The report shows the table of the first one that is
     * present, as {@link TableTestAnnotationResolver} does. By name, since a test class can carry its
     * own copy of these types: see {@link NamedAnnotation}.
     */
    private static final List<String> TABLE_SOURCES = List.of(
            "org.tabletest.junit.TableArgumentsProvider", "io.github.nchaugen.tabletest.junit.TableArgumentsProvider");

    /**
     * @return true if an annotation above the table in the report gives cases too, such as
     * {@code @MethodSource} or the deprecated {@code @TableTest}
     */
    static boolean hasSourceAboveTable(Method method) {
        List<String> sources = AnnotationSupport.findRepeatableAnnotations(method, ArgumentsSource.class).stream()
                .map(source -> source.value().getName())
                .toList();
        Optional<String> tableSource =
                TABLE_SOURCES.stream().filter(sources::contains).findFirst();
        return !sources.isEmpty() && !tableSource.equals(Optional.of(sources.get(0)));
    }
}
