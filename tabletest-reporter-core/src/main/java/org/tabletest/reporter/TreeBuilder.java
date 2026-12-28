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

import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static java.util.Comparator.comparingInt;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

/**
 * Builds a ReportNode tree directly from YAML sources.
 * Finds the deepest common ancestor path and creates intermediate index nodes automatically.
 */
final class TreeBuilder {

    private TreeBuilder() {}

    static ReportNode buildTree(List<Source> sources) {
        if (sources.isEmpty()) {
            return null;
        }

        Map<Path, Source> sourcesByPath = indexByPath(sources);

        List<ClassInfo> classes = newestOfEachClass(
                sources.stream().map(TreeBuilder::parseClassInfo).flatMap(Optional::stream));
        List<NodeEntry> contentEntries = classes.stream()
                .flatMap(classInfo -> streamNodeEntries(classInfo, sourcesByPath))
                .toList();

        if (contentEntries.isEmpty()) {
            return null;
        }

        Map<Path, NodeEntry> nodesByPath = withAFolderForEachClass(buildNodeMap(contentEntries), classes);
        Path commonRoot = findCommonRoot(contentEntries);

        return commonRoot != null
                ? buildNode(commonRoot, commonRoot, nodesByPath)
                : buildWithSyntheticRoot(nodesByPath);
    }

    private static Map<Path, Source> indexByPath(List<Source> sources) {
        return sources.stream()
                .collect(toMap(source -> source.path().normalize(), identity(), TreeBuilder::newestSource));
    }

    private static Source newestSource(Source left, Source right) {
        return right.lastModified().isAfter(left.lastModified()) ? right : left;
    }

    /**
     * One entry for each test class. Several modules, or several accumulated test runs, can publish one
     * class. The class that was written last wins with its own tables, so the report never holds a table
     * that the latest run of the class does not have.
     */
    private static List<ClassInfo> newestOfEachClass(Stream<ClassInfo> classes) {
        return List.copyOf(
                classes.collect(toMap(ClassInfo::className, identity(), TreeBuilder::newestClass, LinkedHashMap::new))
                        .values());
    }

    private static ClassInfo newestClass(ClassInfo left, ClassInfo right) {
        return right.lastModified.isAfter(left.lastModified) ? right : left;
    }

    private static Stream<NodeEntry> streamNodeEntries(ClassInfo classInfo, Map<Path, Source> sourcesByPath) {
        Path classPath = TargetPathResolver.classPathFromClassName(classInfo.className);
        NodeEntry classEntry =
                new NodeEntry(classPath, classInfo.slug, classInfo.yaml, classInfo.lastModified, null, null, null);

        Set<String> tableSlugs = classInfo.tableTests.stream()
                .map(TableTestRef::slug)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        Stream<NodeEntry> tableEntries = classInfo.tableTests.stream()
                .map(entry -> entry.withSlug(clearOfTheIndexFile(entry.slug, tableSlugs)))
                .map(entry -> toTableEntry(classInfo.className, classPath, classInfo.sourcePath, entry, sourcesByPath))
                .flatMap(Optional::stream);

        return Stream.concat(Stream.of(classEntry), tableEntries);
    }

    /**
     * A table slug that does not take the class page's file. A class page is the index file of
     * its folder, so a table slugged {@code index} gets the first free number, as duplicate slugs
     * do when they are published.
     */
    private static String clearOfTheIndexFile(String slug, Set<String> tableSlugs) {
        if (slug == null || !slug.equalsIgnoreCase("index")) {
            return slug;
        }
        return FreeNames.of(slug, tableSlugs).findFirst().orElseThrow();
    }

    private static Optional<NodeEntry> toTableEntry(
            String className, Path classPath, Path sourcePath, TableTestRef ref, Map<Path, Source> sourcesByPath) {

        if (ref.slug == null) {
            return Optional.empty();
        }

        Path tableResource = TargetPathResolver.resolveTableResource(sourcePath, ref.path);
        if (tableResource == null) {
            return Optional.empty();
        }

        Source tableSource = sourcesByPath.get(tableResource.normalize());
        if (tableSource == null) {
            return Optional.empty();
        }

        String testId = ref.methodName == null ? null : className + "#" + ref.methodName;
        return Optional.of(new NodeEntry(
                classPath.resolve(ref.slug),
                ref.slug,
                tableSource.yaml(),
                tableSource.lastModified(),
                testId,
                ref.variant,
                ref.position));
    }

    private static Map<Path, NodeEntry> buildNodeMap(List<NodeEntry> contentEntries) {
        Map<Path, NodeEntry> nodesByPath =
                contentEntries.stream().collect(toMap(NodeEntry::path, identity(), TreeBuilder::newestEntry));

        Set<Path> ancestorPaths = contentEntries.stream()
                .flatMap(entry -> streamAncestors(entry.path))
                .collect(java.util.stream.Collectors.toSet());

        ancestorPaths.stream()
                .filter(path -> !nodesByPath.containsKey(path))
                .forEach(path ->
                        nodesByPath.put(path, new NodeEntry(path, pathName(path), null, null, null, null, null)));

        return nodesByPath;
    }

