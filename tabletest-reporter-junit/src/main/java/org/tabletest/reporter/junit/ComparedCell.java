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

/**
 * The cell that a failed test case is about: the column of the value that the assertion expected,
 * and the value that the code gave in place of the cell.
 *
 * @param column      the position of the column in the table, from 1
 * @param actualValue the value as a cell holds one: a text, a list, a set, a map or null
 */
public record ComparedCell(int column, Object actualValue) {}
