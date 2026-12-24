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
package com.biopatternsg.infrastructure.adapters.out.messaging;

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.infrastructure.adapters.dtos.PubtatorObjectMessage;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RabbitMqPubtatorQueueAdapterTest {

    @Mock
    private Emitter<PubtatorObjectMessage> emitter;

    @InjectMocks
    private RabbitMqPubtatorQueueAdapter adapter;

    @Test
    @DisplayName("Should map domain object and emit PubtatorObjectMessage to RabbitMQ channel")
    void shouldPublishMappedMessage() {
        PubtatorBiologicalObject model = new PubtatorBiologicalObject(
                "CHOLESTEROL",
                List.of("LIGAND"),
                List.of("CHOLESTEROL", "Cholest-5-en-3-ol")
        );
        when(emitter.send(any(PubtatorObjectMessage.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        adapter.publish(model);

        ArgumentCaptor<PubtatorObjectMessage> captor = ArgumentCaptor.forClass(PubtatorObjectMessage.class);
        verify(emitter).send(captor.capture());
        assertEquals("CHOLESTEROL", captor.getValue().name());
        assertEquals(List.of("LIGAND"), captor.getValue().biotypes());
        assertEquals(List.of("CHOLESTEROL", "Cholest-5-en-3-ol"), captor.getValue().synonyms());
    }

    @Test
    @DisplayName("Should ignore null PubtatorBiologicalObject without invoking emitter")
    void shouldIgnoreNullObject() {
        adapter.publish(null);
        verifyNoInteractions(emitter);
    }

    @Test
    @DisplayName("Should propagate exception when RabbitMQ publish fails")
    void shouldPropagateExceptionOnPublishFailure() {
        PubtatorBiologicalObject model = new PubtatorBiologicalObject("CYP11A1", List.of("PROTEIN"), List.of("CYP11A1"));
        CompletableFuture<Void> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Broker down"));
        when(emitter.send(any(PubtatorObjectMessage.class))).thenReturn(failedFuture);

        assertThrows(CompletionException.class, () -> adapter.publish(model));
    }
}
