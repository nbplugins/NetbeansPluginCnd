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

import java.awt.Image;
import java.util.Objects;
import org.eclipse.lsp4j.CallHierarchyItem;
import org.eclipse.lsp4j.SymbolKind;
import org.netbeans.modules.cnd.callgraph.api.Function;
import org.netbeans.modules.lsp.client.bindings.Icons;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle.Messages;

/**
 * A function of the call graph.
 */
@Messages({
    "# {0} - the class or namespace of a function",
    "LBL_InScope=in {0}"
})
final class LspFunction implements Function {

    private final CallHierarchyItem item;
    private final String key;

    LspFunction(CallHierarchyItem item) {
        this.item = item;
        // clangd puts the identifier of the symbol in the data of the item, the
        // same for its declaration and its definition
        this.key = item.getData() != null ? item.getData().toString()
                : item.getUri() + ':' + item.getSelectionRange().getStart().getLine()
                + ':' + item.getSelectionRange().getStart().getCharacter();
    }

    CallHierarchyItem item() {
        return item;
    }

    @Override
    public String getName() {
        return item.getName();
    }

    @Override
    public String getScopeName() {
        String qualified = item.getDetail();
        String suffix = "::" + item.getName(); // NOI18N
        return qualified != null && qualified.endsWith(suffix)
                ? qualified.substring(0, qualified.length() - item.getName().length()) : ""; // NOI18N
    }

    @Override
    public String getHtmlDisplayName() {
        String name = SourceText.escape(getName());
        String scope = getScopeName();
        if (scope.isEmpty()) {
            return name;
        }
        scope = scope.substring(0, scope.length() - 2);
        return name + "<font color='!textInactiveText'>  " // NOI18N
                + SourceText.escape(Bundle.LBL_InScope(scope));
    }

    @Override
    public String getDescription() {
        return getScopeName() + getName();
    }

    @Override
    public Image getIcon() {
        return ImageUtilities.loadImage(Icons.getSymbolIconBase(item.getKind()));
    }

    @Override
    public boolean isVurtual() {
        return false;
    }

    @Override
    public void open() {
        SourceText.open(item.getUri(), item.getSelectionRange().getStart());
    }

    @Override
    public Kind kind() {
        return item.getKind() == SymbolKind.Variable ? Kind.VARIABLE : Kind.FUNCTION;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof LspFunction && Objects.equals(key, ((LspFunction) obj).key);
    }

    @Override
    public int hashCode() {
        return key.hashCode();
    }

    @Override
    public String toString() {
        return getName();
    }
}
