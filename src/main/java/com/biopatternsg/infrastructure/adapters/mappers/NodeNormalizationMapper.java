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
package com.biopatternsg.infrastructure.adapters.mappers;

import com.biopatternsg.domain.models.external_entities.NormalizedNodeResult;
import com.biopatternsg.infrastructure.clients.model.node_normalization.EquivalentIdentifierDTO;
import com.biopatternsg.infrastructure.clients.model.node_normalization.NormalizedNodeDTO;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class NodeNormalizationMapper {

    private NodeNormalizationMapper() {
    }

    public static Optional<NormalizedNodeResult> toDomain(NormalizedNodeDTO dto) {
        if (dto == null) {
            return Optional.empty();
        }
        List<String> identifiers = extractIdentifiers(dto.equivalentIdentifiers());
        if (identifiers.isEmpty()) {
            return Optional.empty();
        }
        String canonicalId = dto.id() != null ? dto.id().identifier() : null;
        String label = dto.id() != null ? dto.id().label() : null;
        return Optional.of(new NormalizedNodeResult(canonicalId, label, identifiers));
    }

    private static List<String> extractIdentifiers(List<EquivalentIdentifierDTO> equivalentIdentifiers) {
        if (equivalentIdentifiers == null || equivalentIdentifiers.isEmpty()) {
            return List.of();
        }
        return equivalentIdentifiers.stream()
                .filter(Objects::nonNull)
                .map(EquivalentIdentifierDTO::identifier)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .distinct()
                .toList();
    }
}
