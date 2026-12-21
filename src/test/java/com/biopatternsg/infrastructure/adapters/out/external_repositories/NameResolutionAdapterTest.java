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
package com.biopatternsg.infrastructure.adapters.out.external_repositories;

import com.biopatternsg.domain.models.external_entities.NameResolutionResult;
import com.biopatternsg.infrastructure.clients.external_clients.NameResolutionHttpClient;
import com.biopatternsg.infrastructure.clients.model.name_resolution.NameResolutionItemDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NameResolutionAdapterTest {

    @Mock
    private NameResolutionHttpClient httpClient;

    private NameResolutionAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new NameResolutionAdapter(httpClient);
    }

    @Test
    void lookupBySymbol_shouldMapFirstItemAndFilterBlankSynonyms() {
        NameResolutionItemDTO item = new NameResolutionItemDTO(
                "NCBIGene:1581",
                "CYP7A1",
                Arrays.asList("CP7A", "  ", null, "CYP7A1")
        );
        when(httpClient.lookup("cholesterol 7-alpha-hydroxylase", 1)).thenReturn(List.of(item));

        Optional<NameResolutionResult> result = adapter.lookupBySymbol("cholesterol 7-alpha-hydroxylase");

        assertTrue(result.isPresent());
        assertEquals("NCBIGene:1581", result.get().curie());
        assertEquals("CYP7A1", result.get().label());
        assertEquals(Set.of("CP7A", "CYP7A1"), result.get().synonyms());
    }

    @Test
    void lookupBySymbol_shouldReturnEmptyWhenApiReturnsEmptyArray() {
        when(httpClient.lookup("UNKNOWN_GENE", 1)).thenReturn(List.of());

        assertTrue(adapter.lookupBySymbol("UNKNOWN_GENE").isEmpty());
    }

    @Test
    void lookupBySymbol_shouldReturnEmptyWhenSymbolIsBlank() {
        assertTrue(adapter.lookupBySymbol(null).isEmpty());
        assertTrue(adapter.lookupBySymbol("  ").isEmpty());
        verifyNoInteractions(httpClient);
    }

    @Test
    void lookupBySymbol_shouldReturnEmptyOnHttpClientFailure() {
        when(httpClient.lookup("CP7A", 1)).thenThrow(new RuntimeException("SRI Name Resolution timeout"));

        assertTrue(adapter.lookupBySymbol("CP7A").isEmpty());
    }
}
