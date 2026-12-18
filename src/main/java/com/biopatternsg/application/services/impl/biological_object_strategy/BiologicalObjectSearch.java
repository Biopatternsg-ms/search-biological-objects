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

import com.biopatternsg.application.services.BiologicalObjectSearchService;
import com.biopatternsg.domain.exceptions.ApiException;
import com.biopatternsg.domain.exceptions.GeneralError;
import com.biopatternsg.domain.models.BiologicalObject;
import com.biopatternsg.domain.models.pipeline_config.BiologicalObjectConfig;
import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class BiologicalObjectSearch implements BiologicalObjectSearchService {

    private final List<BiologicalObjectChainHandler> handlers;

    public BiologicalObjectSearch(@All List<BiologicalObjectChainHandler> handlers) {
        this.handlers = handlers.stream()
                .sorted(Comparator.comparingInt(BiologicalObjectChainHandler::order))
                .toList();
    }

    @Override
    public BiologicalObject findByTypeAndValue(String type, String value) {
        if (type == null) {
            throw new ApiException(GeneralError.BAD_REQUEST, 400, "Biological object type must not be null");
        }
        BiologicalObjectEnum lookupType = BiologicalObjectEnum.getValue(type)
                .orElseThrow(() -> new ApiException(
                        GeneralError.BAD_REQUEST, 400, "Unsupported biological object type: " + type));
        BiologicalObjectConfig config = toConfig(lookupType, value);
        return executeChain(config, BiologicalObjectSearchScope.LOCAL_ONLY).orElse(null);
    }

    @Override
    public BiologicalObject request(BiologicalObjectConfig biologicalObjectConfig) {
        if (biologicalObjectConfig == null) {
            throw new ApiException(GeneralError.BAD_REQUEST, 400, "Biological object config must not be null");
        }
        return executeChain(biologicalObjectConfig, BiologicalObjectSearchScope.ALL)
                .orElseGet(() -> buildFallback(biologicalObjectConfig));
    }

    private Optional<BiologicalObject> executeChain(
            BiologicalObjectConfig config, BiologicalObjectSearchScope scope) {
        return handlers.stream()
                .filter(handler -> handler.supports(scope))
                .map(handler -> handler.handle(config))
                .flatMap(Optional::stream)
                .findFirst();
    }

    private BiologicalObjectConfig toConfig(BiologicalObjectEnum lookupType, String value) {
        return switch (lookupType) {
            case LOCAL_UNIPROT_ID, UNIPROT_ID -> BiologicalObjectConfig.builder().uniprotId(value).build();
            case LOCAL_HGNC_ID, HGNC_ID -> BiologicalObjectConfig.builder().hgncId(value).build();
            case LOCAL_SYMBOL, SYMBOL -> BiologicalObjectConfig.builder().symbol(value).build();
        };
    }

    private BiologicalObject buildFallback(BiologicalObjectConfig config) {
        return BiologicalObject.builder()
                .symbol(config.getSymbol())
                .build();
    }
}
