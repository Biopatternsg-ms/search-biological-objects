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
import com.biopatternsg.domain.port.out.external_repositories.NameResolutionRepository;
import com.biopatternsg.infrastructure.adapters.mappers.NameResolutionMapper;
import com.biopatternsg.infrastructure.clients.external_clients.NameResolutionHttpClient;
import com.biopatternsg.infrastructure.clients.model.name_resolution.NameResolutionItemDTO;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.util.List;
import java.util.Optional;

@Slf4j
@ApplicationScoped
public class NameResolutionAdapter implements NameResolutionRepository {

    private static final int DEFAULT_LIMIT = 1;

    private final NameResolutionHttpClient httpClient;

    @Inject
    public NameResolutionAdapter(@RestClient NameResolutionHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    @Override
    public Optional<NameResolutionResult> lookupBySymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return Optional.empty();
        }
        try {
            List<NameResolutionItemDTO> items = httpClient.lookup(symbol, DEFAULT_LIMIT);
            return NameResolutionMapper.toDomain(items);
        } catch (Exception e) {
            log.warn("Failed to resolve name for symbol '{}': {}", sanitizeForLog(symbol), e.getMessage());
            return Optional.empty();
        }
    }

    private String sanitizeForLog(String value) {
        return value.replace('\r', '_').replace('\n', '_');
    }
}
