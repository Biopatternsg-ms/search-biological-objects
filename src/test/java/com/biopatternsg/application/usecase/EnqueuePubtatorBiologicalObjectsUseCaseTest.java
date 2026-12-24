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
package com.biopatternsg.application.usecase;

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.port.out.messaging.PubtatorObjectQueuePublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class EnqueuePubtatorBiologicalObjectsUseCaseTest {

    @Mock
    private PubtatorObjectQueuePublisher pubtatorObjectQueuePublisher;

    @InjectMocks
    private EnqueuePubtatorBiologicalObjectsUseCase useCase;

    @Test
    @DisplayName("Should return 0 without publishing when input list is null or empty")
    void shouldReturnZeroForNullOrEmptyInput() {
        assertEquals(0, useCase.execute(null));
        assertEquals(0, useCase.execute(List.of()));
        verifyNoInteractions(pubtatorObjectQueuePublisher);
    }

    @Test
    @DisplayName("Should publish each valid object individually and skip null or blank names")
    void shouldPublishValidObjectsAndSkipInvalidNames() {
        PubtatorBiologicalObject first = new PubtatorBiologicalObject("CHOLESTEROL", List.of("LIGAND"), List.of("CHOLESTEROL"));
        PubtatorBiologicalObject blank = new PubtatorBiologicalObject("   ", List.of("PROTEIN"), List.of());
        PubtatorBiologicalObject second = new PubtatorBiologicalObject("CYP11A1", List.of("PROTEIN"), List.of("CYP11A1"));

        int enqueued = useCase.execute(Arrays.asList(first, null, blank, second));

        assertEquals(2, enqueued);
        verify(pubtatorObjectQueuePublisher).publish(first);
        verify(pubtatorObjectQueuePublisher).publish(second);
    }

    @Test
    @DisplayName("Should isolate mid-batch publishing failure, continue remaining items, and return only succeeded count")
    void shouldIsolatePublishFailureAndCountOnlySuccessfulPublishes() {
        PubtatorBiologicalObject first = new PubtatorBiologicalObject("CHOLESTEROL", List.of("LIGAND"), List.of("CHOLESTEROL"));
        PubtatorBiologicalObject failing = new PubtatorBiologicalObject("FAIL_OBJ", List.of("PROTEIN"), List.of("FAIL_OBJ"));
        PubtatorBiologicalObject third = new PubtatorBiologicalObject("TP53", List.of("PROTEIN"), List.of("TP53"));

        doNothing().when(pubtatorObjectQueuePublisher).publish(first);
        doThrow(new RuntimeException("Broker unavailable")).when(pubtatorObjectQueuePublisher).publish(failing);
        doNothing().when(pubtatorObjectQueuePublisher).publish(third);

        int enqueued = useCase.execute(List.of(first, failing, third));

        assertEquals(2, enqueued);
        verify(pubtatorObjectQueuePublisher).publish(first);
        verify(pubtatorObjectQueuePublisher).publish(failing);
        verify(pubtatorObjectQueuePublisher).publish(third);
    }
}
