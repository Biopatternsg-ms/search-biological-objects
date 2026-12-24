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
package com.biopatternsg.infrastructure.mongo_db.repositories;

import com.biopatternsg.infrastructure.mongo_db.collections.BiologicalObjectCollection;
import com.mongodb.client.model.Collation;
import com.mongodb.client.model.CollationStrength;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.quarkus.mongodb.panache.PanacheMongoRepository;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@ApplicationScoped
public class BiologicalObjectRepositoryDB implements PanacheMongoRepository<BiologicalObjectCollection> {

    public static final String SYNONYMS_CI_INDEX_NAME = "idx_synonyms_ci";
    public static final Collation CASE_INSENSITIVE_COLLATION = Collation.builder()
            .locale("en")
            .collationStrength(CollationStrength.SECONDARY)
            .build();

    void onStart(@Observes StartupEvent event) {
        ensureSynonymIndex();
    }

    public void ensureSynonymIndex() {
        try {
            mongoCollection().createIndex(
                    Indexes.ascending("synonyms"),
                    new IndexOptions()
                            .name(SYNONYMS_CI_INDEX_NAME)
                            .collation(CASE_INSENSITIVE_COLLATION)
            );
            log.info("Ensured case-insensitive MongoDB index '{}' on biologicalObjects.synonyms", SYNONYMS_CI_INDEX_NAME);
        } catch (Exception e) {
            log.warn("Could not ensure MongoDB index '{}': {}", SYNONYMS_CI_INDEX_NAME, e.getMessage());
        }
    }

    public BiologicalObjectCollection findByUniprotId(String uniprotId){
        return find("{'uniprotId': ?1}", uniprotId).firstResult();
    }

    public BiologicalObjectCollection findByHgncId(String hgncId){
        return find("{'hgncId': ?1}", hgncId).firstResult();
    }

    public BiologicalObjectCollection findBySymbol(String symbol){
        return find("{'symbol': ?1}", symbol).firstResult();
    }

    public List<BiologicalObjectCollection> findBySynonymIgnoreCase(String synonym) {
        return mongoCollection()
                .find(Filters.eq("synonyms", synonym.trim()))
                .collation(CASE_INSENSITIVE_COLLATION)
                .into(new ArrayList<>());
    }

}
