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
package org.tabletest.reporter.changes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pairs the equal items of two lists so that as many as possible keep their order.
 */
final class OrderedPairs {

    private OrderedPairs() {}

    /**
     * @return for each old item, the position of its partner now, or nothing where it has none
     */
    static List<Optional<Integer>> of(List<?> old, List<?> now) {
        int[][] common = new int[old.size() + 1][now.size() + 1];
        for (int i = old.size() - 1; i >= 0; i--) {
            for (int j = now.size() - 1; j >= 0; j--) {
                common[i][j] = old.get(i).equals(now.get(j))
                        ? common[i + 1][j + 1] + 1
                        : Math.max(common[i + 1][j], common[i][j + 1]);
            }
        }
        List<Optional<Integer>> partners = new ArrayList<>();
        int j = 0;
        for (int i = 0; i < old.size(); i++) {
            while (j < now.size() && !old.get(i).equals(now.get(j)) && common[i][j + 1] >= common[i + 1][j]) {
                j++;
            }
            boolean paired = j < now.size() && old.get(i).equals(now.get(j));
            partners.add(paired ? Optional.of(j++) : Optional.empty());
        }
        return partners;
    }
}
