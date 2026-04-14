/*******************************************************************************
 * Copyright (c) 2026 Obeo.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Obeo - initial API and implementation
 *******************************************************************************/
package org.eclipse.syson.services;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.eclipse.sirius.components.collaborative.api.IEditingContextEventProcessor;
import org.eclipse.sirius.components.collaborative.api.IEditingContextEventProcessorRegistry;
import org.eclipse.sirius.components.collaborative.representations.api.IRepresentationEventProcessorRegistry;
import org.eclipse.sirius.components.core.api.ErrorPayload;
import org.eclipse.sirius.web.application.undo.dto.UndoInput;
import org.eclipse.sirius.web.tests.services.api.IGivenInitialServerState;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import reactor.core.publisher.Mono;

/**
 * TODO
 *
 * @author gdaniel
 */
@Service
@Primary
public class GivenInitialSysONServerState implements IGivenInitialServerState {

    private final IEditingContextEventProcessorRegistry editingContextEventProcessorRegistry;

    private final IRepresentationEventProcessorRegistry representationEventProcessorRegistry;

    private final SysONEditingContextDispatcher dispatcher;

    public GivenInitialSysONServerState(IEditingContextEventProcessorRegistry editingContextEventProcessorRegistry, IRepresentationEventProcessorRegistry representationEventProcessorRegistry, SysONEditingContextDispatcher dispatcher) {
        this.editingContextEventProcessorRegistry = Objects.requireNonNull(editingContextEventProcessorRegistry);
        this.representationEventProcessorRegistry = Objects.requireNonNull(representationEventProcessorRegistry);
        this.dispatcher = Objects.requireNonNull(dispatcher);
    }

    @Override
    public void initialize() {
        List<String> editingContextIds = this.editingContextEventProcessorRegistry.getEditingContextEventProcessors().stream()
                .map(IEditingContextEventProcessor::getEditingContextId)
                .toList();
        System.out.println("Cached editing contexts: " + editingContextIds.size());
        for (String editingContextId : editingContextIds) {
            // TODO documentation ? if we don't remove all the representation event processor we spend a lot of time refreshing representations on undo
            this.representationEventProcessorRegistry.dispose(editingContextId);
            Instant before = Instant.now();
            System.out.println("Processing editing context " + editingContextId);
            var inputs = Optional.ofNullable(this.dispatcher.getEditingContextInputs().get(editingContextId))
                    .map(List::reversed)
                    .orElse(List.of());

            System.out.println("Found " + inputs.size() + " input to undo in editing context");

            if (!inputs.isEmpty()) {
                List<ErrorPayload> errors = inputs.stream()
                        .map(i -> new UndoInput(UUID.randomUUID(), editingContextId, i.id()))
                        .map(i -> this.dispatcher.dispatchMutation(editingContextId, i))
                        .map(Mono::block)
                        .filter(ErrorPayload.class::isInstance)
                        .map(ErrorPayload.class::cast)
                        .toList();

                // Clean the cache
                this.dispatcher.getEditingContextInputs().remove(editingContextId);

                Instant after = Instant.now();
                if (errors.isEmpty()) {
                    System.out.println("All inputs have been undone in " + Duration.between(before, after).toMillis() + "ms");
                } else {
                    System.out.println("Some inputs haven't been undone correctly, the entire editing context will be dropped (time wasted: " + Duration.between(before, after).toMillis() + "ms)");
                    this.editingContextEventProcessorRegistry.disposeEditingContextEventProcessor(editingContextId);
                }

            }
        }

        //To use spring service with scope request, we simulate it.
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestAttributes requestAttributes = new ServletRequestAttributes(request, response);
        RequestContextHolder.setRequestAttributes(requestAttributes);
    }
}
