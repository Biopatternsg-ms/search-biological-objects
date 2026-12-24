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
package com.biopatternsg.domain.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@AllArgsConstructor
@Getter
@Setter
@Builder
@ToString
public class BiologicalObject {

    private String id;
    private String symbol;
    private String name;
    private String locusType;
    private String ensemblGeneId;
    private String hgncId;
    private String uniprotId;
    private String meshId;
    private Set<String> synonyms;
    private GeneOntology geneOntology;
    private List<String> geneFamilies;
    private List<String> tissues;
    private List<String> prevSymbol;
    private List<String> identifiers;
    private List<String> biotypes;
    private TranscriptionFactor transcriptionFactor;

    public Set<String> getSynonyms() {
        if (this.synonyms == null) {
            this.synonyms = new HashSet<>();
        } else if (!(this.synonyms instanceof HashSet)) {
            this.synonyms = new HashSet<>(this.synonyms);
        }
        if (this.symbol != null && !this.symbol.trim().isEmpty()) {
            this.synonyms.add(this.symbol);
        }
        if (this.name != null && !this.name.trim().isEmpty() && !this.synonyms.contains(this.name)) {
            this.synonyms.add(this.name);
        }
        return Set.copyOf(this.synonyms);
    }

    public boolean addSynonyms(Collection<String> newSynonyms) {
        if (newSynonyms == null || newSynonyms.isEmpty()) {
            return false;
        }
        if (this.synonyms == null) {
            this.synonyms = new HashSet<>();
        } else if (!(this.synonyms instanceof HashSet)) {
            this.synonyms = new HashSet<>(this.synonyms);
        }
        boolean added = false;
        for (String newSynonym : newSynonyms) {
            if (newSynonym != null && !newSynonym.trim().isEmpty() && !containsIgnoreCase(newSynonym)) {
                this.synonyms.add(newSynonym);
                added = true;
            }
        }
        return added;
    }

    public void addIdentifiers(Collection<String> newIdentifiers) {
        if (newIdentifiers == null || newIdentifiers.isEmpty()) {
            return;
        }
        if (this.identifiers == null) {
            this.identifiers = new ArrayList<>();
        } else if (!(this.identifiers instanceof ArrayList)) {
            this.identifiers = new ArrayList<>(this.identifiers);
        }
        for (String identifier : newIdentifiers) {
            if (identifier != null && !identifier.isBlank() && !this.identifiers.contains(identifier)) {
                this.identifiers.add(identifier);
            }
        }
    }

    public boolean addBiotypes(Collection<String> newBiotypes) {
        if (newBiotypes == null || newBiotypes.isEmpty()) {
            return false;
        }
        if (this.biotypes == null) {
            this.biotypes = new ArrayList<>();
        } else if (!(this.biotypes instanceof ArrayList)) {
            this.biotypes = new ArrayList<>(this.biotypes);
        }
        boolean added = false;
        for (String biotype : newBiotypes) {
            if (biotype != null && !biotype.isBlank()) {
                String normalized = biotype.trim().toUpperCase(Locale.ROOT);
                if (!containsBiotypeIgnoreCase(normalized)) {
                    this.biotypes.add(normalized);
                    added = true;
                }
            }
        }
        return added;
    }

    private boolean containsBiotypeIgnoreCase(String normalizedBiotype) {
        return this.biotypes.stream().anyMatch(existing -> existing.equalsIgnoreCase(normalizedBiotype));
    }

    private boolean containsIgnoreCase(String newSynonym) {
        return this.synonyms.stream().anyMatch(existing -> existing.equalsIgnoreCase(newSynonym));
    }
}
