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
import com.biopatternsg.domain.models.pipeline_config.BiologicalObjectConfig;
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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BiologicalObjectHandlersTest {

    @Mock
    private BiologicalObjectRepository biologicalObjectRepository;

    @Mock
    private HGNCRepository hgncRepository;

    @Mock
    private UniprotRepository uniprotRepository;

    @Mock
    private NodeNormalizationRepository nodeNormalizationRepository;

    @Mock
    private NameResolutionRepository nameResolutionRepository;

    private BiologicalObjectByLocalUniprotId localUniprotHandler;
    private BiologicalObjectByLocalHgncId localHgncHandler;
    private BiologicalObjectByLocalSymbol localSymbolHandler;
    private BiologicalObjectByUniprotId externalUniprotHandler;
    private BiologicalObjectByHgncId externalHgncHandler;
    private BiologicalObjectBySymbol externalSymbolHandler;

    @BeforeEach
    void setUp() {
        ExternalBiologicalObjectEnricher enricher =
                new ExternalBiologicalObjectEnricher(hgncRepository, uniprotRepository, nodeNormalizationRepository);
        NameResolutionFallbackResolver fallbackResolver =
                new NameResolutionFallbackResolver(nameResolutionRepository, biologicalObjectRepository, enricher);
        localUniprotHandler = new BiologicalObjectByLocalUniprotId(biologicalObjectRepository);
        localHgncHandler = new BiologicalObjectByLocalHgncId(biologicalObjectRepository);
        localSymbolHandler = new BiologicalObjectByLocalSymbol(biologicalObjectRepository);
        externalUniprotHandler = new BiologicalObjectByUniprotId(uniprotRepository, enricher);
        externalHgncHandler = new BiologicalObjectByHgncId(hgncRepository, enricher);
        externalSymbolHandler = new BiologicalObjectBySymbol(hgncRepository, enricher, fallbackResolver);
    }

    @Test
    void handlers_shouldDeclareExpectedOrderAndScopeSupport() {
        assertEquals(10, localUniprotHandler.order());
        assertEquals(20, localHgncHandler.order());
        assertEquals(30, localSymbolHandler.order());
        assertEquals(40, externalUniprotHandler.order());
        assertEquals(50, externalHgncHandler.order());
        assertEquals(60, externalSymbolHandler.order());

        assertTrue(localUniprotHandler.supports(BiologicalObjectSearchScope.LOCAL_ONLY));
        assertTrue(localHgncHandler.supports(BiologicalObjectSearchScope.LOCAL_ONLY));
        assertTrue(localSymbolHandler.supports(BiologicalObjectSearchScope.LOCAL_ONLY));

        assertFalse(externalUniprotHandler.supports(BiologicalObjectSearchScope.LOCAL_ONLY));
        assertFalse(externalHgncHandler.supports(BiologicalObjectSearchScope.LOCAL_ONLY));
        assertFalse(externalSymbolHandler.supports(BiologicalObjectSearchScope.LOCAL_ONLY));

        assertTrue(externalUniprotHandler.supports(BiologicalObjectSearchScope.ALL));
        assertTrue(externalHgncHandler.supports(BiologicalObjectSearchScope.ALL));
        assertTrue(externalSymbolHandler.supports(BiologicalObjectSearchScope.ALL));
    }

    @Test
    void handlers_shouldSkipBlankIdentifiersWithoutCallingRepositories() {
        BiologicalObjectConfig blankConfig = BiologicalObjectConfig.builder()
                .uniprotId("   ")
                .hgncId("")
                .symbol("  ")
                .build();

        assertTrue(localUniprotHandler.handle(blankConfig).isEmpty());
        assertTrue(localHgncHandler.handle(blankConfig).isEmpty());
        assertTrue(localSymbolHandler.handle(blankConfig).isEmpty());
        assertTrue(externalUniprotHandler.handle(blankConfig).isEmpty());
        assertTrue(externalHgncHandler.handle(blankConfig).isEmpty());
        assertTrue(externalSymbolHandler.handle(blankConfig).isEmpty());

        verifyNoInteractions(biologicalObjectRepository, hgncRepository, uniprotRepository);
    }

    @Test
    void externalHandlers_shouldReturnEmptyWhenRepositoriesReturnNull() {
        BiologicalObjectConfig config = BiologicalObjectConfig.builder()
                .uniprotId("P04637")
                .hgncId("HGNC:11998")
                .symbol("TP53")
                .build();

        when(uniprotRepository.findInfo("P04637")).thenReturn(null);
        when(hgncRepository.findHgncIdInformation("HGNC:11998")).thenReturn(null);
        when(hgncRepository.findSymbolInformation("TP53")).thenReturn(null);

        assertTrue(externalUniprotHandler.handle(config).isEmpty());
        assertTrue(externalHgncHandler.handle(config).isEmpty());
        assertTrue(externalSymbolHandler.handle(config).isEmpty());
    }

    @Test
    void externalHandlers_shouldReturnEmptyOnRepositoryExceptions() {
        BiologicalObjectConfig config = BiologicalObjectConfig.builder()
                .uniprotId("P04637")
                .hgncId("HGNC:11998")
                .symbol("TP53")
                .build();

        when(uniprotRepository.findInfo("P04637")).thenThrow(new RuntimeException("UniProt timeout"));
        when(hgncRepository.findHgncIdInformation("HGNC:11998")).thenThrow(new RuntimeException("HGNC timeout"));
        when(hgncRepository.findSymbolInformation("TP53")).thenThrow(new RuntimeException("HGNC 500"));

        Optional<BiologicalObject> uniprotResult = externalUniprotHandler.handle(config);
        Optional<BiologicalObject> hgncResult = externalHgncHandler.handle(config);
        Optional<BiologicalObject> symbolResult = externalSymbolHandler.handle(config);

        assertTrue(uniprotResult.isEmpty());
        assertTrue(hgncResult.isEmpty());
        assertTrue(symbolResult.isEmpty());
    }
}
