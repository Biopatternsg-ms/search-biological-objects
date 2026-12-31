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
package com.biopatternsg.infrastructure.adapters.out.external_repositories;

import com.biopatternsg.domain.models.PaginatedResult;
import com.biopatternsg.domain.models.PipelineSynonym;
import com.biopatternsg.infrastructure.dtos.PaginatedResultDTO;
import com.biopatternsg.infrastructure.dtos.PipelineSynonymDTO;
import com.biopatternsg.infrastructure.internal_services.QueryKnowledgeBaseService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KnowledgeBaseServiceAdapterTest {

    @Mock
    private QueryKnowledgeBaseService queryKnowledgeBaseService;

    @InjectMocks
    private KnowledgeBaseServiceAdapter adapter;

    @Test
    @DisplayName("Should map PaginatedResultDTO to domain PaginatedResult<PipelineSynonym>")
    void shouldMapPaginatedSynonymsToDomain() {
        PaginatedResultDTO<PipelineSynonymDTO> dto = new PaginatedResultDTO<>(
                List.of(
                        new PipelineSynonymDTO("CYP7A1", List.of("CYP7A1", "CP7A")),
                        new PipelineSynonymDTO("TP53", List.of("P53"))
                ),
                2L,
                1,
                0,
                20
        );
        when(queryKnowledgeBaseService.getSynonyms("pipe-42", 0, 20)).thenReturn(dto);

        PaginatedResult<PipelineSynonym> result = adapter.getSynonyms("pipe-42", 0, 20);

        assertEquals(2, result.items().size());
        assertEquals("CYP7A1", result.items().get(0).name());
        assertEquals(List.of("CYP7A1", "CP7A"), result.items().get(0).synonyms());
        assertEquals("TP53", result.items().get(1).name());
        assertEquals(2L, result.totalItems());
        assertEquals(1, result.totalPages());
        assertEquals(0, result.currentPage());
        assertEquals(20, result.size());
        verify(queryKnowledgeBaseService).getSynonyms("pipe-42", 0, 20);
    }

    @Test
    @DisplayName("Should return empty PaginatedResult safely when wrapper returns null or null items")
    void shouldHandleNullResponseAndNullItemsSafely() {
        when(queryKnowledgeBaseService.getSynonyms("pipe-null", 1, 10)).thenReturn(null);
        when(queryKnowledgeBaseService.getSynonyms("pipe-empty", 2, 15))
                .thenReturn(new PaginatedResultDTO<>(null, 0L, 0, 2, 15));

        PaginatedResult<PipelineSynonym> nullResult = adapter.getSynonyms("pipe-null", 1, 10);
        PaginatedResult<PipelineSynonym> emptyItemsResult = adapter.getSynonyms("pipe-empty", 2, 15);

        assertTrue(nullResult.items().isEmpty());
        assertEquals(0L, nullResult.totalItems());
        assertEquals(1, nullResult.currentPage());
        assertEquals(10, nullResult.size());

        assertTrue(emptyItemsResult.items().isEmpty());
        assertEquals(2, emptyItemsResult.currentPage());
        assertEquals(15, emptyItemsResult.size());
    }
}
