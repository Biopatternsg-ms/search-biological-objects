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
package com.biopatternsg.infrastructure.adapters.mappers;

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.infrastructure.adapters.dtos.PubtatorObjectMessage;

import java.util.List;

public final class PubtatorMessageMapper {

    private PubtatorMessageMapper() {
    }

    public static PubtatorObjectMessage toMessage(PubtatorBiologicalObject model) {
        if (model == null) {
            return null;
        }
        return new PubtatorObjectMessage(
                model.name(),
                model.biotypes() == null ? List.of() : model.biotypes(),
                model.synonyms() == null ? List.of() : model.synonyms()
        );
    }

    public static PubtatorBiologicalObject toDomain(PubtatorObjectMessage message) {
        if (message == null) {
            return null;
        }
        return new PubtatorBiologicalObject(
                message.name(),
                message.biotypes() == null ? List.of() : message.biotypes(),
                message.synonyms() == null ? List.of() : message.synonyms()
        );
    }
}
