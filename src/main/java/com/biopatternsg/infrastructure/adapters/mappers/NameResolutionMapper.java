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

import com.biopatternsg.domain.models.external_entities.NameResolutionResult;
import com.biopatternsg.infrastructure.clients.model.name_resolution.NameResolutionItemDTO;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class NameResolutionMapper {

    private NameResolutionMapper() {
    }

    public static Optional<NameResolutionResult> toDomain(List<NameResolutionItemDTO> items) {
        if (items == null || items.isEmpty()) {
            return Optional.empty();
        }
        return items.stream()
                .filter(Objects::nonNull)
                .findFirst()
                .filter(item -> item.curie() != null && !item.curie().isBlank())
                .map(NameResolutionMapper::mapItem);
    }

    private static NameResolutionResult mapItem(NameResolutionItemDTO item) {
        Set<String> synonyms = extractSynonyms(item.synonyms());
        return new NameResolutionResult(item.curie().trim(), item.label(), synonyms);
    }

    private static Set<String> extractSynonyms(List<String> rawSynonyms) {
        if (rawSynonyms == null || rawSynonyms.isEmpty()) {
            return Set.of();
        }
        return rawSynonyms.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(synonym -> !synonym.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
