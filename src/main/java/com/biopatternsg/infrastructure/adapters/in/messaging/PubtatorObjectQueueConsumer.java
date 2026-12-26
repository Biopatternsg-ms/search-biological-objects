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
package com.biopatternsg.infrastructure.adapters.in.messaging;

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.port.in.ProcessPubtatorBiologicalObject;
import com.biopatternsg.infrastructure.adapters.dtos.PubtatorObjectMessage;
import com.biopatternsg.infrastructure.adapters.mappers.PubtatorMessageMapper;
import io.smallrye.common.annotation.Blocking;
import io.vertx.core.json.JsonObject;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.reactive.messaging.Incoming;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class PubtatorObjectQueueConsumer {

    private final ProcessPubtatorBiologicalObject processPubtatorBiologicalObject;

    @Incoming("pubtator-objects-in")
    @Blocking
    @ActivateRequestContext
    public void consume(JsonObject payload) {
        if (payload == null) {
            log.warn("Received null payload from pubtator-objects-in queue; skipping");
            return;
        }
        try {
            PubtatorObjectMessage message = payload.mapTo(PubtatorObjectMessage.class);
            if (isInvalidMessage(message)) {
                log.warn("Skipping PubTator queue message with null or blank name");
                return;
            }
            PubtatorBiologicalObject domainObject = PubtatorMessageMapper.toDomain(message);
            processPubtatorBiologicalObject.execute(domainObject);
        } catch (Exception e) {
            log.error("Failed to consume PubTator biological object message: {}", payload, e);
        }
    }

    private boolean isInvalidMessage(PubtatorObjectMessage message) {
        return message == null || message.name() == null || message.name().isBlank();
    }
}
