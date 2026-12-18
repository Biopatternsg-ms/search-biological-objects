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
import com.biopatternsg.domain.models.external_entities.UniprotResponse;
import com.biopatternsg.domain.models.pipeline_config.BiologicalObjectConfig;
import com.biopatternsg.domain.port.out.external_repositories.UniprotRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class BiologicalObjectByUniprotId implements BiologicalObjectChainHandler {

    private static final int ORDER = 40;

    private final UniprotRepository uniprotRepository;
    private final ExternalBiologicalObjectEnricher enricher;

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public boolean supports(BiologicalObjectSearchScope scope) {
        return scope == BiologicalObjectSearchScope.ALL;
    }

    @Override
    public Optional<BiologicalObject> handle(BiologicalObjectConfig config) {
        String uniprotId = config.getUniprotId();
        if (uniprotId == null || uniprotId.isBlank()) {
            return Optional.empty();
        }
        try {
            UniprotResponse uniprotResponse = uniprotRepository.findInfo(uniprotId);
            if (uniprotResponse == null) {
                return Optional.empty();
            }
            return Optional.of(enricher.buildFromUniprot(uniprotResponse, uniprotId));
        } catch (Exception e) {
            log.error("Failed to resolve biological object by UniProt ID '{}': {}", uniprotId, e.getMessage(), e);
            return Optional.empty();
        }
    }
}
