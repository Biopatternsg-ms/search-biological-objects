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
package com.biopatternsg.infrastructure.adapters.in.messaging;

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.port.in.ProcessPubtatorBiologicalObject;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PubtatorObjectQueueConsumerTest {

    @Mock
    private ProcessPubtatorBiologicalObject processPubtatorBiologicalObject;

    @InjectMocks
    private PubtatorObjectQueueConsumer consumer;

    @Test
    @DisplayName("Should deserialize JsonObject and delegate to ProcessPubtatorBiologicalObject inbound port")
    void shouldConsumeValidMessage() {
        JsonObject payload = new JsonObject()
                .put("name", "CHOLESTEROL")
                .put("biotypes", new JsonArray().add("LIGAND"))
                .put("synonyms", new JsonArray().add("CHOLESTEROL").add("Cholest-5-en-3-ol"));

        consumer.consume(payload);

        ArgumentCaptor<PubtatorBiologicalObject> captor = ArgumentCaptor.forClass(PubtatorBiologicalObject.class);
        verify(processPubtatorBiologicalObject).execute(captor.capture());
        assertEquals("CHOLESTEROL", captor.getValue().name());
        assertEquals(List.of("LIGAND"), captor.getValue().biotypes());
        assertEquals(List.of("CHOLESTEROL", "Cholest-5-en-3-ol"), captor.getValue().synonyms());
    }

    @Test
    @DisplayName("Should safely skip null payload without invoking inbound port")
    void shouldSkipNullPayload() {
        assertDoesNotThrow(() -> consumer.consume(null));
        verifyNoInteractions(processPubtatorBiologicalObject);
    }

    @Test
    @DisplayName("Should safely skip payload with missing or blank name without invoking inbound port")
    void shouldSkipPayloadWithNullOrBlankName() {
        JsonObject missingName = new JsonObject()
                .put("biotypes", new JsonArray().add("PROTEIN"))
                .put("synonyms", new JsonArray().add("CYP7A1"));
        JsonObject blankName = new JsonObject()
                .put("name", "   ")
                .put("biotypes", new JsonArray().add("PROTEIN"))
                .put("synonyms", new JsonArray().add("CYP7A1"));

        assertDoesNotThrow(() -> consumer.consume(missingName));
        assertDoesNotThrow(() -> consumer.consume(blankName));
        verifyNoInteractions(processPubtatorBiologicalObject);
    }

    @Test
    @DisplayName("Should catch and isolate malformed JsonObject deserialization errors without rethrowing")
    void shouldIsolateMalformedPayloadErrors() {
        JsonObject malformed = new JsonObject()
                .put("name", "CHOLESTEROL")
                .put("biotypes", "not-a-list");

        assertDoesNotThrow(() -> consumer.consume(malformed));
        verifyNoInteractions(processPubtatorBiologicalObject);
    }

    @Test
    @DisplayName("Should catch and isolate runtime exceptions from inbound port to prevent infinite redelivery loops")
    void shouldIsolateProcessingExceptions() {
        JsonObject payload = new JsonObject()
                .put("name", "CYP11A1")
                .put("biotypes", new JsonArray().add("PROTEIN"))
                .put("synonyms", new JsonArray().add("CYP11A1"));

        doThrow(new RuntimeException("Unexpected downstream failure"))
                .when(processPubtatorBiologicalObject).execute(any(PubtatorBiologicalObject.class));

        assertDoesNotThrow(() -> consumer.consume(payload));
        verify(processPubtatorBiologicalObject).execute(any(PubtatorBiologicalObject.class));
    }
}
