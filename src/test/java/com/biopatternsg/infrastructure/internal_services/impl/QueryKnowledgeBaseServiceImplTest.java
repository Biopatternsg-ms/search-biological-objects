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
package com.biopatternsg.infrastructure.internal_services.impl;

import com.biopatternsg.infrastructure.clients.internal_clients.KnowledgeBaseServiceHttpClient;
import com.biopatternsg.infrastructure.dtos.PaginatedResultDTO;
import com.biopatternsg.infrastructure.dtos.PipelineSynonymDTO;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QueryKnowledgeBaseServiceImplTest {

    @Mock
    private KnowledgeBaseServiceHttpClient knowledgeBaseServiceHttpClient;

    @InjectMocks
    private QueryKnowledgeBaseServiceImpl queryKnowledgeBaseService;

    @Test
    @DisplayName("Should delegate getSynonyms call to KnowledgeBaseServiceHttpClient")
    void shouldDelegateGetSynonymsToHttpClient() {
        PaginatedResultDTO<PipelineSynonymDTO> expected = new PaginatedResultDTO<>(
                List.of(new PipelineSynonymDTO("CYP7A1", List.of("CYP7A1", "CP7A"))),
                1L,
                1,
                0,
                20
        );
        when(knowledgeBaseServiceHttpClient.getSynonyms("pipe-1", 0, 20)).thenReturn(expected);

        PaginatedResultDTO<PipelineSynonymDTO> actual = queryKnowledgeBaseService.getSynonyms("pipe-1", 0, 20);

        assertSame(expected, actual);
        verify(knowledgeBaseServiceHttpClient).getSynonyms("pipe-1", 0, 20);
    }

    @Test
    @DisplayName("KnowledgeBaseServiceHttpClient should declare knowledge-base-service-api configKey and /knowledge-base/synonyms/{pipelineId} path")
    void shouldDeclareExpectedRestClientAnnotations() throws NoSuchMethodException {
        RegisterRestClient registerRestClient = KnowledgeBaseServiceHttpClient.class.getAnnotation(RegisterRestClient.class);
        assertNotNull(registerRestClient);
        assertEquals("knowledge-base-service-api", registerRestClient.configKey());

        Method method = KnowledgeBaseServiceHttpClient.class.getMethod("getSynonyms", String.class, int.class, int.class);
        assertNotNull(method.getAnnotation(GET.class));
        Path path = method.getAnnotation(Path.class);
        assertNotNull(path);
        assertEquals("/knowledge-base/synonyms/{pipelineId}", path.value());
    }
}
