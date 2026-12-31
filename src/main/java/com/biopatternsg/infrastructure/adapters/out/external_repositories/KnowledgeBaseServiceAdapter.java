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
import com.biopatternsg.domain.port.out.external_repositories.KnowledgeBaseServiceRepository;
import com.biopatternsg.infrastructure.dtos.PaginatedResultDTO;
import com.biopatternsg.infrastructure.dtos.PipelineSynonymDTO;
import com.biopatternsg.infrastructure.internal_services.QueryKnowledgeBaseService;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class KnowledgeBaseServiceAdapter implements KnowledgeBaseServiceRepository {

    private final QueryKnowledgeBaseService queryKnowledgeBaseService;

    @Override
    public PaginatedResult<PipelineSynonym> getSynonyms(String pipelineId, int page, int size) {
        PaginatedResultDTO<PipelineSynonymDTO> dto = queryKnowledgeBaseService.getSynonyms(pipelineId, page, size);
        if (dto == null) {
            return new PaginatedResult<>(List.of(), 0L, 0, page, size);
        }

        List<PipelineSynonym> items = dto.items() == null
                ? List.of()
                : dto.items().stream()
                        .map(this::toPipelineSynonym)
                        .toList();

        return new PaginatedResult<>(
                items,
                dto.totalItems(),
                dto.totalPages(),
                dto.currentPage(),
                dto.size()
        );
    }

    private PipelineSynonym toPipelineSynonym(PipelineSynonymDTO synonymDto) {
        return new PipelineSynonym(synonymDto.name(), synonymDto.synonyms());
    }
}
