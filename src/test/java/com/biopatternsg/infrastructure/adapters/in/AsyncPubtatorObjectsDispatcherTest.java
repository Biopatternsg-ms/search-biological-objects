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
import io.quarkus.arc.ArcContainer;
import io.quarkus.arc.ManagedContext;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AsyncPubtatorObjectsDispatcherTest {

    @Mock
    private UpsertPubtatorBiologicalObjects upsertPubtatorBiologicalObjects;

    @Mock
    private SessionUtil sessionUtil;

    @InjectMocks
    private AsyncPubtatorObjectsDispatcher dispatcher;

    @Test
    @DisplayName("dispatch should short-circuit without spawning work when list is null or empty")
    void dispatchShouldShortCircuitOnNullOrEmpty() {
        dispatcher.dispatch(null);
        dispatcher.dispatch(List.of());

        verifyNoInteractions(sessionUtil, upsertPubtatorBiologicalObjects);
    }

    @Test
    @DisplayName("executeWithRequestContext should activate ManagedContext, restore SessionUtil, invoke port, and terminate")
    void executeWithRequestContextShouldPropagateContextAndTerminate() {
        List<PubtatorBiologicalObject> items = List.of(
                new PubtatorBiologicalObject("CHOLESTEROL", List.of("LIGAND"), List.of("CHOLESTEROL"))
        );
        MultivaluedMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putSingle("Authorization", "Bearer token");

        ArcContainer container = mock(ArcContainer.class);
        ManagedContext requestContext = mock(ManagedContext.class);
        when(container.requestContext()).thenReturn(requestContext);
        when(requestContext.isActive()).thenReturn(false);

        try (MockedStatic<Arc> arcMock = mockStatic(Arc.class)) {
            arcMock.when(Arc::container).thenReturn(container);

            dispatcher.executeWithRequestContext(items, headers);

            verify(requestContext).activate();
            verify(sessionUtil).setContext(headers);
            verify(upsertPubtatorBiologicalObjects).execute(items);
            verify(requestContext).terminate();
        }
    }

    @Test
    @DisplayName("executeWithRequestContext should catch uncaught errors and still terminate ManagedContext")
    void executeWithRequestContextShouldTerminateOnException() {
        List<PubtatorBiologicalObject> items = List.of(
                new PubtatorBiologicalObject("CYP11A1", List.of("PROTEIN"), List.of("CYP11A1"))
        );

        ArcContainer container = mock(ArcContainer.class);
        ManagedContext requestContext = mock(ManagedContext.class);
        when(container.requestContext()).thenReturn(requestContext);
        when(requestContext.isActive()).thenReturn(false);
        doThrow(new RuntimeException("boom")).when(upsertPubtatorBiologicalObjects).execute(items);

        try (MockedStatic<Arc> arcMock = mockStatic(Arc.class)) {
            arcMock.when(Arc::container).thenReturn(container);

            dispatcher.executeWithRequestContext(items, null);

            verify(requestContext).activate();
            verify(upsertPubtatorBiologicalObjects).execute(items);
            verify(requestContext).terminate();
        }
    }
}
