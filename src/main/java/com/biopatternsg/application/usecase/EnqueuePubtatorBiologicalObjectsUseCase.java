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

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.port.in.EnqueuePubtatorBiologicalObjects;
import com.biopatternsg.domain.port.out.messaging.PubtatorObjectQueuePublisher;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class EnqueuePubtatorBiologicalObjectsUseCase implements EnqueuePubtatorBiologicalObjects {

    private final PubtatorObjectQueuePublisher pubtatorObjectQueuePublisher;

    @Override
    public int execute(List<PubtatorBiologicalObject> pubtatorObjects) {
        if (pubtatorObjects == null || pubtatorObjects.isEmpty()) {
            return 0;
        }
        int enqueued = 0;
        int skipped = 0;
        int failed = 0;

        for (PubtatorBiologicalObject item : pubtatorObjects) {
            if (isInvalidItem(item)) {
                log.warn("Skipping PubTator biological object with null or blank name");
                skipped++;
                continue;
            }
            if (publishSafely(item)) {
                enqueued++;
            } else {
                failed++;
            }
        }

        log.info(
                "PubTator biological objects enqueue summary: received={}, enqueued={}, skipped={}, failed={}",
                pubtatorObjects.size(),
                enqueued,
                skipped,
                failed
        );
        return enqueued;
    }

    private boolean isInvalidItem(PubtatorBiologicalObject item) {
        return item == null || item.name() == null || item.name().isBlank();
    }

    private boolean publishSafely(PubtatorBiologicalObject item) {
        try {
            pubtatorObjectQueuePublisher.publish(item);
            return true;
        } catch (Exception e) {
            log.error("Failed to enqueue PubTator biological object '{}'", item.name(), e);
            return false;
        }
    }
}