    /**
     * The same nodes, where no class page takes the folder of another page. A class page is the index
     * file of a folder named after the class, and two classes can have one name. Such classes get the
     * free numbers in the order of their class names, as two tables with one name do. A package keeps
     * its name, because its name is also its title.
     */
    private static Map<Path, NodeEntry> withAFolderForEachClass(
            Map<Path, NodeEntry> nodesByPath, List<ClassInfo> classes) {
        Set<Path> classPaths = classes.stream()
                .map(classInfo -> TargetPathResolver.classPathFromClassName(classInfo.className))
                .collect(java.util.stream.Collectors.toSet());
        Map<Path, NodeEntry> renamed = new HashMap<>(nodesByPath);
        nodesByPath.values().stream()
                .filter(entry -> classPaths.contains(entry.path) || entry.resource == null)
                .collect(groupingBy(entry -> Optional.ofNullable(entry.path.getParent())))
                .values()
                .forEach(folders ->
                        numberedClasses(folders, classPaths).forEach(entry -> renamed.put(entry.path, entry)));
        return renamed;
    }

    /** The classes among the pages of one folder that need a number, with their numbered names. */
    private static List<NodeEntry> numberedClasses(List<NodeEntry> siblings, Set<Path> classPaths) {
        Map<String, List<NodeEntry>> siblingsByFolder = siblings.stream().collect(groupingBy(NodeEntry::folder));
        return siblingsByFolder.values().stream()
                .filter(sameFolder -> sameFolder.size() > 1)
                .flatMap(sameFolder -> numbered(
                        sameFolder.stream()
                                .filter(entry -> classPaths.contains(entry.path))
                                .sorted(Comparator.comparing(NodeEntry::path))
                                .toList(),
                        siblingsByFolder.keySet()))
                .toList();
    }

    private static Stream<NodeEntry> numbered(List<NodeEntry> classes, Set<String> takenFolders) {
        List<String> names = classes.isEmpty()
                ? List.of()
                : FreeNames.of(classes.getFirst().folder(), takenFolders)
                        .limit(classes.size())
                        .toList();
        return IntStream.range(0, names.size()).mapToObj(i -> classes.get(i).withName(names.get(i)));
    }

    /**
     * On duplicate node paths the entry from the most recently modified source wins, so the report
     * reflects the latest run rather than whichever file happens to sort first.
     */
    private static NodeEntry newestEntry(NodeEntry left, NodeEntry right) {
        if (left.resource == null || left.lastModified == null) {
            return right.resource != null ? right : left;
        }
        if (right.resource == null || right.lastModified == null) {
            return left;
        }
        return right.lastModified.isAfter(left.lastModified) ? right : left;
    }

    private static Stream<Path> streamAncestors(Path path) {
        return Stream.iterate(path.getParent(), p -> p != null && p.getNameCount() > 0, Path::getParent);
    }

    private static String pathName(Path path) {
        return path.getFileName() != null ? path.getFileName().toString() : null;
    }

    private static Path findCommonRoot(List<NodeEntry> contentEntries) {
        return contentEntries.stream()
                .map(entry -> streamAncestors(entry.path).collect(java.util.stream.Collectors.toSet()))
                .reduce((a, b) -> {
                    a.retainAll(b);
                    return a;
                })
                .flatMap(ancestors -> ancestors.stream().max(comparingInt(Path::getNameCount)))
                .orElse(null);
    }

    private static ReportNode buildWithSyntheticRoot(Map<Path, NodeEntry> nodesByPath) {
        Set<Path> topLevelPaths =
                nodesByPath.keySet().stream().map(path -> path.getName(0)).collect(java.util.stream.Collectors.toSet());

        List<ReportNode> children = topLevelPaths.stream()
                .sorted(readingOrder(nodesByPath))
                .map(path -> buildNode(path, null, nodesByPath))
                .toList();

        return new IndexNode(null, "", null, children);
    }

    private static ReportNode buildNode(Path nodePath, Path commonRoot, Map<Path, NodeEntry> nodesByPath) {
        NodeEntry entry = nodesByPath.get(nodePath);
        String name = nameOf(entry);
        Map<String, Object> resource = entry != null ? entry.resource : null;
        String outPath = buildOutPath(nodePath, commonRoot, nodesByPath);

        List<Path> childPaths = nodesByPath.keySet().stream()
                .filter(p -> isDirectChildOf(nodePath, p))
                .sorted(readingOrder(nodesByPath))
                .toList();

        if (childPaths.isEmpty()) {
            return entry != null
                    ? new TableNode(name, outPath, resource, entry.testId, entry.variant)
                    : new TableNode(name, outPath, resource);
        }

        List<ReportNode> children = childPaths.stream()
                .map(path -> buildNode(path, commonRoot, nodesByPath))
                .toList();

        return new IndexNode(name, outPath, resource, children, qualifiedNameOf(nodePath));
    }

