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

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.Arrays;
import java.util.Optional;

/**
 * An annotation found on an element by the name of its type. A test class from another class
 * loader, as Quarkus 3.22 and later give a {@code @QuarkusTest} class, carries its own copy of each
 * annotation type, so a lookup by the publisher's own class finds nothing.
 */
record NamedAnnotation(Annotation annotation) {

    /**
     * Finds the annotation on the element whose type has the first of the given names that is
     * present.
     */
    static Optional<NamedAnnotation> on(AnnotatedElement element, String... typeNames) {
        Annotation[] present = element.getAnnotations();
        return Arrays.stream(typeNames)
                .flatMap(typeName -> Arrays.stream(present)
                        .filter(annotation ->
                                annotation.annotationType().getName().equals(typeName)))
                .findFirst()
                .map(NamedAnnotation::new);
    }

    /** Reads a text attribute. An attribute that holds several lines is joined with line breaks. */
    String text(String attribute) {
        Object value = valueOf(attribute);
        return value instanceof String[] lines ? String.join("\n", lines) : (String) value;
    }

    private Object valueOf(String attribute) {
        try {
            return annotation.annotationType().getMethod(attribute).invoke(annotation);
        } catch (ReflectiveOperationException cause) {
            throw new IllegalStateException(
                    "Cannot read " + attribute + " of @"
                            + annotation.annotationType().getName(),
                    cause);
        }
    }
}
