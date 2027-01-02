/*
 * Copyright 2027 nbplugins contributors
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
package io.github.nbplugins.cnd.makeproject.ui.wizards;

import java.util.Arrays;
import java.util.Comparator;
import org.netbeans.modules.cnd.makeproject.api.wizards.PreBuildSupport.PreBuildArtifact;
import org.netbeans.modules.cnd.makeproject.api.wizards.PreBuildSupport.PreBuildArtifactProvider;
import org.openide.filesystems.FileObject;

/**
 * Looks for the script of a pre-build provider by its name only. {@code findScriptInFolder} of a provider
 * also skips a script which the tool collection cannot process, so it does not tell why there is none.
 */
public final class ScriptSearch {

    private ScriptSearch() {
    }

    /**
     * Returns the script of the first folder which has one, without validating it.
     *
     * @param provider the kind of the script
     * @param folders the folders to look in, in the order of preference; {@code null} ones are skipped
     * @return the script, or {@code null} if no folder has it
     */
    public static PreBuildArtifact find(PreBuildArtifactProvider provider, FileObject... folders) {
        for (FileObject folder : folders) {
            if (folder == null) {
                continue;
            }
            FileObject[] children = folder.getChildren();
            Arrays.sort(children, Comparator.comparing(FileObject::getNameExt));
            for (FileObject child : children) {
                if (child.isData()) {
                    PreBuildArtifact script = provider.scriptToArtifact(child);
                    if (script != null) {
                        return script;
                    }
                }
            }
        }
        return null;
    }
}
