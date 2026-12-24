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

import java.util.Arrays;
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

        service.upsertAll(List.of(incoming));

        verify(biologicalObjectRepository).update(existing);
        verify(biologicalObjectRepository, never()).save(any());
        verifyNoInteractions(biologicalObjectSearchService, ontologiesService);
        assertEquals(List.of("LIGAND"), existing.getBiotypes());
        assertTrue(existing.getSynonyms().contains("Cholest-5-en-3-ol"));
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

        service.upsertAll(List.of(incoming));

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

        service.upsertAll(List.of(incoming));

        verify(biologicalObjectRepository).update(existingResolved);
        verify(biologicalObjectRepository, never()).save(any());
        verifyNoInteractions(ontologiesService);
        assertEquals(List.of("PROTEIN"), existingResolved.getBiotypes());
        assertTrue(existingResolved.getSynonyms().contains("CYTOCHROME P450SCC"));
    }

    @Test
    @DisplayName("Should handle null/empty batches and skip items with null or blank name")
    void shouldHandleEmptyBatchAndSkipBlankNames() {
        service.upsertAll(null);
        service.upsertAll(List.of());
        verifyNoInteractions(biologicalObjectRepository, biologicalObjectSearchService, ontologiesService);

        PubtatorBiologicalObject blankItem = new PubtatorBiologicalObject("   ", List.of("LIGAND"), List.of());
        PubtatorBiologicalObject validItem = new PubtatorBiologicalObject("TP53", List.of("PROTEIN"), List.of("TP53"));
        BiologicalObject existing = BiologicalObject.builder().id("bio-tp53").symbol("TP53").build();

        when(biologicalObjectRepository.findBySynonymIgnoreCase("TP53")).thenReturn(List.of(existing));

        service.upsertAll(Arrays.asList(null, blankItem, validItem));

        verify(biologicalObjectRepository, times(1)).findBySynonymIgnoreCase("TP53");
        verify(biologicalObjectRepository, times(1)).update(existing);
    }

    @Test
    @DisplayName("Should process duplicate names sequentially so second occurrence updates the first saved record")
    void shouldDeduplicateIntraBatchDuplicatesSequentially() {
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

        service.upsertAll(List.of(first, second));

        verify(biologicalObjectRepository, times(1)).save(resolved);
        verify(biologicalObjectRepository, times(1)).update(saved);
        assertEquals(List.of("LIGAND", "METABOLITE"), saved.getBiotypes());
        assertTrue(saved.getSynonyms().contains("CHOLESTERIN"));
    }

    @Test
    @DisplayName("Should isolate GO and MeSH ontology failures and per-item errors without aborting remaining items")
    void shouldIsolateOntologyAndItemFailures() {
        PubtatorBiologicalObject failingItem = new PubtatorBiologicalObject("FAIL_OBJ", List.of("PROTEIN"), List.of());
        PubtatorBiologicalObject createdWithOntError = new PubtatorBiologicalObject("NEW_OBJ", List.of("PROTEIN"), List.of("NEW_OBJ"));
        PubtatorBiologicalObject trailingValid = new PubtatorBiologicalObject("OK_OBJ", List.of("LIGAND"), List.of("OK_OBJ"));

        BiologicalObject resolvedNew = BiologicalObject.builder().symbol("NEW_OBJ").geneOntology(new GeneOntology()).build();
        BiologicalObject savedNew = BiologicalObject.builder().id("new-1").symbol("NEW_OBJ").geneOntology(new GeneOntology()).build();
        BiologicalObject existingOk = BiologicalObject.builder().id("ok-1").symbol("OK_OBJ").build();

        when(biologicalObjectRepository.findBySynonymIgnoreCase("FAIL_OBJ")).thenThrow(new RuntimeException("DB hiccup"));
        when(biologicalObjectRepository.findBySynonymIgnoreCase("NEW_OBJ")).thenReturn(List.of());
        when(biologicalObjectSearchService.request(any(BiologicalObjectConfig.class))).thenReturn(resolvedNew);
        when(biologicalObjectRepository.save(resolvedNew)).thenReturn(savedNew);
        doThrow(new RuntimeException("GO down")).when(ontologiesService).buildGeneOntologyTree(any());
        doThrow(new RuntimeException("MeSH down")).when(ontologiesService).buildMeshOntologyTree(any());
        when(biologicalObjectRepository.findBySynonymIgnoreCase("OK_OBJ")).thenReturn(List.of(existingOk));

        service.upsertAll(List.of(failingItem, createdWithOntError, trailingValid));

        verify(biologicalObjectRepository).save(resolvedNew);
        verify(ontologiesService).buildGeneOntologyTree(savedNew.getGeneOntology());
        verify(ontologiesService).buildMeshOntologyTree(savedNew);
        verify(biologicalObjectRepository).update(existingOk);
    }
}