    /**
     * The order in which a page lists the pages below it: the tables whose position in the source is
     * known by that position, then every other page by name.
     */
    private static Comparator<Path> readingOrder(Map<Path, NodeEntry> nodesByPath) {
        return Comparator.comparing(
                        (Path path) -> positionOf(nodesByPath.get(path)),
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(path -> nameOf(nodesByPath.get(path)), Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Comparator.naturalOrder());
    }

    private static Integer positionOf(NodeEntry entry) {
        return entry != null ? entry.position : null;
    }

    private static String nameOf(NodeEntry entry) {
        return entry != null ? entry.name : null;
    }

    private static String qualifiedNameOf(Path nodePath) {
        return StreamSupport.stream(nodePath.spliterator(), false)
                .map(Path::toString)
                .collect(java.util.stream.Collectors.joining("."));
    }

    private static boolean isDirectChildOf(Path parent, Path candidate) {
        Path candidateParent = candidate.getParent();
        return candidateParent != null && candidateParent.equals(parent);
    }

    private static String buildOutPath(Path nodePath, Path commonRoot, Map<Path, NodeEntry> nodesByPath) {
        if (commonRoot == null) {
            return buildOutPathSegments(nodePath, nodePath, nodesByPath);
        }
        if (nodePath.equals(commonRoot)) {
            return "";
        }
        Path relativePath = commonRoot.relativize(nodePath);
        return buildOutPathSegments(relativePath, commonRoot, nodesByPath);
    }

    private static String buildOutPathSegments(Path path, Path basePath, Map<Path, NodeEntry> nodesByPath) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.getNameCount(); i++) {
            Path fullPath = basePath.equals(path) ? path.subpath(0, i + 1) : basePath.resolve(path.subpath(0, i + 1));
            NodeEntry entry = nodesByPath.get(fullPath);
            String segment = entry != null && entry.name != null
                    ? entry.folder()
                    : path.getName(i).toString().toLowerCase();
            // Out paths use '/' on every platform: they end up in hrefs and anchors, not only files
            sb.append('/').append(segment);
        }
        return sb.toString();
    }

    // --- YAML Parsing ---

    private static Optional<ClassInfo> parseClassInfo(Source source) {
        Map<String, Object> yaml = source.yaml();
        if (yaml.isEmpty()) {
            return Optional.empty();
        }

        String className = stringValue(yaml, "className");
        String slug = stringValue(yaml, "slug");
        Object tableTestsValue = yaml.get("tableTests");

        if (className == null || slug == null || !(tableTestsValue instanceof List<?>)) {
            return Optional.empty();
        }

        List<TableTestRef> tableTests = parseTableTestRefs(tableTestsValue);
        return Optional.of(new ClassInfo(source.path(), yaml, source.lastModified(), className, slug, tableTests));
    }

    private static List<TableTestRef> parseTableTestRefs(Object tableTestsValue) {
        if (!(tableTestsValue instanceof List<?> entries)) {
            return List.of();
        }
        return entries.stream()
                .filter(Map.class::isInstance)
                .map(entry -> parseTableTestRef((Map<?, ?>) entry))
                .flatMap(Optional::stream)
                .toList();
    }

    private static Optional<TableTestRef> parseTableTestRef(Map<?, ?> map) {
        String path = stringValue(map, "path");
        if (path == null) {
            return Optional.empty();
        }
        return Optional.of(new TableTestRef(
                path,
                stringValue(map, "methodName"),
                stringValue(map, "slug"),
                stringValue(map, "variant"),
                map.get("position") instanceof Integer position ? position : null));
    }

    private static String stringValue(Map<?, ?> map, String key) {
        return map.get(key) instanceof String s && !s.isBlank() ? s : null;
    }

    // --- Data Records ---

    private record ClassInfo(
            Path sourcePath,
            Map<String, Object> yaml,
            Instant lastModified,
            String className,
            String slug,
            List<TableTestRef> tableTests) {}

    private record TableTestRef(String path, String methodName, String slug, String variant, Integer position) {
        TableTestRef withSlug(String slug) {
            return new TableTestRef(path, methodName, slug, variant, position);
        }
    }

    private record NodeEntry(
            Path path,
            String name,
            Map<String, Object> resource,
            Instant lastModified,
            String testId,
            String variant,
            Integer position) {

        NodeEntry withName(String name) {
            return new NodeEntry(path, name, resource, lastModified, testId, variant, position);
        }

        /** The name of the page as its address writes it. */
        String folder() {
            return name.toLowerCase();
        }
    }
}
