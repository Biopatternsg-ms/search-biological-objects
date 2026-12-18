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
import com.biopatternsg.domain.models.external_entities.NameResolutionResult;
import com.biopatternsg.domain.models.external_entities.NormalizedNodeResult;
import com.biopatternsg.domain.port.out.external_repositories.NameResolutionRepository;
import com.biopatternsg.domain.port.out.repositories.BiologicalObjectRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Optional;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
class NameResolutionFallbackResolver {

    private static final String HGNC_CURIE_PREFIX = "HGNC:";
    private static final String UNIPROT_CURIE_PREFIX = ExternalBiologicalObjectEnricher.UNIPROT_CURIE_PREFIX;

    private final NameResolutionRepository nameResolutionRepository;
    private final BiologicalObjectRepository biologicalObjectRepository;
    private final ExternalBiologicalObjectEnricher enricher;

    Optional<BiologicalObject> resolve(String symbol) {
        Optional<NameResolutionResult> lookupResult = nameResolutionRepository.lookupBySymbol(symbol);
        if (lookupResult.isEmpty()) {
            return Optional.empty();
        }
        return buildFromNameResolution(symbol, lookupResult.get());
    }

    private Optional<BiologicalObject> buildFromNameResolution(
            String symbol, NameResolutionResult nameResolution) {
        String curie = nameResolution.curie();
        if (curie == null || curie.isBlank()) {
            return Optional.empty();
        }
        List<String> identifiers = enricher.findNormalizedNode(curie)
                .map(NormalizedNodeResult::identifiers)
                .orElse(List.of());

        String hgncId = extractHgncId(identifiers);
        String uniprotId = extractUniprotId(identifiers);

        BiologicalObject biologicalObject = findLocalMatch(hgncId, uniprotId)
                .or(() -> tryComplementaryEnrichment(hgncId, uniprotId))
                .orElseGet(() -> buildBaselineObject(symbol, nameResolution));

        biologicalObject.addSynonyms(nameResolution.synonyms());
        biologicalObject.addIdentifiers(identifiers);
        return Optional.of(biologicalObject);
    }

    private Optional<BiologicalObject> findLocalMatch(String hgncId, String uniprotId) {
        if (hgncId != null && !hgncId.isBlank()) {
            BiologicalObject byHgnc = biologicalObjectRepository.findByHgncId(hgncId);
            if (byHgnc != null) {
                return Optional.of(byHgnc);
            }
        }
        if (uniprotId != null && !uniprotId.isBlank()) {
            BiologicalObject byUniprot = biologicalObjectRepository.findByUniprotId(uniprotId);
            if (byUniprot != null) {
                return Optional.of(byUniprot);
            }
        }
        return Optional.empty();
    }

    private Optional<BiologicalObject> tryComplementaryEnrichment(String hgncId, String uniprotId) {
        try {
            return enricher.enrichFromDiscoveredIds(hgncId, uniprotId);
        } catch (Exception e) {
            log.warn("Complementary enrichment failed for hgncId='{}', uniprotId='{}': {}",
                    hgncId, uniprotId, e.getMessage());
            return Optional.empty();
        }
    }

    private BiologicalObject buildBaselineObject(String inputSymbol, NameResolutionResult nameResolution) {
        String resolvedSymbol = (inputSymbol != null && !inputSymbol.isBlank())
                ? inputSymbol
                : nameResolution.label();
        return BiologicalObject.builder()
                .symbol(resolvedSymbol)
                .name(nameResolution.label())
                .build();
    }

    private String extractHgncId(List<String> identifiers) {
        return identifiers.stream()
                .filter(id -> id.startsWith(HGNC_CURIE_PREFIX))
                .findFirst()
                .orElse(null);
    }

    private String extractUniprotId(List<String> identifiers) {
        return identifiers.stream()
                .filter(id -> id.startsWith(UNIPROT_CURIE_PREFIX))
                .map(id -> id.substring(UNIPROT_CURIE_PREFIX.length()))
                .filter(id -> !id.isBlank())
                .findFirst()
                .orElse(null);
    }
}
