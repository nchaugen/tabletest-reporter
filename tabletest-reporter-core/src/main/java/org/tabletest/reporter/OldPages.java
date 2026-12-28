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
package org.tabletest.reporter;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Knows the pages of the last report in a folder that the new report does not have, and takes them
 * away.
 *
 * <p>Only a page that the last report lists is one of them, and only in the format of the new report:
 * two reports in two formats can share a folder. Every other file in the folder belongs to someone else.
 */
final class OldPages {

    private static final Logger LOGGER = System.getLogger(OldPages.class.getName());

    private final Path folder;
    private final List<Path> pages;

    private OldPages(Path folder, List<Path> pages) {
        this.folder = folder;
        this.pages = List.copyOf(pages);
    }

    /**
     * @param newFiles the files of the pages that the new report writes, relative to its folder
     */
    static OldPages in(Path outDir, Format format, Set<String> newFiles) {
        Path folder = outDir.toAbsolutePath().normalize();
        return new OldPages(
                folder,
                PagesManifest.filesListedIn(outDir.resolve(PagesManifest.FILE_NAME)).stream()
                        .filter(file -> file.endsWith(format.extension()))
                        .filter(file -> !newFiles.contains(file))
                        .map(file -> folder.resolve(file).normalize())
                        .filter(page -> page.startsWith(folder))
                        .filter(Files::isRegularFile)
                        .toList());
    }

    /**
     * Deletes the pages, and each folder that then holds nothing. Call this before the new pages are
     * written: a file system that ignores case can hold an old and a new page as one file.
     */
    void delete() {
        pages.forEach(this::delete);
        if (!pages.isEmpty()) {
            LOGGER.log(Level.INFO, "Deleted {0} old page(s) of the last report in {1}", pages.size(), folder);
        }
    }

    private void delete(Path page) {
        try {
            Files.delete(page);
            deleteWhileEmpty(page.getParent());
        } catch (IOException e) {
            throw new RuntimeException("Failed to delete old page " + page, e);
        }
    }

    private void deleteWhileEmpty(Path directory) throws IOException {
        if (!directory.equals(folder) && isEmpty(directory)) {
            Files.delete(directory);
            deleteWhileEmpty(directory.getParent());
        }
    }

    private static boolean isEmpty(Path directory) throws IOException {
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            return !entries.iterator().hasNext();
        }
    }
}
