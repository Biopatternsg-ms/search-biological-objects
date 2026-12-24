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
package com.biopatternsg.application.services.impl;

import com.biopatternsg.application.services.BiologicalObjectSearchService;
import com.biopatternsg.application.services.OntologiesService;
import com.biopatternsg.application.services.PubtatorBiologicalObjectService;
import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.models.pipeline_config.BiologicalObjectConfig;
import com.biopatternsg.domain.port.out.repositories.BiologicalObjectRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class PubtatorBiologicalObjectServiceImpl implements PubtatorBiologicalObjectService {

    private final BiologicalObjectRepository biologicalObjectRepository;
    private final BiologicalObjectSearchService biologicalObjectSearchService;
    private final OntologiesService ontologiesService;

    @Override
    public void upsert(PubtatorBiologicalObject pubtatorObject) {
        if (isInvalidItem(pubtatorObject)) {
            log.warn("Skipping PubTator biological object with null or blank name");
            return;
        }
        List<BiologicalObject> matches = biologicalObjectRepository.findBySynonymIgnoreCase(pubtatorObject.name());
        if (matches != null && !matches.isEmpty()) {
            int updatedCount = updateLocalMatches(matches, pubtatorObject);
            if (updatedCount > 0) {
                log.info("Updated {} local biological object(s) matched by synonym '{}'", updatedCount, pubtatorObject.name());
            } else {
                log.debug("No new synonyms or biotypes to update for '{}' ({} match(es))", pubtatorObject.name(), matches.size());
            }
            return;
        }
        resolveAndPersist(pubtatorObject);
    }

    private boolean isInvalidItem(PubtatorBiologicalObject item) {
        return item == null || item.name() == null || item.name().isBlank();
    }

    private int updateLocalMatches(List<BiologicalObject> matches, PubtatorBiologicalObject item) {
        int updatedCount = 0;
        for (BiologicalObject matched : matches) {
            if (mergePubtatorMetadata(matched, item)) {
                biologicalObjectRepository.update(matched);
                updatedCount++;
            }
        }
        return updatedCount;
    }

    private void resolveAndPersist(PubtatorBiologicalObject item) {
        BiologicalObjectConfig config = BiologicalObjectConfig.builder()
                .symbol(item.name())
                .build();
        BiologicalObject resolved = biologicalObjectSearchService.request(config);
        if (resolved == null) {
            log.warn("Biological object search returned null for PubTator entity '{}'", item.name());
            return;
        }
        mergePubtatorMetadata(resolved, item);
        if (resolved.getId() != null) {
            biologicalObjectRepository.update(resolved);
            log.info("Updated existing biological object '{}' resolved from PubTator entity '{}'", resolved.getId(), item.name());
            return;
        }
        BiologicalObject saved = biologicalObjectRepository.save(resolved);
        log.info("Created new biological object '{}' from PubTator entity '{}'", saved != null ? saved.getId() : null, item.name());
        triggerOntologies(saved);
    }

    private boolean mergePubtatorMetadata(BiologicalObject target, PubtatorBiologicalObject item) {
        boolean nameAdded = target.addSynonyms(List.of(item.name()));
        boolean synonymsAdded = target.addSynonyms(item.synonyms());
        boolean biotypesAdded = target.addBiotypes(item.biotypes());
        return nameAdded || synonymsAdded || biotypesAdded;
    }

    private void triggerOntologies(BiologicalObject saved) {
        if (saved == null) {
            return;
        }
        triggerGeneOntologyTree(saved);
        triggerMeshOntologyTree(saved);
    }

    private void triggerGeneOntologyTree(BiologicalObject saved) {
        try {
            ontologiesService.buildGeneOntologyTree(saved.getGeneOntology());
        } catch (Exception e) {
            log.error("Failed to build Gene Ontology tree for biological object '{}'", saved.getId(), e);
        }
    }

    private void triggerMeshOntologyTree(BiologicalObject saved) {
        try {
            ontologiesService.buildMeshOntologyTree(saved);
        } catch (Exception e) {
            log.error("Failed to build MeSH ontology tree for biological object '{}'", saved.getId(), e);
        }
    }
}
