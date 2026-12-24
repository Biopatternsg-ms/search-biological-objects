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

import com.biopatternsg.application.services.BiologicalObjectSearchService;
import com.biopatternsg.application.services.OntologiesService;
import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.domain.models.GeneOntology;
import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.models.pipeline_config.BiologicalObjectConfig;
import com.biopatternsg.domain.port.out.repositories.BiologicalObjectRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PubtatorBiologicalObjectServiceImplTest {

    @Mock
    private BiologicalObjectRepository biologicalObjectRepository;

    @Mock
    private BiologicalObjectSearchService biologicalObjectSearchService;

    @Mock
    private OntologiesService ontologiesService;

    @InjectMocks
    private PubtatorBiologicalObjectServiceImpl service;

    @Test
    @DisplayName("Should merge missing synonyms and biotypes and update when local synonym match exists")
    void shouldUpdateExistingLocalSynonymMatchWithoutExternalCalls() {
        BiologicalObject existing = BiologicalObject.builder()
                .id("bio-1")
                .symbol("cholesterol")
                .synonyms(new HashSet<>(Set.of("cholesterol")))
                .build();
        PubtatorBiologicalObject incoming = new PubtatorBiologicalObject(
                "CHOLESTEROL",
                List.of("ligand"),
                List.of("CHOLESTEROL", "Cholest-5-en-3-ol")
        );

        when(biologicalObjectRepository.findBySynonymIgnoreCase("CHOLESTEROL")).thenReturn(List.of(existing));

        service.upsert(incoming);

        verify(biologicalObjectRepository).update(existing);
        verify(biologicalObjectRepository, never()).save(any());
        verifyNoInteractions(biologicalObjectSearchService, ontologiesService);
        assertEquals(List.of("LIGAND"), existing.getBiotypes());
        assertTrue(existing.getSynonyms().contains("Cholest-5-en-3-ol"));
    }

    @Test
    @DisplayName("Should skip MongoDB update when local match already contains all incoming synonyms and biotypes")
    void shouldSkipUpdateWhenLocalMatchHasNoNewMetadata() {
        BiologicalObject existing = BiologicalObject.builder()
                .id("bio-1")
                .symbol("cholesterol")
                .synonyms(new HashSet<>(Set.of("cholesterol")))
                .biotypes(List.of("LIGAND"))
                .build();
        PubtatorBiologicalObject incoming = new PubtatorBiologicalObject(
                "CHOLESTEROL",
                List.of("ligand"),
                List.of("CHOLESTEROL")
        );

        when(biologicalObjectRepository.findBySynonymIgnoreCase("CHOLESTEROL")).thenReturn(List.of(existing));

        service.upsert(incoming);

        verify(biologicalObjectRepository, never()).update(any());
        verify(biologicalObjectRepository, never()).save(any());
        verifyNoInteractions(biologicalObjectSearchService, ontologiesService);
    }

    @Test
    @DisplayName("Should update all matched local objects when multiple records share the synonym")
    void shouldUpdateMultipleLocalMatches() {
        BiologicalObject first = BiologicalObject.builder().id("bio-1").symbol("A").build();
        BiologicalObject second = BiologicalObject.builder().id("bio-2").symbol("B").build();
        PubtatorBiologicalObject incoming = new PubtatorBiologicalObject("SHARED", List.of("PROTEIN"), List.of("SHARED_SYN"));

        when(biologicalObjectRepository.findBySynonymIgnoreCase("SHARED")).thenReturn(List.of(first, second));

        service.upsert(incoming);

        verify(biologicalObjectRepository).update(first);
        verify(biologicalObjectRepository).update(second);
        verifyNoInteractions(biologicalObjectSearchService, ontologiesService);
    }

    @Test
    @DisplayName("Should resolve externally, save, and trigger GO and MeSH ontologies when no local match and resolved id is null")
    void shouldCreateNewObjectAndTriggerOntologies() {
        PubtatorBiologicalObject incoming = new PubtatorBiologicalObject(
                "CYP11A1",
                List.of("PROTEIN"),
                List.of("CYP11A1", "CYTOCHROME P450SCC")
        );
        GeneOntology go = new GeneOntology();
        BiologicalObject resolved = BiologicalObject.builder()
                .symbol("CYP11A1")
                .name("Cytochrome P450 family 11")
                .geneOntology(go)
                .build();
        BiologicalObject saved = BiologicalObject.builder()
                .id("new-id-1")
                .symbol("CYP11A1")
                .name("Cytochrome P450 family 11")
                .geneOntology(go)
                .biotypes(List.of("PROTEIN"))
                .build();

        when(biologicalObjectRepository.findBySynonymIgnoreCase("CYP11A1")).thenReturn(List.of());
        when(biologicalObjectSearchService.request(any(BiologicalObjectConfig.class))).thenReturn(resolved);
        when(biologicalObjectRepository.save(resolved)).thenReturn(saved);

        service.upsert(incoming);

        ArgumentCaptor<BiologicalObjectConfig> configCaptor = ArgumentCaptor.forClass(BiologicalObjectConfig.class);
        verify(biologicalObjectSearchService).request(configCaptor.capture());
        assertEquals("CYP11A1", configCaptor.getValue().getSymbol());

        verify(biologicalObjectRepository).save(resolved);
        verify(biologicalObjectRepository, never()).update(any());
        assertEquals(List.of("PROTEIN"), resolved.getBiotypes());
        assertTrue(resolved.getSynonyms().contains("CYTOCHROME P450SCC"));
        verify(ontologiesService).buildGeneOntologyTree(go);
        verify(ontologiesService).buildMeshOntologyTree(saved);
    }

    @Test
    @DisplayName("Should update existing record without saving duplicate or rebuilding ontologies when search resolves existing id")
    void shouldUpdateWhenExternalSearchResolvesExistingLocalObject() {
        PubtatorBiologicalObject incoming = new PubtatorBiologicalObject(
                "CYTOCHROME P450SCC",
                List.of("PROTEIN"),
                List.of("CYTOCHROME P450SCC")
        );
        BiologicalObject existingResolved = BiologicalObject.builder()
                .id("existing-id-42")
                .symbol("CYP11A1")
                .synonyms(new HashSet<>(Set.of("CYP11A1")))
                .build();

        when(biologicalObjectRepository.findBySynonymIgnoreCase("CYTOCHROME P450SCC")).thenReturn(List.of());
        when(biologicalObjectSearchService.request(any(BiologicalObjectConfig.class))).thenReturn(existingResolved);

        service.upsert(incoming);

        verify(biologicalObjectRepository).update(existingResolved);
        verify(biologicalObjectRepository, never()).save(any());
        verifyNoInteractions(ontologiesService);
        assertEquals(List.of("PROTEIN"), existingResolved.getBiotypes());
        assertTrue(existingResolved.getSynonyms().contains("CYTOCHROME P450SCC"));
    }

    @Test
    @DisplayName("Should skip null or blank items without querying repository")
    void shouldSkipNullOrBlankItems() {
        service.upsert(null);
        service.upsert(new PubtatorBiologicalObject(null, List.of("LIGAND"), List.of()));
        service.upsert(new PubtatorBiologicalObject("   ", List.of("LIGAND"), List.of()));
        verifyNoInteractions(biologicalObjectRepository, biologicalObjectSearchService, ontologiesService);
    }

    @Test
    @DisplayName("Should do nothing when external search returns null")
    void shouldHandleNullSearchResultGracefully() {
        PubtatorBiologicalObject incoming = new PubtatorBiologicalObject("UNKNOWN", List.of("LIGAND"), List.of());
        when(biologicalObjectRepository.findBySynonymIgnoreCase("UNKNOWN")).thenReturn(List.of());
        when(biologicalObjectSearchService.request(any(BiologicalObjectConfig.class))).thenReturn(null);

        service.upsert(incoming);

        verify(biologicalObjectRepository, never()).save(any());
        verify(biologicalObjectRepository, never()).update(any());
        verifyNoInteractions(ontologiesService);
    }

    @Test
    @DisplayName("Should process sequential calls for same entity without creating duplicates")
    void shouldDeduplicateSequentialCalls() {
        PubtatorBiologicalObject first = new PubtatorBiologicalObject("CHOLESTEROL", List.of("LIGAND"), List.of("CHOLESTEROL"));
        PubtatorBiologicalObject second = new PubtatorBiologicalObject("CHOLESTEROL", List.of("METABOLITE"), List.of("CHOLESTERIN"));

        BiologicalObject resolved = BiologicalObject.builder().symbol("CHOLESTEROL").build();
        BiologicalObject saved = BiologicalObject.builder()
                .id("saved-chol-1")
                .symbol("CHOLESTEROL")
                .synonyms(new HashSet<>(Set.of("CHOLESTEROL")))
                .biotypes(List.of("LIGAND"))
                .build();

        when(biologicalObjectRepository.findBySynonymIgnoreCase("CHOLESTEROL"))
                .thenReturn(List.of())
                .thenReturn(List.of(saved));
        when(biologicalObjectSearchService.request(any(BiologicalObjectConfig.class))).thenReturn(resolved);
        when(biologicalObjectRepository.save(resolved)).thenReturn(saved);

        service.upsert(first);
        service.upsert(second);

        verify(biologicalObjectRepository, times(1)).save(resolved);
        verify(biologicalObjectRepository, times(1)).update(saved);
        assertEquals(List.of("LIGAND", "METABOLITE"), saved.getBiotypes());
        assertTrue(saved.getSynonyms().contains("CHOLESTERIN"));
    }

    @Test
    @DisplayName("Should isolate GO and MeSH ontology failures without failing persisted object")
    void shouldIsolateOntologyFailures() {
        PubtatorBiologicalObject createdWithOntError = new PubtatorBiologicalObject("NEW_OBJ", List.of("PROTEIN"), List.of("NEW_OBJ"));
        BiologicalObject resolvedNew = BiologicalObject.builder().symbol("NEW_OBJ").geneOntology(new GeneOntology()).build();
        BiologicalObject savedNew = BiologicalObject.builder().id("new-1").symbol("NEW_OBJ").geneOntology(new GeneOntology()).build();

        when(biologicalObjectRepository.findBySynonymIgnoreCase("NEW_OBJ")).thenReturn(List.of());
        when(biologicalObjectSearchService.request(any(BiologicalObjectConfig.class))).thenReturn(resolvedNew);
        when(biologicalObjectRepository.save(resolvedNew)).thenReturn(savedNew);
        doThrow(new RuntimeException("GO down")).when(ontologiesService).buildGeneOntologyTree(any());
        doThrow(new RuntimeException("MeSH down")).when(ontologiesService).buildMeshOntologyTree(any());

        service.upsert(createdWithOntError);

        verify(biologicalObjectRepository).save(resolvedNew);
        verify(ontologiesService).buildGeneOntologyTree(savedNew.getGeneOntology());
        verify(ontologiesService).buildMeshOntologyTree(savedNew);
    }
}
