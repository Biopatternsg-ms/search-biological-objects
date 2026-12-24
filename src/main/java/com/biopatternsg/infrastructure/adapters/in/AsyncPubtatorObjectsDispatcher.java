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
package com.biopatternsg.infrastructure.adapters.in;

import com.biopatternsg.domain.models.PubtatorBiologicalObject;
import com.biopatternsg.domain.port.in.UpsertPubtatorBiologicalObjects;
import com.biopatternsg.infrastructure.session.SessionUtil;
import io.quarkus.arc.Arc;
import io.quarkus.arc.ManagedContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Dispatches PubTator biological object upserts asynchronously while propagating
 * the caller's CDI request context and session headers.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class AsyncPubtatorObjectsDispatcher {

    private final UpsertPubtatorBiologicalObjects upsertPubtatorBiologicalObjects;
    private final SessionUtil sessionUtil;

    public void dispatch(List<PubtatorBiologicalObject> pubtatorObjects) {
        if (pubtatorObjects == null || pubtatorObjects.isEmpty()) {
            return;
        }
        MultivaluedMap<String, String> contextToPropagate = copySessionContext();
        CompletableFuture.runAsync(() -> executeWithRequestContext(pubtatorObjects, contextToPropagate));
    }

    private MultivaluedMap<String, String> copySessionContext() {
        if (sessionUtil.getContext() == null) {
            return null;
        }
        return new MultivaluedHashMap<>(sessionUtil.getContext());
    }

    void executeWithRequestContext(
            List<PubtatorBiologicalObject> pubtatorObjects,
            MultivaluedMap<String, String> contextToPropagate
    ) {
        ManagedContext requestContext = Arc.container().requestContext();
        boolean newlyActivated = false;
        if (!requestContext.isActive()) {
            requestContext.activate();
            newlyActivated = true;
        }
        try {
            if (contextToPropagate != null) {
                sessionUtil.setContext(contextToPropagate);
            }
            upsertPubtatorBiologicalObjects.execute(pubtatorObjects);
        } catch (Exception e) {
            log.error("Error processing PubTator biological objects batch", e);
        } finally {
            if (newlyActivated) {
                requestContext.terminate();
            }
        }
    }
}
