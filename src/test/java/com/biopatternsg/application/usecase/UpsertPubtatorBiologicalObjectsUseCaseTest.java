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

import com.biopatternsg.application.services.PubtatorBiologicalObjectService;
import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UpsertPubtatorBiologicalObjectsUseCaseTest {

    @Mock
    private PubtatorBiologicalObjectService pubtatorBiologicalObjectService;

    @InjectMocks
    private UpsertPubtatorBiologicalObjectsUseCase useCase;

    @Test
    @DisplayName("execute should return early without calling service when input is null or empty")
    void executeShouldReturnEarlyOnNullOrEmpty() {
        useCase.execute(null);
        useCase.execute(List.of());

        verifyNoInteractions(pubtatorBiologicalObjectService);
    }

    @Test
    @DisplayName("execute should delegate non-empty list to PubtatorBiologicalObjectService")
    void executeShouldDelegateToService() {
        List<PubtatorBiologicalObject> items = List.of(
                new PubtatorBiologicalObject("CYP11A1", List.of("PROTEIN"), List.of("CYP11A1"))
        );

        useCase.execute(items);

        verify(pubtatorBiologicalObjectService).upsertAll(items);
    }
}
