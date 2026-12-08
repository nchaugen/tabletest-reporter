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
import java.util.List;

/**
 * The hosting site's chrome as one entry point (the CLI, the Maven plugin or the Gradle plugin)
 * received it, before it meets the sidecar file. A part the entry point did not set is null, or an
 * empty list, and leaves the sidecar's value in place; a part it did set replaces that value. This
 * lets an integrator that runs the reporter add its site without editing the project's
 * {@code tabletest-reporter.yaml}.
 *
 * @param stylesheets the addresses of the site's stylesheets, or null or empty when not set
 * @param scripts the addresses of the site's scripts, or null or empty when not set
 * @param themeToggle whether a page keeps the reporter's mode button, or null when not set
 * @param head the file of HTML for the end of the head, or null when not set
 * @param header the file of HTML for the start of the body, or null when not set
 * @param footer the file of HTML for the end of the body, or null when not set
 */
public record SiteChromeOptions(
        List<String> stylesheets, List<String> scripts, Boolean themeToggle, Path head, Path header, Path footer) {

    /** Options that set nothing, so the sidecar decides every part. */
    public static final SiteChromeOptions NONE = new SiteChromeOptions(null, null, null);

    /** Options for the site's addresses and mode button only. */
    public SiteChromeOptions(List<String> stylesheets, List<String> scripts, Boolean themeToggle) {
        this(stylesheets, scripts, themeToggle, null, null, null);
    }
}
