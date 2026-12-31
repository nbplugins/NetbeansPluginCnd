/*
 * Copyright 2026-2027 nbplugins contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.nbplugins.cnd.callgraph.lsp;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.eclipse.lsp4j.Range;
import org.netbeans.modules.cnd.callgraph.api.Call;
import org.netbeans.modules.cnd.callgraph.api.Function;

/**
 * The calls of one function by another one.
 */
final class LspCall implements Call {

    private final LspFunction caller;
    private final LspFunction callee;
    private final boolean orderByCaller;
    private final List<LspOccurrence> occurrences = new ArrayList<>();

    /**
     * @param uri the file of the caller
     * @param ranges where the callee is named in it, may be empty
     * @param orderByCaller whether the calls are listed by caller, otherwise in
     * the order of the source
     */
    LspCall(LspFunction caller, LspFunction callee, String uri, List<Range> ranges, boolean orderByCaller) {
        this.caller = caller;
        this.callee = callee;
        this.orderByCaller = orderByCaller;
        if (ranges != null) {
            ranges.stream()
                    .sorted(Comparator.<Range>comparingInt(r -> r.getStart().getLine())
                            .thenComparingInt(r -> r.getStart().getCharacter()))
                    .forEach(r -> occurrences.add(new LspOccurrence(uri, r)));
        }
    }

    @Override
    public void open() {
        if (occurrences.isEmpty()) {
            callee.open();
        } else {
            occurrences.get(0).open();
        }
    }

    @Override
    public Function getCaller() {
        return caller;
    }

    @Override
    public Function getCallee() {
        return callee;
    }

    @Override
    public Collection<Occurrence> getOccurrences() {
        return new ArrayList<>(occurrences);
    }

    @Override
    public String getHtmlDisplayName() {
        return occurrences.isEmpty() ? null : occurrences.get(0).getHtmlDisplayName();
    }

    @Override
    public String getDescription() {
        return occurrences.isEmpty() ? null : occurrences.get(0).getDescription();
    }

    @Override
    public int compareTo(Call other) {
        LspCall call = (LspCall) other;
        if (orderByCaller) {
            return caller.getName().compareTo(call.caller.getName());
        }
        int diff = Integer.compare(firstLine(), call.firstLine());
        return diff != 0 ? diff : callee.getName().compareTo(call.callee.getName());
    }

    private int firstLine() {
        return occurrences.isEmpty() ? Integer.MAX_VALUE : occurrences.get(0).line();
    }

    @Override
    public String toString() {
        return caller.getName() + "->" + callee.getName(); // NOI18N
    }
}
