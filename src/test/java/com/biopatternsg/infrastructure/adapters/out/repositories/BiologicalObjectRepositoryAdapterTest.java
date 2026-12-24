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
package com.biopatternsg.infrastructure.adapters.out.repositories;

import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.infrastructure.mongo_db.collections.BiologicalObjectCollection;
import com.biopatternsg.infrastructure.mongo_db.repositories.BiologicalObjectRepositoryDB;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BiologicalObjectRepositoryAdapterTest {

    @Mock
    private BiologicalObjectRepositoryDB biologicalObjectRepositoryDB;

    @InjectMocks
    private BiologicalObjectRepositoryAdapter adapter;

    @Test
    @DisplayName("findBySynonymIgnoreCase should return empty list when synonym is null or blank")
    void findBySynonymIgnoreCaseShouldReturnEmptyOnNullOrBlank() {
        assertTrue(adapter.findBySynonymIgnoreCase(null).isEmpty());
        assertTrue(adapter.findBySynonymIgnoreCase("   ").isEmpty());
        verifyNoInteractions(biologicalObjectRepositoryDB);
    }

    @Test
    @DisplayName("findBySynonymIgnoreCase should delegate to repository DB and map collections with biotypes")
    void findBySynonymIgnoreCaseShouldDelegateAndMap() {
        BiologicalObjectCollection entity = BiologicalObjectCollection.builder()
                .symbol("CHOLESTEROL")
                .name("Cholesterol")
                .synonyms(Set.of("cholesterol"))
                .biotypes(List.of("LIGAND"))
                .build();
        entity.id = new ObjectId();

        when(biologicalObjectRepositoryDB.findBySynonymIgnoreCase("CHOLESTEROL")).thenReturn(List.of(entity));

        List<BiologicalObject> result = adapter.findBySynonymIgnoreCase("CHOLESTEROL");

        assertEquals(1, result.size());
        assertEquals(entity.id.toHexString(), result.get(0).getId());
        assertEquals(List.of("LIGAND"), result.get(0).getBiotypes());
        verify(biologicalObjectRepositoryDB).findBySynonymIgnoreCase("CHOLESTEROL");
    }

    @Test
    @DisplayName("BiologicalObjectRepositoryDB.findBySynonymIgnoreCase should query exact equality with case-insensitive collation")
    @SuppressWarnings("unchecked")
    void repositoryDbShouldUseExactMatchWithCaseInsensitiveCollation() {
        BiologicalObjectRepositoryDB spyDb = spy(new BiologicalObjectRepositoryDB());
        MongoCollection<BiologicalObjectCollection> collection = mock(MongoCollection.class);
        FindIterable<BiologicalObjectCollection> findIterable = mock(FindIterable.class);
        String input = " IL-1(BETA)+ ";

        doReturn(collection).when(spyDb).mongoCollection();
        when(collection.find(eq(Filters.eq("synonyms", "IL-1(BETA)+")))).thenReturn(findIterable);
        when(findIterable.collation(BiologicalObjectRepositoryDB.CASE_INSENSITIVE_COLLATION)).thenReturn(findIterable);
        when(findIterable.into(any())).thenReturn(new ArrayList<>());

        List<BiologicalObjectCollection> result = spyDb.findBySynonymIgnoreCase(input);

        assertTrue(result.isEmpty());
        verify(collection).find(Filters.eq("synonyms", "IL-1(BETA)+"));
        verify(findIterable).collation(BiologicalObjectRepositoryDB.CASE_INSENSITIVE_COLLATION);
    }
}
