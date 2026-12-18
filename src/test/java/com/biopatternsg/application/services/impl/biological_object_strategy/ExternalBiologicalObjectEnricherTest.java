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
import com.biopatternsg.domain.models.external_entities.NormalizedNodeResult;
import com.biopatternsg.domain.models.external_entities.UniprotResponse;
import com.biopatternsg.domain.port.out.external_repositories.HGNCRepository;
import com.biopatternsg.domain.port.out.external_repositories.NodeNormalizationRepository;
import com.biopatternsg.domain.port.out.external_repositories.UniprotRepository;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExternalBiologicalObjectEnricherTest {

    @Mock
    private HGNCRepository hgncRepository;

    @Mock
    private UniprotRepository uniprotRepository;

    @Mock
    private NodeNormalizationRepository nodeNormalizationRepository;

    private ExternalBiologicalObjectEnricher enricher;

    @BeforeEach
    void setUp() {
        enricher = new ExternalBiologicalObjectEnricher(hgncRepository, uniprotRepository, nodeNormalizationRepository);
    }

    @Test
    void buildFromHgnc_shouldPopulateFieldsAndEnrichWithUniprot() {
        HGNCResponse hgncResponse = HGNCResponse.builder()
                .id("HGNC:11998")
                .symbol("TP53")
                .name("tumor protein p53")
                .locusType("gene with protein product")
                .ensemblGeneId("ENSG00000141510")
                .uniprotId("P04637")
                .synonyms(Set.of("P53"))
                .geneFamilies(List.of("Tumor suppressor"))
                .prevSymbol(List.of("TRP53"))
                .build();
        UniprotResponse uniprotResponse = UniprotResponse.builder()
                .id("P04637")
                .synonyms(Set.of("LFS1"))
                .goBp(List.of("GO:0006915"))
                .goMf(List.of("GO:0003677"))
                .goCc(List.of("GO:0005634"))
                .build();
        when(uniprotRepository.findInfo("P04637")).thenReturn(uniprotResponse);

        BiologicalObject result = enricher.buildFromHgnc(hgncResponse);

        assertEquals("HGNC:11998", result.getHgncId());
        assertEquals("TP53", result.getSymbol());
        assertEquals("P04637", result.getUniprotId());
        assertEquals(List.of("Tumor suppressor"), result.getGeneFamilies());
        assertTrue(result.getSynonyms().contains("LFS1"));
        assertNotNull(result.getGeneOntology());
        assertEquals(List.of("GO:0006915"), result.getGeneOntology().getBiologicalProcess());
        assertEquals(List.of("GO:0003677"), result.getGeneOntology().getMolecularFunction());
        assertEquals(List.of("GO:0005634"), result.getGeneOntology().getCellularComponent());
    }

    @Test
    void buildFromHgnc_shouldSkipUniprotLookupWhenUniprotIdIsBlank() {
        HGNCResponse hgncResponse = HGNCResponse.builder()
                .id("HGNC:11998")
                .symbol("TP53")
                .uniprotId("   ")
                .build();

        BiologicalObject result = enricher.buildFromHgnc(hgncResponse);

        assertEquals("HGNC:11998", result.getHgncId());
        assertNull(result.getGeneOntology());
        verifyNoInteractions(uniprotRepository);
    }

    @Test
    void buildFromHgnc_shouldHandleNullUniprotResponseGracefully() {
        HGNCResponse hgncResponse = HGNCResponse.builder()
                .id("HGNC:11998")
                .symbol("TP53")
                .uniprotId("P04637")
                .build();
        when(uniprotRepository.findInfo("P04637")).thenReturn(null);

        BiologicalObject result = enricher.buildFromHgnc(hgncResponse);

        assertEquals("HGNC:11998", result.getHgncId());
        assertNull(result.getGeneOntology());
    }

    @Test
    void buildFromUniprot_shouldPopulateGeneFamiliesAndHgncMetadata() {
        UniprotResponse uniprotResponse = UniprotResponse.builder()
                .id("P04637")
                .symbol("TP53")
                .name("Cellular tumor antigen p53")
                .synonyms(Set.of("P53"))
                .goBp(List.of("GO:0006915"))
                .goMf(List.of("GO:0003677"))
                .goCc(List.of("GO:0005634"))
                .build();
        HGNCResponse hgncResponse = HGNCResponse.builder()
                .id("HGNC:11998")
                .locusType("gene with protein product")
                .ensemblGeneId("ENSG00000141510")
                .prevSymbol(List.of("TRP53"))
                .geneFamilies(List.of("Tumor suppressor", "Transcription factors"))
                .synonyms(Set.of("BCC7"))
                .build();
        when(hgncRepository.findUniprotIdInformation("P04637")).thenReturn(hgncResponse);

        BiologicalObject result = enricher.buildFromUniprot(uniprotResponse, "P04637");

        assertEquals("P04637", result.getUniprotId());
        assertEquals("HGNC:11998", result.getHgncId());
        assertEquals("gene with protein product", result.getLocusType());
        assertEquals("ENSG00000141510", result.getEnsemblGeneId());
        assertEquals(List.of("TRP53"), result.getPrevSymbol());
        assertEquals(List.of("Tumor suppressor", "Transcription factors"), result.getGeneFamilies());
        assertTrue(result.getSynonyms().contains("BCC7"));
        assertNotNull(result.getGeneOntology());
        assertEquals(List.of("GO:0006915"), result.getGeneOntology().getBiologicalProcess());
    }

    @Test
    void buildFromUniprot_shouldHandleNullHgncResponseGracefully() {
        UniprotResponse uniprotResponse = UniprotResponse.builder()
                .id("P04637")
                .symbol("TP53")
                .name("Cellular tumor antigen p53")
                .build();
        when(hgncRepository.findUniprotIdInformation("P04637")).thenReturn(null);

        BiologicalObject result = enricher.buildFromUniprot(uniprotResponse, "P04637");

        assertEquals("P04637", result.getUniprotId());
        assertNull(result.getHgncId());
        assertNull(result.getGeneFamilies());
    }

    @Test
    void buildFromHgnc_shouldQueryNodeNormalizationDirectlyWithHgncId() {
        HGNCResponse hgncResponse = HGNCResponse.builder()
                .id("HGNC:2651")
                .symbol("CYP7A1")
                .uniprotId("P22680")
                .build();
        List<String> normalizedIds = List.of("NCBIGene:1581", "HGNC:2651", "UniProtKB:P22680");
        when(nodeNormalizationRepository.findNormalizedNode("HGNC:2651"))
                .thenReturn(Optional.of(new NormalizedNodeResult("NCBIGene:1581", "CYP7A1", normalizedIds)));

        BiologicalObject result = enricher.buildFromHgnc(hgncResponse);

        assertEquals(normalizedIds, result.getIdentifiers());
        verify(nodeNormalizationRepository).findNormalizedNode("HGNC:2651");
    }

    @Test
    void buildFromUniprot_shouldPrefixUniprotIdWhenHgncIdIsAbsent() {
        UniprotResponse uniprotResponse = UniprotResponse.builder()
                .id("P22680")
                .symbol("CYP7A1")
                .name("Cytochrome P450 7A1")
                .build();
        List<String> normalizedIds = List.of("NCBIGene:1581", "UniProtKB:P22680");
        when(hgncRepository.findUniprotIdInformation("P22680")).thenReturn(null);
        when(nodeNormalizationRepository.findNormalizedNode("UniProtKB:P22680"))
                .thenReturn(Optional.of(new NormalizedNodeResult("NCBIGene:1581", "CYP7A1", normalizedIds)));

        BiologicalObject result = enricher.buildFromUniprot(uniprotResponse, "P22680");

        assertEquals(normalizedIds, result.getIdentifiers());
        verify(nodeNormalizationRepository).findNormalizedNode("UniProtKB:P22680");
    }
}
