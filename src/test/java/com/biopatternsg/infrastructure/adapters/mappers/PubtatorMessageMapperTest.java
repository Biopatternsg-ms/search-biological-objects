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
    @DisplayName("Should return null when mapping null model or null message")
    void shouldReturnNullForNullInputs() {
        assertNull(PubtatorMessageMapper.toMessage(null));
        assertNull(PubtatorMessageMapper.toDomain(null));
    }

    @Test
    @DisplayName("Should map PubtatorBiologicalObject to PubtatorObjectMessage and back")
    void shouldMapRoundTrip() {
        PubtatorBiologicalObject model = new PubtatorBiologicalObject(
                "CHOLESTEROL",
                List.of("LIGAND"),
                List.of("CHOLESTEROL", "Cholest-5-en-3-ol")
        );

        PubtatorObjectMessage message = PubtatorMessageMapper.toMessage(model);
        assertNotNull(message);
        assertEquals("CHOLESTEROL", message.name());
        assertEquals(List.of("LIGAND"), message.biotypes());
        assertEquals(List.of("CHOLESTEROL", "Cholest-5-en-3-ol"), message.synonyms());

        PubtatorBiologicalObject restored = PubtatorMessageMapper.toDomain(message);
        assertNotNull(restored);
        assertEquals(model.name(), restored.name());
        assertEquals(model.biotypes(), restored.biotypes());
        assertEquals(model.synonyms(), restored.synonyms());
    }

    @Test
    @DisplayName("Should normalize null lists to empty lists in PubtatorObjectMessage")
    void shouldNormalizeNullListsToEmptyLists() {
        PubtatorBiologicalObject model = new PubtatorBiologicalObject("TP53", null, null);

        PubtatorObjectMessage message = PubtatorMessageMapper.toMessage(model);
        assertNotNull(message);
        assertTrue(message.biotypes().isEmpty());
        assertTrue(message.synonyms().isEmpty());

        PubtatorBiologicalObject restored = PubtatorMessageMapper.toDomain(new PubtatorObjectMessage("TP53", null, null));
        assertNotNull(restored);
        assertTrue(restored.biotypes().isEmpty());
        assertTrue(restored.synonyms().isEmpty());
    }
}
