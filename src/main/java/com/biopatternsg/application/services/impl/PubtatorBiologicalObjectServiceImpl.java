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
    public void upsertAll(List<PubtatorBiologicalObject> pubtatorObjects) {
        if (pubtatorObjects == null || pubtatorObjects.isEmpty()) {
            return;
        }
        BatchMetrics metrics = new BatchMetrics(pubtatorObjects.size());
        log.info("Starting PubTator biological objects upsert batch: received={}", metrics.received);

        for (PubtatorBiologicalObject item : pubtatorObjects) {
            if (isInvalidItem(item)) {
                log.warn("Skipping PubTator biological object with null or blank name");
                metrics.skipped++;
                continue;
            }
            processItemSafely(item, metrics);
        }

        log.info(
                "Completed PubTator biological objects upsert batch: received={}, created={}, updated={}, skipped={}, failed={}",
                metrics.received,
                metrics.created,
                metrics.updated,
                metrics.skipped,
                metrics.failed
        );
    }

    private boolean isInvalidItem(PubtatorBiologicalObject item) {
        return item == null || item.name() == null || item.name().isBlank();
    }

    private void processItemSafely(PubtatorBiologicalObject item, BatchMetrics metrics) {
        try {
            processItem(item, metrics);
        } catch (Exception e) {
            log.error("Failed to process PubTator biological object '{}'", item.name(), e);
            metrics.failed++;
        }
    }

    private void processItem(PubtatorBiologicalObject item, BatchMetrics metrics) {
        List<BiologicalObject> matches = biologicalObjectRepository.findBySynonymIgnoreCase(item.name());
        if (matches != null && !matches.isEmpty()) {
            updateLocalMatches(matches, item);
            metrics.updated++;
            return;
        }
        resolveAndPersist(item, metrics);
    }

    private void updateLocalMatches(List<BiologicalObject> matches, PubtatorBiologicalObject item) {
        for (BiologicalObject matched : matches) {
            mergePubtatorMetadata(matched, item);
            biologicalObjectRepository.update(matched);
        }
    }

    private void resolveAndPersist(PubtatorBiologicalObject item, BatchMetrics metrics) {
        BiologicalObjectConfig config = BiologicalObjectConfig.builder()
                .symbol(item.name())
                .build();
        BiologicalObject resolved = biologicalObjectSearchService.request(config);
        if (resolved == null) {
            log.warn("Biological object search returned null for PubTator entity '{}'", item.name());
            metrics.skipped++;
            return;
        }
        mergePubtatorMetadata(resolved, item);
        if (resolved.getId() != null) {
            biologicalObjectRepository.update(resolved);
            metrics.updated++;
            return;
        }
        BiologicalObject saved = biologicalObjectRepository.save(resolved);
        metrics.created++;
        triggerOntologies(saved);
    }

    private void mergePubtatorMetadata(BiologicalObject target, PubtatorBiologicalObject item) {
        target.addSynonyms(List.of(item.name()));
        target.addSynonyms(item.synonyms());
        target.addBiotypes(item.biotypes());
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

    private static final class BatchMetrics {
        private final int received;
        private int created;
        private int updated;
        private int skipped;
        private int failed;

        private BatchMetrics(int received) {
            this.received = received;
        }
    }
}
