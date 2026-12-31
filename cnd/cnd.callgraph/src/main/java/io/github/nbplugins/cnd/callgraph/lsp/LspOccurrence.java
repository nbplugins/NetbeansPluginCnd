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

import org.eclipse.lsp4j.Range;
import org.netbeans.modules.cnd.callgraph.api.Call;

/**
 * One place where a function is called.
 */
final class LspOccurrence implements Call.Occurrence {

    private final String uri;
    private final Range range;
    private final String line;

    LspOccurrence(String uri, Range range) {
        this.uri = uri;
        this.range = range;
        this.line = SourceText.line(SourceText.fromUri(uri), range.getStart().getLine());
    }

    int line() {
        return range.getStart().getLine();
    }

    @Override
    public void open() {
        SourceText.open(uri, range.getStart());
    }

    @Override
    public String getHtmlDisplayName() {
        int start = SourceText.toColumn(line, range.getStart().getCharacter());
        int end = range.getEnd().getLine() == range.getStart().getLine()
                ? SourceText.toColumn(line, range.getEnd().getCharacter()) : line.length();
        end = Math.max(start, end);
        return SourceText.escape(line.substring(0, start).stripLeading())
                + "<b>" + SourceText.escape(line.substring(start, end)) + "</b>" // NOI18N
                + SourceText.escape(line.substring(end).stripTrailing());
    }

    @Override
    public String getDescription() {
        return line.strip();
    }
}
