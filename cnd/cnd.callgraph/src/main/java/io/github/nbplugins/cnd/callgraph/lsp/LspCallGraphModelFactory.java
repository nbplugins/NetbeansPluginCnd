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

import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.text.StyledDocument;
import java.util.Collection;
import java.util.Collections;
import org.netbeans.modules.cnd.callgraph.api.Call;
import org.netbeans.modules.cnd.callgraph.api.CallModel;
import org.netbeans.modules.cnd.callgraph.api.ui.CallGraphAction;
import org.netbeans.modules.cnd.callgraph.api.ui.CallGraphActionEDTRunnable;
import org.netbeans.modules.cnd.callgraph.api.ui.CallGraphModelFactory;
import org.netbeans.modules.cnd.callgraph.api.ui.CallGraphUI;
import org.netbeans.modules.cnd.callgraph.api.ui.Catalog;
import org.netbeans.modules.cnd.utils.MIMENames;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileObject;
import org.openide.nodes.Node;
import org.openide.text.NbDocument;
import org.openide.util.lookup.ServiceProvider;

/**
 * The call graph of C and C++ functions, as clangd knows it.
 */
@ServiceProvider(service = CallGraphModelFactory.class)
public class LspCallGraphModelFactory extends CallGraphModelFactory {

    @Override
    public CallModel getModel(Node[] activatedNodes) {
        FileObject file = sourceFile(activatedNodes);
        if (file == null) {
            return null;
        }
        EditorCookie editor = activatedNodes[0].getLookup().lookup(EditorCookie.class);
        JEditorPane[] panes = editor.getOpenedPanes();
        StyledDocument document = editor.getDocument();
        if (panes == null || panes.length == 0 || document == null) {
            return null;
        }
        int offset = panes[0].getCaretPosition();
        int line = NbDocument.findLineNumber(document, offset);
        int column = NbDocument.findLineColumn(document, offset);
        LspCallModel model = new LspCallModel(file, line, column);
        model.prepare();
        return model;
    }

    @Override
    public CallGraphUI getUI(CallModel model) {
        if (!(model instanceof LspCallModel)) {
            return null;
        }
        return new CallGraphUI() {
            @Override
            public boolean showGraph() {
                return true;
            }

            @Override
            public Catalog getCatalog() {
                return null;
            }

            @Override
            public JPanel getContextPanel(Call call) {
                return null;
            }

            @Override
            public Collection<CallGraphAction> getActions(CallGraphActionEDTRunnable runnable) {
                return Collections.emptyList();
            }
        };
    }

    @Override
    public boolean isCallGraphAvailiable(Node[] activatedNodes) {
        return sourceFile(activatedNodes) != null;
    }

    private static FileObject sourceFile(Node[] nodes) {
        if (nodes == null || nodes.length != 1
                || nodes[0].getLookup().lookup(EditorCookie.class) == null) {
            return null;
        }
        FileObject file = nodes[0].getLookup().lookup(FileObject.class);
        if (file == null) {
            return null;
        }
        String mimeType = file.getMIMEType();
        return MIMENames.C_MIME_TYPE.equals(mimeType)
                || MIMENames.CPLUSPLUS_MIME_TYPE.equals(mimeType)
                || MIMENames.HEADER_MIME_TYPE.equals(mimeType) ? file : null;
    }
}
