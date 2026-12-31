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
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import org.eclipse.lsp4j.CallHierarchyIncomingCall;
import org.eclipse.lsp4j.CallHierarchyIncomingCallsParams;
import org.eclipse.lsp4j.CallHierarchyItem;
import org.eclipse.lsp4j.CallHierarchyOutgoingCall;
import org.eclipse.lsp4j.CallHierarchyOutgoingCallsParams;
import org.eclipse.lsp4j.CallHierarchyPrepareParams;
import org.eclipse.lsp4j.DefinitionParams;
import org.eclipse.lsp4j.DocumentSymbol;
import org.eclipse.lsp4j.DocumentSymbolParams;
import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.SymbolInformation;
import org.eclipse.lsp4j.SymbolKind;
import org.eclipse.lsp4j.TextDocumentIdentifier;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.eclipse.lsp4j.services.TextDocumentService;
import org.netbeans.modules.cnd.callgraph.api.Call;
import org.netbeans.modules.cnd.callgraph.api.CallModel;
import org.netbeans.modules.lsp.client.LSPBindings;
import org.openide.awt.StatusDisplayer;
import org.openide.filesystems.FileObject;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/**
 * Asks clangd for the callers and the callees of a function.
 */
@Messages({
    "MSG_NoServer=The language server of C/C++ is not running",
    "MSG_NoFunction=There is no function under the cursor"
})
final class LspCallModel implements CallModel {

    private static final Logger LOG = Logger.getLogger(LspCallModel.class.getName());
    private static final int TIMEOUT_SECONDS = 30;
    private static final int WAIT_MILLIS = 2000;
    private static final RequestProcessor RP = new RequestProcessor(LspCallModel.class);

    private final FileObject file;
    private final Position cursor;
    private volatile LspFunction root;
    private volatile String name;

    /**
     * @param line the line of the cursor, from 0
     * @param column the column of the cursor in characters, from 0
     */
    LspCallModel(FileObject file, int line, int column) {
        this.file = file;
        this.cursor = new Position(line, column);
        this.name = SourceText.identifierAt(file, line, column);
    }

    @Override
    public org.netbeans.modules.cnd.callgraph.api.Function getRoot() {
        // the requests block: the panel asks again from a background thread
        if (root == null && !SwingUtilities.isEventDispatchThread()) {
            resolve();
        }
        return root;
    }

    private synchronized void resolve() {
        if (root == null) {
            LspFunction found = findRoot();
            if (found != null) {
                name = found.getName();
                root = found;
            }
        }
    }

