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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.sirius.components.core.api.IInput;
import org.eclipse.sirius.components.core.api.IPayload;
import org.eclipse.sirius.components.graphql.api.IEditingContextDispatcher;
import org.eclipse.sirius.web.application.editingcontext.services.EditingContextDispatcher;
import org.eclipse.sirius.web.application.undo.dto.UndoInput;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Mono;

/**
 * TODO
 *
 * @author gdaniel
 */
@Service
@Primary
public class SysONEditingContextDispatcher implements IEditingContextDispatcher {

    private final EditingContextDispatcher editingContextDispatcher;

    private final Map<String, List<IInput>> editingContextInputs = new ConcurrentHashMap<>();

    public SysONEditingContextDispatcher(EditingContextDispatcher editingContextDispatcher) {
        this.editingContextDispatcher = Objects.requireNonNull(editingContextDispatcher);
    }

    public Map<String, List<IInput>> getEditingContextInputs() {
        return this.editingContextInputs;
    }

    @Override
    public Mono<IPayload> dispatchQuery(String editingContextId, IInput input) {
        if (!(input instanceof UndoInput)) {
            List<IInput> inputs = this.editingContextInputs.computeIfAbsent(editingContextId, k -> new ArrayList<>());
            inputs.add(input);
        }
        return this.editingContextDispatcher.dispatchQuery(editingContextId, input);
    }

    @Override
    public Mono<IPayload> dispatchMutation(String editingContextId, IInput input) {
        if (!(input instanceof UndoInput)) {
            List<IInput> inputs = this.editingContextInputs.computeIfAbsent(editingContextId, k -> new ArrayList<>());
            inputs.add(input);
        }
        return this.editingContextDispatcher.dispatchMutation(editingContextId, input);
    }
}
