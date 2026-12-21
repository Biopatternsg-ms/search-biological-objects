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
import com.biopatternsg.domain.models.GeneOntology;
import com.biopatternsg.domain.models.external_entities.HGNCResponse;
import com.biopatternsg.domain.models.external_entities.NormalizedNodeResult;
import com.biopatternsg.domain.models.external_entities.UniprotResponse;
import com.biopatternsg.domain.port.out.external_repositories.HGNCRepository;
import com.biopatternsg.domain.port.out.external_repositories.NodeNormalizationRepository;
import com.biopatternsg.domain.port.out.external_repositories.UniprotRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
class ExternalBiologicalObjectEnricher {

    static final String UNIPROT_CURIE_PREFIX = "UniProtKB:";

    private final HGNCRepository hgncRepository;
    private final UniprotRepository uniprotRepository;
    private final NodeNormalizationRepository nodeNormalizationRepository;

    BiologicalObject buildFromHgnc(HGNCResponse hgncResponse) {
        BiologicalObject biologicalObject = formatHgncInformation(hgncResponse);
        addUniprotInformation(biologicalObject, biologicalObject.getUniprotId());
        enrichWithNodeNormalization(biologicalObject);
        return biologicalObject;
    }

    BiologicalObject buildFromUniprot(UniprotResponse uniprotResponse, String uniprotId) {
        BiologicalObject biologicalObject = formatUniprotInformation(uniprotResponse);
        addHgncInformation(biologicalObject, uniprotId);
        enrichWithNodeNormalization(biologicalObject);
        return biologicalObject;
    }

    Optional<NormalizedNodeResult> findNormalizedNode(String curie) {
        if (curie == null || curie.isBlank()) {
            return Optional.empty();
        }
        return nodeNormalizationRepository.findNormalizedNode(curie);
    }

    Optional<BiologicalObject> enrichFromDiscoveredIds(String hgncId, String uniprotId) {
        BiologicalObject biologicalObject = resolveFromHgncId(hgncId);
        String resolvedUniprotId = resolveEffectiveUniprotId(biologicalObject, uniprotId);
        if (biologicalObject != null) {
            addUniprotInformation(biologicalObject, resolvedUniprotId);
            return Optional.of(biologicalObject);
        }
        return resolveFromUniprotId(resolvedUniprotId);
    }

    private BiologicalObject resolveFromHgncId(String hgncId) {
        if (hgncId == null || hgncId.isBlank()) {
            return null;
        }
        HGNCResponse hgncResponse = hgncRepository.findHgncIdInformation(hgncId);
        return hgncResponse != null ? formatHgncInformation(hgncResponse) : null;
    }

    private Optional<BiologicalObject> resolveFromUniprotId(String uniprotId) {
        if (uniprotId == null || uniprotId.isBlank()) {
            return Optional.empty();
        }
        UniprotResponse uniprotResponse = uniprotRepository.findInfo(uniprotId);
        if (uniprotResponse == null) {
            return Optional.empty();
        }
        return Optional.of(formatUniprotInformation(uniprotResponse));
    }

    private String resolveEffectiveUniprotId(BiologicalObject biologicalObject, String discoveredUniprotId) {
        if (discoveredUniprotId != null && !discoveredUniprotId.isBlank()) {
            return discoveredUniprotId;
        }
        return biologicalObject != null ? biologicalObject.getUniprotId() : null;
    }

    private void enrichWithNodeNormalization(BiologicalObject biologicalObject) {
        String curie = selectNormalizationCurie(biologicalObject);
        if (curie == null) {
            return;
        }
        nodeNormalizationRepository.findNormalizedNode(curie)
                .map(NormalizedNodeResult::identifiers)
                .ifPresent(biologicalObject::addIdentifiers);
    }

    private String selectNormalizationCurie(BiologicalObject biologicalObject) {
        if (biologicalObject.getHgncId() != null && !biologicalObject.getHgncId().isBlank()) {
            return biologicalObject.getHgncId();
        }
        String uniprotId = biologicalObject.getUniprotId();
        if (uniprotId != null && !uniprotId.isBlank()) {
            return uniprotId.startsWith(UNIPROT_CURIE_PREFIX) ? uniprotId : UNIPROT_CURIE_PREFIX + uniprotId;
        }
        return null;
    }

    private BiologicalObject formatHgncInformation(HGNCResponse hgncResponse) {
        return BiologicalObject.builder()
                .hgncId(hgncResponse.getId())
                .symbol(hgncResponse.getSymbol())
                .name(hgncResponse.getName())
                .locusType(hgncResponse.getLocusType())
                .ensemblGeneId(hgncResponse.getEnsemblGeneId())
                .synonyms(hgncResponse.getSynonyms())
                .uniprotId(hgncResponse.getUniprotId())
                .geneFamilies(hgncResponse.getGeneFamilies())
                .prevSymbol(hgncResponse.getPrevSymbol())
                .build();
    }

    private BiologicalObject formatUniprotInformation(UniprotResponse uniprotResponse) {
        return BiologicalObject.builder()
                .symbol(uniprotResponse.getSymbol())
                .name(uniprotResponse.getName())
                .uniprotId(uniprotResponse.getId())
                .synonyms(uniprotResponse.getSynonyms())
                .geneOntology(buildGeneOntology(uniprotResponse))
                .build();
    }

    private void addUniprotInformation(BiologicalObject biologicalObject, String uniprotId) {
        if (uniprotId == null || uniprotId.isBlank()) {
            return;
        }
        UniprotResponse uniprotResponse = uniprotRepository.findInfo(uniprotId);
        if (uniprotResponse != null) {
            if (uniprotResponse.getSynonyms() != null) {
                biologicalObject.addSynonyms(uniprotResponse.getSynonyms());
            }
            biologicalObject.setGeneOntology(buildGeneOntology(uniprotResponse));
        }
    }

    private void addHgncInformation(BiologicalObject biologicalObject, String uniprotId) {
        HGNCResponse hgncResponse = hgncRepository.findUniprotIdInformation(uniprotId);
        if (hgncResponse != null) {
            biologicalObject.setHgncId(hgncResponse.getId());
            biologicalObject.setLocusType(hgncResponse.getLocusType());
            biologicalObject.setEnsemblGeneId(hgncResponse.getEnsemblGeneId());
            biologicalObject.setPrevSymbol(hgncResponse.getPrevSymbol());
            biologicalObject.setGeneFamilies(hgncResponse.getGeneFamilies());
            biologicalObject.addSynonyms(hgncResponse.getSynonyms());
        }
    }

    private GeneOntology buildGeneOntology(UniprotResponse uniprotResponse) {
        GeneOntology ontology = new GeneOntology();
        ontology.setBiologicalProcess(uniprotResponse.getGoBp());
        ontology.setMolecularFunction(uniprotResponse.getGoMf());
        ontology.setCellularComponent(uniprotResponse.getGoCc());
        return ontology;
    }
}
