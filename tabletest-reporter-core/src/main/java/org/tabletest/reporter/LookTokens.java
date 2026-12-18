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

/**
 * Names the stylesheet of look tokens that an HTML report writes for a site's own pages, and the
 * version of the token set it holds. The names in the set are the contract: a name that goes or
 * changes is a new set version.
 */
final class LookTokens {

    static final String FILE_NAME = "tabletest-tokens.css";

    static final int SET_VERSION = 1;

    private LookTokens() {}
}
