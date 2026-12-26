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

import com.biopatternsg.application.services.OntologiesService;
import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.domain.models.GeneOntology;
import com.biopatternsg.domain.port.out.external_repositories.OntologiesRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
@ApplicationScoped
public class OntologiesServiceImpl implements OntologiesService {

    private final OntologiesRepository ontologiesRepository;

    @Override
    public void buildGeneOntologyTree(GeneOntology geneOntology) {
        if (geneOntology != null) {
            ontologiesRepository.buildGeneOntologyTree(geneOntology);
        }
    }

    @Override
    public void buildMeshOntologyTree(BiologicalObject biologicalObject) {
        if (biologicalObject == null) {
            return;
        }
        if (hasMeshId(biologicalObject)) {
            log.debug("Skipping MeSH ontology tree build for biological object '{}': meshId '{}' already present",
                    biologicalObject.getId(), biologicalObject.getMeshId());
            return;
        }
        ontologiesRepository.buildMeshOntologyTree(biologicalObject);
    }

    private boolean hasMeshId(BiologicalObject biologicalObject) {
        return biologicalObject.getMeshId() != null && !biologicalObject.getMeshId().isBlank();
    }
}