    /**
     * Looks for the root in the background and waits a moment for it: the window
     * takes its title as soon as it gets the model.
     */
    void prepare() {
        try {
            RP.post(this::resolve).waitFinished(WAIT_MILLIS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public synchronized void setRoot(org.netbeans.modules.cnd.callgraph.api.Function newRoot) {
        if (newRoot instanceof LspFunction) {
            root = (LspFunction) newRoot;
            name = root.getName();
        }
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public boolean isRootVisible() {
        return true;
    }

    @Override
    public void update() {
        // nothing is cached
    }

    @Override
    public List<Call> getCallers(org.netbeans.modules.cnd.callgraph.api.Function declaration) {
        List<Call> result = new ArrayList<>();
        TextDocumentService server = server();
        if (server != null && declaration instanceof LspFunction) {
            LspFunction callee = (LspFunction) declaration;
            for (CallHierarchyIncomingCall call : incoming(server, callee.item())) {
                LspFunction caller = new LspFunction(call.getFrom());
                result.add(new LspCall(caller, callee, call.getFrom().getUri(), call.getFromRanges(), true));
            }
        }
        return result;
    }

    @Override
    public List<Call> getCallees(org.netbeans.modules.cnd.callgraph.api.Function definition) {
        List<Call> result = new ArrayList<>();
        TextDocumentService server = server();
        if (server == null || !(definition instanceof LspFunction)) {
            return result;
        }
        LspFunction caller = (LspFunction) definition;
        List<CallHierarchyOutgoingCall> calls = get(server.callHierarchyOutgoingCalls(
                new CallHierarchyOutgoingCallsParams(caller.item())));
        if (calls == null) {
            return result;
        }
        for (CallHierarchyOutgoingCall call : calls) {
            LspFunction callee = new LspFunction(call.getTo());
            String uri = caller.item().getUri();
            List<Range> ranges = call.getFromRanges();
            if (ranges == null || ranges.isEmpty()) {
                // clangd up to 22 at least does not tell where the calls are,
                // but it does when asked from the other end
                for (CallHierarchyIncomingCall back : incoming(server, call.getTo())) {
                    if (caller.equals(new LspFunction(back.getFrom()))) {
                        uri = back.getFrom().getUri();
                        ranges = back.getFromRanges();
                        break;
                    }
                }
            }
            result.add(new LspCall(caller, callee, uri, ranges, false));
        }
        return result;
    }

    private static List<CallHierarchyIncomingCall> incoming(TextDocumentService server, CallHierarchyItem item) {
        List<CallHierarchyIncomingCall> calls = get(server.callHierarchyIncomingCalls(
                new CallHierarchyIncomingCallsParams(item)));
        return calls == null ? List.of() : calls;
    }

    private TextDocumentService server() {
        for (LSPBindings bindings : LSPBindings.getBindings(file)) {
            if (bindings.getInitResult().getCapabilities().getCallHierarchyProvider() != null) {
                return bindings.getTextDocumentService();
            }
        }
        StatusDisplayer.getDefault().setStatusText(Bundle.MSG_NoServer());
        return null;
    }

    private LspFunction findRoot() {
        TextDocumentService server = server();
        if (server == null) {
            return null;
        }
        TextDocumentIdentifier document = new TextDocumentIdentifier(SourceText.toUri(file));
        Position position = SourceText.toServer(file, cursor);
        CallHierarchyItem item = prepare(server, document, position);
        if (item != null) {
            preferSource(server, document, position, item);
        } else {
            // not on the name of a function: take the function around the cursor
            Position enclosing = enclosingFunction(server, document);
            if (enclosing != null) {
                item = prepare(server, document, enclosing);
            }
        }
        if (item == null) {
            StatusDisplayer.getDefault().setStatusText(Bundle.MSG_NoFunction());
            return null;
        }
        return new LspFunction(item);
    }

    private static CallHierarchyItem prepare(TextDocumentService server, TextDocumentIdentifier document,
            Position position) {
        List<CallHierarchyItem> items = get(server.prepareCallHierarchy(
                new CallHierarchyPrepareParams(document, position)));
        return items == null || items.isEmpty() ? null : items.get(0);
    }

    /**
     * Asked at a call, clangd may answer with the declaration in a header. Show
     * the definition instead: that is where the function calls others.
     */
    private static void preferSource(TextDocumentService server, TextDocumentIdentifier document,
            Position position, CallHierarchyItem item) {
        if (!SourceText.isHeader(item.getUri())) {
            return;
        }
        Either<List<? extends Location>, List<? extends org.eclipse.lsp4j.LocationLink>> answer
                = get(server.definition(new DefinitionParams(document, position)));
        if (answer == null || !answer.isLeft()) {
            return;
        }
        for (Location location : answer.getLeft()) {
            if (!SourceText.isHeader(location.getUri())) {
                item.setUri(location.getUri());
                item.setRange(location.getRange());
                item.setSelectionRange(location.getRange());
                return;
            }
        }
    }

    /** The position of the name of the innermost function around the cursor. */
    private Position enclosingFunction(TextDocumentService server, TextDocumentIdentifier document) {
        List<Either<SymbolInformation, DocumentSymbol>> symbols = get(server.documentSymbol(
                new DocumentSymbolParams(document)));
        if (symbols == null) {
            return null;
        }
        List<DocumentSymbol> tree = new ArrayList<>();
        Range best = null;
        String bestName = null;
        for (Either<SymbolInformation, DocumentSymbol> symbol : symbols) {
            if (symbol.isRight()) {
                tree.add(symbol.getRight());
                continue;
            }
            SymbolInformation info = symbol.getLeft();
            Range range = info.getLocation().getRange();
            if (isFunction(info.getKind()) && contains(range, cursor.getLine())
                    && (best == null || contains(best, range.getStart().getLine()))) {
                best = range;
                bestName = info.getName();
            }
        }
        DocumentSymbol found = innermost(tree);
        if (found != null) {
            return found.getSelectionRange().getStart();
        }
        return best == null ? null : SourceText.find(file, best, bestName);
    }

    private DocumentSymbol innermost(List<DocumentSymbol> symbols) {
        for (DocumentSymbol symbol : symbols) {
            if (contains(symbol.getRange(), cursor.getLine())) {
                DocumentSymbol child = symbol.getChildren() == null ? null : innermost(symbol.getChildren());
                if (child != null) {
                    return child;
                }
                if (isFunction(symbol.getKind())) {
                    return symbol;
                }
            }
        }
        return null;
    }

    private static boolean isFunction(SymbolKind kind) {
        return kind == SymbolKind.Function || kind == SymbolKind.Method
                || kind == SymbolKind.Constructor || kind == SymbolKind.Operator;
    }

    private static boolean contains(Range range, int line) {
        return range.getStart().getLine() <= line && line <= range.getEnd().getLine();
    }

    private static <T> T get(CompletableFuture<T> request) {
        try {
            return request.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException ex) {
            LOG.log(Level.INFO, "The language server did not answer", ex);
        }
        return null;
    }
}
