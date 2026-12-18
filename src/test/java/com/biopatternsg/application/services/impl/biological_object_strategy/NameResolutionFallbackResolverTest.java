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
package com.biopatternsg.application.services.impl.biological_object_strategy;

import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.domain.models.external_entities.HGNCResponse;
import com.biopatternsg.domain.models.external_entities.NameResolutionResult;
import com.biopatternsg.domain.models.external_entities.NormalizedNodeResult;
import com.biopatternsg.domain.models.external_entities.UniprotResponse;
import com.biopatternsg.domain.port.out.external_repositories.HGNCRepository;
import com.biopatternsg.domain.port.out.external_repositories.NameResolutionRepository;
import com.biopatternsg.domain.port.out.external_repositories.NodeNormalizationRepository;
import com.biopatternsg.domain.port.out.external_repositories.UniprotRepository;
import com.biopatternsg.domain.port.out.repositories.BiologicalObjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NameResolutionFallbackResolverTest {

    @Mock
    private NameResolutionRepository nameResolutionRepository;

    @Mock
    private BiologicalObjectRepository biologicalObjectRepository;

    @Mock
    private HGNCRepository hgncRepository;

    @Mock
    private UniprotRepository uniprotRepository;

    @Mock
    private NodeNormalizationRepository nodeNormalizationRepository;

    private NameResolutionFallbackResolver resolver;

    @BeforeEach
    void setUp() {
        ExternalBiologicalObjectEnricher enricher =
                new ExternalBiologicalObjectEnricher(hgncRepository, uniprotRepository, nodeNormalizationRepository);
        resolver = new NameResolutionFallbackResolver(
                nameResolutionRepository, biologicalObjectRepository, enricher);
    }

    @Test
    void resolve_shouldEnrichViaHgncAndUniprotInSinglePassWithoutRecursiveNormalization() {
        when(nameResolutionRepository.lookupBySymbol("cholesterol 7-alpha-hydroxylase"))
                .thenReturn(Optional.of(new NameResolutionResult(
                        "NCBIGene:1581", "CYP7A1", Set.of("CP7A", "cholesterol 7-alpha-hydroxylase"))));
        List<String> normalizedIds = List.of("NCBIGene:1581", "HGNC:2651", "UniProtKB:P22680", "MESH:C553219");
        when(nodeNormalizationRepository.findNormalizedNode("NCBIGene:1581"))
                .thenReturn(Optional.of(new NormalizedNodeResult("NCBIGene:1581", "CYP7A1", normalizedIds)));
        when(hgncRepository.findHgncIdInformation("HGNC:2651")).thenReturn(
                HGNCResponse.builder()
                        .id("HGNC:2651")
                        .symbol("CYP7A1")
                        .name("cytochrome P450 family 7 subfamily A member 1")
                        .uniprotId("P22680")
                        .geneFamilies(List.of("Cytochrome P450"))
                        .synonyms(Set.of("CYP7"))
                        .build()
        );
        when(uniprotRepository.findInfo("P22680")).thenReturn(
                UniprotResponse.builder()
                        .id("P22680")
                        .goBp(List.of("GO:0006699"))
                        .synonyms(Set.of("CP7A1_HUMAN"))
                        .build()
        );

        Optional<BiologicalObject> result = resolver.resolve("cholesterol 7-alpha-hydroxylase");

        assertTrue(result.isPresent());
        BiologicalObject obj = result.get();
        assertEquals("HGNC:2651", obj.getHgncId());
        assertEquals("P22680", obj.getUniprotId());
        assertEquals("CYP7A1", obj.getSymbol());
        assertEquals(normalizedIds, obj.getIdentifiers());
        assertTrue(obj.getSynonyms().contains("CP7A"));
        assertTrue(obj.getSynonyms().contains("CP7A1_HUMAN"));
        assertNotNull(obj.getGeneOntology());
        assertEquals(List.of("GO:0006699"), obj.getGeneOntology().getBiologicalProcess());

        // Single pass: Node Normalization called only once with curie, never again after HGNC/UniProt enrichment
        verify(nodeNormalizationRepository, times(1)).findNormalizedNode("NCBIGene:1581");
        verify(hgncRepository).findHgncIdInformation("HGNC:2651");
        verify(uniprotRepository).findInfo("P22680");
    }

    @Test
    void resolve_shouldReuseExistingLocalObjectAndMergeSynonymsAndIdentifiers() {
        when(nameResolutionRepository.lookupBySymbol("CP7A"))
                .thenReturn(Optional.of(new NameResolutionResult("NCBIGene:1581", "CYP7A1", Set.of("CP7A"))));
        when(nodeNormalizationRepository.findNormalizedNode("NCBIGene:1581"))
                .thenReturn(Optional.of(new NormalizedNodeResult(
                        "NCBIGene:1581", "CYP7A1", List.of("NCBIGene:1581", "HGNC:2651", "UniProtKB:P22680"))));
        BiologicalObject existingLocal = BiologicalObject.builder()
                .id("mongo-id-1")
                .hgncId("HGNC:2651")
                .symbol("CYP7A1")
                .build();
        when(biologicalObjectRepository.findByHgncId("HGNC:2651")).thenReturn(existingLocal);

        Optional<BiologicalObject> result = resolver.resolve("CP7A");

        assertTrue(result.isPresent());
        assertEquals("mongo-id-1", result.get().getId());
        assertTrue(result.get().getSynonyms().contains("CP7A"));
        assertEquals(List.of("NCBIGene:1581", "HGNC:2651", "UniProtKB:P22680"), result.get().getIdentifiers());
        verifyNoInteractions(hgncRepository, uniprotRepository);
    }

    @Test
    void resolve_shouldBuildBaselineObjectWhenNeitherHgncNorUniprotReturnsData() {
        when(nameResolutionRepository.lookupBySymbol("CUSTOM_ALIAS"))
                .thenReturn(Optional.of(new NameResolutionResult("NCBIGene:999", "CanonicalLabel", Set.of("AliasA"))));
        when(nodeNormalizationRepository.findNormalizedNode("NCBIGene:999"))
                .thenReturn(Optional.of(new NormalizedNodeResult("NCBIGene:999", "CanonicalLabel", List.of("NCBIGene:999"))));

        Optional<BiologicalObject> result = resolver.resolve("CUSTOM_ALIAS");

        assertTrue(result.isPresent());
        assertEquals("CUSTOM_ALIAS", result.get().getSymbol());
        assertEquals("CanonicalLabel", result.get().getName());
        assertTrue(result.get().getSynonyms().contains("AliasA"));
        assertEquals(List.of("NCBIGene:999"), result.get().getIdentifiers());
    }

    @Test
    void resolve_shouldReturnEmptyWhenNameResolutionReturnsEmpty() {
        when(nameResolutionRepository.lookupBySymbol("UNKNOWN")).thenReturn(Optional.empty());

        assertTrue(resolver.resolve("UNKNOWN").isEmpty());
        verifyNoInteractions(nodeNormalizationRepository, biologicalObjectRepository, hgncRepository, uniprotRepository);
    }
}
