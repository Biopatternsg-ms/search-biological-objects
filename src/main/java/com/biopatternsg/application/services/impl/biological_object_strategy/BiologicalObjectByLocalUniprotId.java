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
import com.biopatternsg.domain.models.pipeline_config.BiologicalObjectConfig;
import com.biopatternsg.domain.port.out.repositories.BiologicalObjectRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class BiologicalObjectByLocalUniprotId implements BiologicalObjectChainHandler {

    private static final int ORDER = 10;

    private final BiologicalObjectRepository biologicalObjectRepository;

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public boolean supports(BiologicalObjectSearchScope scope) {
        return scope == BiologicalObjectSearchScope.ALL || scope == BiologicalObjectSearchScope.LOCAL_ONLY;
    }

    @Override
    public Optional<BiologicalObject> handle(BiologicalObjectConfig config) {
        String uniprotId = config.getUniprotId();
        if (uniprotId == null || uniprotId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(biologicalObjectRepository.findByUniprotId(uniprotId));
    }
}
