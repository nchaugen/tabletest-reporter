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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * What the site that hosts the report adds to every HTML page: its stylesheets, its scripts, and
 * whether the page keeps the reporter's own mode button. Sourced from the {@code site:} section of
 * a {@code tabletest-reporter.yaml} sidecar file.
 *
 * <p>An address is declared once for the whole report. A relative address resolves against the
 * report root, so a page at any depth loads the same file; an address with a scheme, or one that
 * starts with a slash, reaches the page as written. The reporter never checks that the file
 * exists, so a site can write its files before or after the report.
 *
 * @param stylesheets the addresses of the site's stylesheets, in declared order
 * @param scripts the addresses of the site's scripts, in declared order
 * @param themeToggle whether a page keeps the reporter's mode button; false when the site brings
 *     its own
 * @param includes the HTML the site has inserted as written, from the files the section names
 */
public record SiteChrome(List<String> stylesheets, List<String> scripts, boolean themeToggle, SiteIncludes includes) {

    /** The absent case: the site adds nothing, and every page keeps its mode button. */
    public static final SiteChrome NONE = new SiteChrome(List.of(), List.of(), true);

    /** A scheme such as {@code https:}, or a leading slash: an address that is not relative. */
    private static final Pattern NOT_RELATIVE = Pattern.compile("^(?:[a-zA-Z][a-zA-Z0-9+.-]*:|/)");

    public SiteChrome {
        stylesheets = List.copyOf(stylesheets);
        scripts = List.copyOf(scripts);
        includes = includes == null ? SiteIncludes.NONE : includes;
    }

    /** Chrome that names no file to insert. */
    public SiteChrome(List<String> stylesheets, List<String> scripts, boolean themeToggle) {
        this(stylesheets, scripts, themeToggle, SiteIncludes.NONE);
    }

    /**
     * Parses the site chrome from a raw YAML map (as loaded by {@link ContextLoader}). A document
     * with no {@code site:} section yields {@link #NONE}. A list entry that is not text is skipped,
     * and a {@code themeToggle} that is not a boolean keeps the button, so a typo never fails a
     * report. A file the section names resolves against the working directory.
     */
    public static SiteChrome parse(Map<String, Object> yaml) {
        return parse(yaml, Path.of(""));
    }

    /**
     * Parses the site chrome, reading each file the section names from the given directory — the
     * directory of the sidecar file.
     */
    public static SiteChrome parse(Map<String, Object> yaml, Path baseDirectory) {
        return parse(yaml, baseDirectory, SiteChromeOptions.NONE);
    }

    /** Resolves site options against the sidecar before reading the selected include files. */
    static SiteChrome parse(Map<String, Object> yaml, Path baseDirectory, SiteChromeOptions options) {
        if (yaml == null || !(yaml.get("site") instanceof Map<?, ?> site)) {
            return NONE.overriddenBy(options);
        }
        SiteChromeOptions overrides = options == null ? SiteChromeOptions.NONE : options;
        SiteIncludes includes = SiteIncludes.parse(site, baseDirectory, overrides);
        SiteChrome declared = new SiteChrome(
                addresses(site.get("stylesheets")),
                addresses(site.get("scripts")),
                !Boolean.FALSE.equals(site.get("themeToggle")),
                includes);
        return declared.withOptions(overrides, includes);
    }

    /**
     * The chrome after an entry point's options: each part the options set replaces the part read
     * from the sidecar file, and each part they leave unset keeps it.
     *
     * @param options the options an entry point received, or null when it received none
     */
    public SiteChrome overriddenBy(SiteChromeOptions options) {
        if (options == null || options.equals(SiteChromeOptions.NONE)) {
            return this;
        }
        return withOptions(options, includes.overriddenBy(options.head(), options.header(), options.footer()));
    }

    private SiteChrome withOptions(SiteChromeOptions options, SiteIncludes resolvedIncludes) {
        return new SiteChrome(
                isSet(options.stylesheets()) ? options.stylesheets() : stylesheets,
                isSet(options.scripts()) ? options.scripts() : scripts,
                options.themeToggle() != null ? options.themeToggle() : themeToggle,
                resolvedIncludes);
    }

    private static boolean isSet(List<String> addresses) {
        return addresses != null && !addresses.isEmpty();
    }

    /**
     * The template context entry for one page.
     *
     * @param assetRoot the relative path from the page up to the report root
     * @param page what the page is and where it sits
     * @return the page's stylesheet and script addresses, whether it keeps its mode button, and
     *     the site's HTML for its head, header and footer
     */
    Map<String, Object> toMap(String assetRoot, PageIdentity page) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("stylesheets", resolved(stylesheets, assetRoot));
        context.put("scripts", resolved(scripts, assetRoot));
        context.put("themeToggle", themeToggle);
        context.putAll(includes.toMap(assetRoot, page));
        return context;
    }

    private static List<String> resolved(List<String> addresses, String assetRoot) {
        return addresses.stream()
                .map(address -> NOT_RELATIVE.matcher(address).find() ? address : assetRoot + address)
                .toList();
    }

    private static List<String> addresses(Object declared) {
        Stream<?> entries = declared instanceof List<?> list ? list.stream() : Stream.of(declared);
        return entries.filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(address -> !address.isBlank())
                .toList();
    }
}
