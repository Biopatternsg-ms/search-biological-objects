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

import com.biopatternsg.domain.models.external_entities.NormalizedNodeResult;
import com.biopatternsg.infrastructure.clients.external_clients.NodeNormalizationHttpClient;
import com.biopatternsg.infrastructure.clients.model.node_normalization.EquivalentIdentifierDTO;
import com.biopatternsg.infrastructure.clients.model.node_normalization.NormalizedNodeDTO;
import com.biopatternsg.infrastructure.clients.model.node_normalization.NormalizedNodeIdDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NodeNormalizationAdapterTest {

    @Mock
    private NodeNormalizationHttpClient httpClient;

    private NodeNormalizationAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new NodeNormalizationAdapter(httpClient);
    }

    @Test
    void findNormalizedNode_shouldDeduplicateAndFilterBlankIdentifiers() {
        NormalizedNodeDTO dto = new NormalizedNodeDTO(
                new NormalizedNodeIdDTO("NCBIGene:1581", "CYP7A1"),
                Arrays.asList(
                        new EquivalentIdentifierDTO("NCBIGene:1581", "CYP7A1"),
                        new EquivalentIdentifierDTO("HGNC:2651", "CYP7A1"),
                        new EquivalentIdentifierDTO("HGNC:2651", "CYP7A1"),
                        new EquivalentIdentifierDTO("   ", "blank"),
                        null,
                        new EquivalentIdentifierDTO("UniProtKB:P22680", "CP7A1_HUMAN")
                )
        );
        when(httpClient.getNormalizedNodes("HGNC:2651")).thenReturn(Map.of("HGNC:2651", dto));

        Optional<NormalizedNodeResult> result = adapter.findNormalizedNode("HGNC:2651");

        assertTrue(result.isPresent());
        assertEquals("NCBIGene:1581", result.get().canonicalId());
        assertEquals("CYP7A1", result.get().label());
        assertEquals(List.of("NCBIGene:1581", "HGNC:2651", "UniProtKB:P22680"), result.get().identifiers());
    }

    @Test
    void findNormalizedNode_shouldReturnEmptyWhenCurieEntryIsNull() {
        Map<String, NormalizedNodeDTO> response = new HashMap<>();
        response.put("HGNC:9999999", null);
        when(httpClient.getNormalizedNodes("HGNC:9999999")).thenReturn(response);

        Optional<NormalizedNodeResult> result = adapter.findNormalizedNode("HGNC:9999999");

        assertTrue(result.isEmpty());
    }

    @Test
    void findNormalizedNode_shouldReturnEmptyWhenCurieIsBlank() {
        assertTrue(adapter.findNormalizedNode(null).isEmpty());
        assertTrue(adapter.findNormalizedNode("   ").isEmpty());
        verifyNoInteractions(httpClient);
    }

    @Test
    void findNormalizedNode_shouldReturnEmptyOnHttpClientFailure() {
        when(httpClient.getNormalizedNodes("HGNC:2651")).thenThrow(new RuntimeException("SRI unavailable"));

        Optional<NormalizedNodeResult> result = adapter.findNormalizedNode("HGNC:2651");

        assertTrue(result.isEmpty());
    }
}
