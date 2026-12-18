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
import com.biopatternsg.domain.models.external_entities.UniprotResponse;
import com.biopatternsg.domain.port.out.external_repositories.HGNCRepository;
import com.biopatternsg.domain.port.out.external_repositories.UniprotRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

@ApplicationScoped
@RequiredArgsConstructor
class ExternalBiologicalObjectEnricher {

    private final HGNCRepository hgncRepository;
    private final UniprotRepository uniprotRepository;

    BiologicalObject buildFromHgnc(HGNCResponse hgncResponse) {
        BiologicalObject biologicalObject = formatHgncInformation(hgncResponse);
        addUniprotInformation(biologicalObject, biologicalObject.getUniprotId());
        return biologicalObject;
    }

    BiologicalObject buildFromUniprot(UniprotResponse uniprotResponse, String uniprotId) {
        BiologicalObject biologicalObject = formatUniprotInformation(uniprotResponse);
        addHgncInformation(biologicalObject, uniprotId);
        return biologicalObject;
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
