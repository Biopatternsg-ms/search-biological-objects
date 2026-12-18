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

import com.biopatternsg.domain.exceptions.ApiException;
import com.biopatternsg.domain.exceptions.GeneralError;
import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.domain.models.external_entities.HGNCResponse;
import com.biopatternsg.domain.models.external_entities.UniprotResponse;
import com.biopatternsg.domain.models.pipeline_config.BiologicalObjectConfig;
import com.biopatternsg.domain.port.out.external_repositories.HGNCRepository;
import com.biopatternsg.domain.port.out.external_repositories.NameResolutionRepository;
import com.biopatternsg.domain.port.out.external_repositories.NodeNormalizationRepository;
import com.biopatternsg.domain.port.out.external_repositories.UniprotRepository;
import com.biopatternsg.domain.port.out.repositories.BiologicalObjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BiologicalObjectSearchTest {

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

    private BiologicalObjectSearch biologicalObjectSearch;

    @BeforeEach
    void setUp() {
        ExternalBiologicalObjectEnricher enricher =
                new ExternalBiologicalObjectEnricher(hgncRepository, uniprotRepository, nodeNormalizationRepository);
        NameResolutionFallbackResolver fallbackResolver =
                new NameResolutionFallbackResolver(nameResolutionRepository, biologicalObjectRepository, enricher);
        // Intentionally pass handlers out of order to verify constructor sorting by order()
        List<BiologicalObjectChainHandler> unorderedHandlers = List.of(
                new BiologicalObjectBySymbol(hgncRepository, enricher, fallbackResolver),
                new BiologicalObjectByLocalSymbol(biologicalObjectRepository),
                new BiologicalObjectByHgncId(hgncRepository, enricher),
                new BiologicalObjectByLocalUniprotId(biologicalObjectRepository),
                new BiologicalObjectByUniprotId(uniprotRepository, enricher),
                new BiologicalObjectByLocalHgncId(biologicalObjectRepository)
        );
        biologicalObjectSearch = new BiologicalObjectSearch(unorderedHandlers);
    }

    @Test
    void request_shouldExecuteHandlersInStrictPriorityOrderAndReturnFallbackOnMiss() {
        BiologicalObjectConfig config = BiologicalObjectConfig.builder()
                .uniprotId("P04637")
                .hgncId("HGNC:11998")
                .symbol("TP53")
                .build();

        BiologicalObject result = biologicalObjectSearch.request(config);

        assertNotNull(result);
        assertEquals("TP53", result.getSymbol());
        assertNull(result.getHgncId());
        assertNull(result.getUniprotId());

        InOrder order = inOrder(biologicalObjectRepository, uniprotRepository, hgncRepository);
        order.verify(biologicalObjectRepository).findByUniprotId("P04637");
        order.verify(biologicalObjectRepository).findByHgncId("HGNC:11998");
        order.verify(biologicalObjectRepository).findBySymbol("TP53");
        order.verify(uniprotRepository).findInfo("P04637");
        order.verify(hgncRepository).findHgncIdInformation("HGNC:11998");
        order.verify(hgncRepository).findSymbolInformation("TP53");
    }

    @Test
    void request_shouldShortCircuitOnFirstLocalMatchWithoutCallingExternalSources() {
        BiologicalObject expected = BiologicalObject.builder()
                .uniprotId("P04637")
                .symbol("TP53")
                .build();
        when(biologicalObjectRepository.findByUniprotId("P04637")).thenReturn(expected);

        BiologicalObjectConfig config = BiologicalObjectConfig.builder()
                .uniprotId("P04637")
                .hgncId("HGNC:11998")
                .symbol("TP53")
                .build();

        BiologicalObject result = biologicalObjectSearch.request(config);

        assertEquals(expected, result);
        verify(biologicalObjectRepository).findByUniprotId("P04637");
        verifyNoInteractions(uniprotRepository, hgncRepository);
    }

    @Test
    void request_shouldFallbackToExternalSourcesWhenLocalMisses() {
        UniprotResponse uniprotResponse = UniprotResponse.builder()
                .id("P04637")
                .symbol("TP53")
                .name("Cellular tumor antigen p53")
                .synonyms(Set.of("p53"))
                .build();
        HGNCResponse hgncResponse = HGNCResponse.builder()
                .id("HGNC:11998")
                .symbol("TP53")
                .geneFamilies(List.of("Tumor suppressor"))
                .build();
        when(uniprotRepository.findInfo("P04637")).thenReturn(uniprotResponse);
        when(hgncRepository.findUniprotIdInformation("P04637")).thenReturn(hgncResponse);

        BiologicalObjectConfig config = BiologicalObjectConfig.builder()
                .uniprotId("P04637")
                .hgncId("HGNC:11998")
                .symbol("TP53")
                .build();

        BiologicalObject result = biologicalObjectSearch.request(config);

        assertNotNull(result);
        assertEquals("P04637", result.getUniprotId());
        assertEquals("HGNC:11998", result.getHgncId());
        assertEquals(List.of("Tumor suppressor"), result.getGeneFamilies());
    }

    @Test
    void request_shouldThrowBadRequestWhenConfigIsNull() {
        ApiException exception = assertThrows(ApiException.class, () -> biologicalObjectSearch.request(null));
        assertEquals(GeneralError.BAD_REQUEST, exception.getGeneralError());
        assertEquals(400, exception.getCustomCode());
        verifyNoInteractions(biologicalObjectRepository, uniprotRepository, hgncRepository);
    }

    @ParameterizedTest
    @CsvSource({
            "local_uniprot, P04637",
            "uniprot, P04637"
    })
    void findByTypeAndValue_uniprotTypes_shouldQueryOnlyLocalRepository(String type, String value) {
        BiologicalObject expected = BiologicalObject.builder().uniprotId(value).symbol("TP53").build();
        when(biologicalObjectRepository.findByUniprotId(value)).thenReturn(expected);

        BiologicalObject result = biologicalObjectSearch.findByTypeAndValue(type, value);

        assertEquals(expected, result);
        verify(biologicalObjectRepository).findByUniprotId(value);
        verifyNoInteractions(hgncRepository, uniprotRepository);
    }

    @ParameterizedTest
    @CsvSource({
            "local_hgnc, HGNC:11998",
            "hgnc, HGNC:11998"
    })
    void findByTypeAndValue_hgncTypes_shouldQueryOnlyLocalRepository(String type, String value) {
        BiologicalObject expected = BiologicalObject.builder().hgncId(value).symbol("TP53").build();
        when(biologicalObjectRepository.findByHgncId(value)).thenReturn(expected);

        BiologicalObject result = biologicalObjectSearch.findByTypeAndValue(type, value);

        assertEquals(expected, result);
        verify(biologicalObjectRepository).findByHgncId(value);
        verifyNoInteractions(hgncRepository, uniprotRepository);
    }

    @ParameterizedTest
    @CsvSource({
            "local_symbol, TP53",
            "symbol, TP53"
    })
    void findByTypeAndValue_symbolTypes_shouldQueryOnlyLocalRepository(String type, String value) {
        BiologicalObject expected = BiologicalObject.builder().symbol(value).build();
        when(biologicalObjectRepository.findBySymbol(value)).thenReturn(expected);

        BiologicalObject result = biologicalObjectSearch.findByTypeAndValue(type, value);

        assertEquals(expected, result);
        verify(biologicalObjectRepository).findBySymbol(value);
        verifyNoInteractions(hgncRepository, uniprotRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"local_uniprot", "local_hgnc", "local_symbol", "uniprot", "hgnc", "symbol"})
    void findByTypeAndValue_shouldReturnNullWithoutFallbackOrExternalCallsOnMiss(String type) {
        BiologicalObject result = biologicalObjectSearch.findByTypeAndValue(type, "UNKNOWN");

        assertNull(result);
        verifyNoInteractions(hgncRepository, uniprotRepository, nodeNormalizationRepository, nameResolutionRepository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "invalid", "user_uniprot", "user_hgnc", "user_symbol"})
    void findByTypeAndValue_shouldThrowBadRequestForInvalidOrLegacyTypes(String invalidType) {
        ApiException exception = assertThrows(
                ApiException.class,
                () -> biologicalObjectSearch.findByTypeAndValue(invalidType, "TP53")
        );
        assertEquals(GeneralError.BAD_REQUEST, exception.getGeneralError());
        assertEquals(400, exception.getCustomCode());
        verifyNoInteractions(biologicalObjectRepository, hgncRepository, uniprotRepository);
    }
}
