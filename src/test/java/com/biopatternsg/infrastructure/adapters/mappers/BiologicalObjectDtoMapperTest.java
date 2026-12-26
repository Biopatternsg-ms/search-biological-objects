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
package com.biopatternsg.infrastructure.adapters.mappers;

import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.infrastructure.adapters.dtos.BiologicalObjectDetailDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class BiologicalObjectDtoMapperTest {

    @Test
    void toDetailDto_shouldIncludeIdentifiers() {
        List<String> identifiers = List.of("NCBIGene:1581", "HGNC:2651", "UniProtKB:P22680");
        List<String> biotypes = List.of("PROTEIN");
        BiologicalObject domain = BiologicalObject.builder()
                .id("obj-1")
                .symbol("CYP7A1")
                .hgncId("HGNC:2651")
                .uniprotId("P22680")
                .identifiers(identifiers)
                .biotypes(biotypes)
                .build();

        BiologicalObjectDetailDTO dto = BiologicalObjectDtoMapper.toDetailDto(domain);

        assertNotNull(dto);
        assertEquals("CYP7A1", dto.symbol());
        assertEquals(identifiers, dto.identifiers());
        assertEquals(biotypes, dto.biotypes());
    }

    @Test
    void toDetailDto_shouldReturnNullWhenInputIsNull() {
        assertNull(BiologicalObjectDtoMapper.toDetailDto(null));
    }
}
