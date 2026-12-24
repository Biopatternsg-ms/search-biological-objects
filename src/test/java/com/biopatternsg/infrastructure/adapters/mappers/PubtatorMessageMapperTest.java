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

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.infrastructure.adapters.dtos.PubtatorObjectMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PubtatorMessageMapperTest {

    @Test
    @DisplayName("Should return null when mapping null PubtatorObjectMessage")
    void shouldReturnNullForNullMessage() {
        assertNull(PubtatorMessageMapper.toDomain(null));
    }

    @Test
    @DisplayName("Should map PubtatorObjectMessage to PubtatorBiologicalObject")
    void shouldMapMessageToDomain() {
        PubtatorObjectMessage message = new PubtatorObjectMessage(
                "CYP7A1",
                List.of("GENE", "PROTEIN"),
                List.of("CYP7A1", "CP7A")
        );

        PubtatorBiologicalObject domain = PubtatorMessageMapper.toDomain(message);

        assertNotNull(domain);
        assertEquals("CYP7A1", domain.name());
        assertEquals(List.of("GENE", "PROTEIN"), domain.biotypes());
        assertEquals(List.of("CYP7A1", "CP7A"), domain.synonyms());
    }

    @Test
    @DisplayName("Should normalize null lists in PubtatorObjectMessage to empty lists")
    void shouldNormalizeNullListsToEmptyLists() {
        PubtatorBiologicalObject domain = PubtatorMessageMapper.toDomain(new PubtatorObjectMessage("TP53", null, null));

        assertNotNull(domain);
        assertEquals("TP53", domain.name());
        assertTrue(domain.biotypes().isEmpty());
        assertTrue(domain.synonyms().isEmpty());
    }
}
