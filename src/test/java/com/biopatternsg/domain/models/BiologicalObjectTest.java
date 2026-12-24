/*
 * Copyright © 2026 biopatternsg (biopatternsg@gmail.com)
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
package com.biopatternsg.domain.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BiologicalObjectTest {

    @Test
    @DisplayName("addBiotypes should trim, normalize to uppercase, filter null/blank, and deduplicate case-insensitively")
    void addBiotypesShouldNormalizeAndDeduplicate() {
        BiologicalObject obj = BiologicalObject.builder().symbol("CYP11A1").build();

        obj.addBiotypes(Arrays.asList("protein", "PROTEIN", " ", "", null, " ligand ", "Ligand"));

        assertEquals(List.of("PROTEIN", "LIGAND"), obj.getBiotypes());
    }

    @Test
    @DisplayName("addBiotypes should handle immutable initial list and deduplicate against existing entries")
    void addBiotypesShouldHandleImmutableExistingList() {
        BiologicalObject obj = BiologicalObject.builder()
                .symbol("CHOLESTEROL")
                .biotypes(List.of("LIGAND"))
                .build();

        obj.addBiotypes(List.of("ligand", "metabolite"));

        assertEquals(List.of("LIGAND", "METABOLITE"), obj.getBiotypes());
    }

    @Test
    @DisplayName("addBiotypes should no-op on null or empty input")
    void addBiotypesShouldNoOpOnNullOrEmpty() {
        BiologicalObject obj = BiologicalObject.builder().symbol("TP53").build();

        obj.addBiotypes(null);
        obj.addBiotypes(List.of());

        assertNull(obj.getBiotypes());
    }
}
