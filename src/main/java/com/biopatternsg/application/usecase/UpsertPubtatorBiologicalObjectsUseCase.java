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
package com.biopatternsg.application.usecase;

import com.biopatternsg.application.services.PubtatorBiologicalObjectService;
import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.port.in.UpsertPubtatorBiologicalObjects;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class UpsertPubtatorBiologicalObjectsUseCase implements UpsertPubtatorBiologicalObjects {

    private final PubtatorBiologicalObjectService pubtatorBiologicalObjectService;

    @Override
    public void execute(List<PubtatorBiologicalObject> pubtatorObjects) {
        if (pubtatorObjects == null || pubtatorObjects.isEmpty()) {
            return;
        }
        pubtatorBiologicalObjectService.upsertAll(pubtatorObjects);
    }
}
