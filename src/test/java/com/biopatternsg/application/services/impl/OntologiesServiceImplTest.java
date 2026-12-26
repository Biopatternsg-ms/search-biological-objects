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
package com.biopatternsg.application.services.impl;

import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.domain.port.out.external_repositories.OntologiesRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class OntologiesServiceImplTest {

    @Mock
    private OntologiesRepository ontologiesRepository;

    @InjectMocks
    private OntologiesServiceImpl ontologiesService;

    @Test
    @DisplayName("Should skip ontologies call when BiologicalObject already has a non-blank meshId")
    void shouldSkipWhenMeshIdAlreadyPresent() {
        BiologicalObject biologicalObject = BiologicalObject.builder()
                .id("bio-1")
                .symbol("CYP7A1")
                .meshId("67553219")
                .build();

        ontologiesService.buildMeshOntologyTree(biologicalObject);

        verifyNoInteractions(ontologiesRepository);
    }

    @Test
    @DisplayName("Should call ontologies repository when meshId is null or blank")
    void shouldCallRepositoryWhenMeshIdIsNullOrBlank() {
        BiologicalObject withNullMesh = BiologicalObject.builder()
                .id("bio-1")
                .symbol("CYP7A1")
                .build();
        BiologicalObject withBlankMesh = BiologicalObject.builder()
                .id("bio-2")
                .symbol("CYP11A1")
                .meshId("   ")
                .build();

        ontologiesService.buildMeshOntologyTree(withNullMesh);
        ontologiesService.buildMeshOntologyTree(withBlankMesh);

        verify(ontologiesRepository).buildMeshOntologyTree(withNullMesh);
        verify(ontologiesRepository).buildMeshOntologyTree(withBlankMesh);
    }

    @Test
    @DisplayName("Should skip ontologies call when BiologicalObject is null")
    void shouldSkipWhenBiologicalObjectIsNull() {
        ontologiesService.buildMeshOntologyTree(null);

        verifyNoInteractions(ontologiesRepository);
    }
}
