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
import com.biopatternsg.domain.port.out.external_repositories.NodeNormalizationRepository;
import com.biopatternsg.infrastructure.adapters.mappers.NodeNormalizationMapper;
import com.biopatternsg.infrastructure.clients.external_clients.NodeNormalizationHttpClient;
import com.biopatternsg.infrastructure.clients.model.node_normalization.NormalizedNodeDTO;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.util.Map;
import java.util.Optional;

@Slf4j
@ApplicationScoped
public class NodeNormalizationAdapter implements NodeNormalizationRepository {

    private final NodeNormalizationHttpClient httpClient;

    @Inject
    public NodeNormalizationAdapter(@RestClient NodeNormalizationHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    @Override
    public Optional<NormalizedNodeResult> findNormalizedNode(String curie) {
        if (curie == null || curie.isBlank()) {
            return Optional.empty();
        }
        try {
            Map<String, NormalizedNodeDTO> response = httpClient.getNormalizedNodes(curie);
            NormalizedNodeDTO nodeDto = extractEntry(response, curie);
            return NodeNormalizationMapper.toDomain(nodeDto);
        } catch (Exception e) {
            log.warn("Failed to normalize node for CURIE '{}': {}", sanitizeForLog(curie), e.getMessage());
            return Optional.empty();
        }
    }

    private NormalizedNodeDTO extractEntry(Map<String, NormalizedNodeDTO> response, String curie) {
        if (response == null || response.isEmpty()) {
            return null;
        }
        if (response.containsKey(curie)) {
            return response.get(curie);
        }
        return response.entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getKey().equalsIgnoreCase(curie))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private String sanitizeForLog(String value) {
        return value.replace('\r', '_').replace('\n', '_');
    }
}
