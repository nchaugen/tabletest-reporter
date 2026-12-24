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

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads the methods of a class file, in the order the file holds them. The Java and Kotlin compilers
 * write them in the order of the source. The layout is in chapter 4 of the Java Virtual Machine
 * Specification.
 */
final class ClassFile {

    private static final int MAGIC = 0xCAFEBABE;

    private final List<String> methods;

    private ClassFile(List<String> methods) {
        this.methods = methods;
    }

    /** The class file of a type, or empty when the class loader of the type does not give it. */
    static Optional<ClassFile> of(Class<?> type) throws IOException {
        String fileName = type.getName().substring(type.getName().lastIndexOf('.') + 1) + ".class";
        try (InputStream file = type.getResourceAsStream(fileName)) {
            return file == null
                    ? Optional.empty()
                    : Optional.of(new ClassFile(readMethods(new DataInputStream(new BufferedInputStream(file)))));
        }
    }

    /** The name of each method with its descriptor, such as {@code items(I)V}. */
    List<String> methods() {
        return methods;
    }

    private static List<String> readMethods(DataInputStream file) throws IOException {
        if (file.readInt() != MAGIC) {
            throw new IOException("Not a class file");
        }
        skip(file, 4); // the version of the format
        Map<Integer, String> texts = readTexts(file);
        skip(file, 6); // the access flags, the class and its superclass
        skip(file, 2L * file.readUnsignedShort()); // the interfaces
        readMembers(file, texts); // the fields
        return List.copyOf(readMembers(file, texts));
    }

    /** The texts of the constant pool, by their index. */
    private static Map<Integer, String> readTexts(DataInputStream file) throws IOException {
        Map<Integer, String> texts = new HashMap<>();
        int count = file.readUnsignedShort();
        int index = 1;
        while (index < count) {
            int tag = file.readUnsignedByte();
            if (tag == 1) {
                texts.put(index, file.readUTF());
            } else {
                skip(file, sizeOfConstant(tag));
            }
            index += takesTwoIndexes(tag) ? 2 : 1;
        }
        return texts;
    }

    private static int sizeOfConstant(int tag) throws IOException {
        return switch (tag) {
            case 7, 8, 16, 19, 20 -> 2; // class, string, method type, module, package
            case 15 -> 3; // method handle
            case 3, 4, 9, 10, 11, 12, 17, 18 -> 4; // int, float, references, name and type, dynamic
            case 5, 6 -> 8; // long, double
            default -> throw new IOException("Unknown constant in a class file: " + tag);
        };
    }

    private static boolean takesTwoIndexes(int tag) {
        return tag == 5 || tag == 6;
    }

    /** Fields and methods have the same layout. */
    private static List<String> readMembers(DataInputStream file, Map<Integer, String> texts) throws IOException {
        List<String> members = new ArrayList<>();
        int count = file.readUnsignedShort();
        for (int member = 0; member < count; member++) {
            skip(file, 2); // the access flags
            members.add(texts.get(file.readUnsignedShort()) + texts.get(file.readUnsignedShort()));
            skipAttributes(file);
        }
        return members;
    }

    private static void skipAttributes(DataInputStream file) throws IOException {
        int count = file.readUnsignedShort();
        for (int attribute = 0; attribute < count; attribute++) {
            skip(file, 2); // the name
            skip(file, Integer.toUnsignedLong(file.readInt()));
        }
    }

    private static void skip(DataInputStream file, long bytes) throws IOException {
        file.skipNBytes(bytes);
    }
}
