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
class ProcessPubtatorBiologicalObjectUseCaseTest {

    @Mock
    private PubtatorBiologicalObjectService pubtatorBiologicalObjectService;

    @InjectMocks
    private ProcessPubtatorBiologicalObjectUseCase useCase;

    @Test
    @DisplayName("Should delegate valid PubTator object to PubtatorBiologicalObjectService")
    void shouldDelegateValidObjectToService() {
        PubtatorBiologicalObject item = new PubtatorBiologicalObject("CYP11A1", List.of("PROTEIN"), List.of("CYP11A1"));

        useCase.execute(item);

        verify(pubtatorBiologicalObjectService).upsert(item);
    }

    @Test
    @DisplayName("Should skip null or blank name without invoking service")
    void shouldSkipNullOrBlankObject() {
        useCase.execute(null);
        useCase.execute(new PubtatorBiologicalObject(null, List.of("LIGAND"), List.of()));
        useCase.execute(new PubtatorBiologicalObject("   ", List.of("LIGAND"), List.of()));

        verifyNoInteractions(pubtatorBiologicalObjectService);
    }
}
