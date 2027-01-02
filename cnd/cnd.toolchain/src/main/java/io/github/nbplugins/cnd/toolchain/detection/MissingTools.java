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
package io.github.nbplugins.cnd.toolchain.detection;

import org.netbeans.modules.cnd.api.toolchain.PredefinedToolKind;
import org.netbeans.modules.cnd.api.toolchain.ToolKind;
import org.netbeans.modules.cnd.toolchain.compilerset.ToolUtils;

/**
 * Decides which saved tools are searched for again when the tool collections are loaded:
 * cmake or qmake may have been installed after the collection was saved.
 */
public final class MissingTools {

    private MissingTools() {
    }

    /**
     * @param local whether the tool collection is of the local host
     * @param kind the kind of the saved tool
     * @param path the saved path of the tool
     * @return whether the saved tool is to be forgotten and searched for
     */
    public static boolean isToSearchAgain(boolean local, ToolKind kind, String path) {
        return local && (kind == PredefinedToolKind.CMakeTool || kind == PredefinedToolKind.QMakeTool)
                && (path == null || path.isEmpty());
    }

    /**
     * Looks for a tool in the directory of its collection, which need not be on the {@code PATH}.
     *
     * @param folder the directory, possibly empty
     * @param names the names of the tool, in the order of preference
     * @return the path of the tool, or {@code null}
     */
    public static String findInFolder(String folder, String... names) {
        if (folder == null || folder.isEmpty()) {
            return null;
        }
        for (String name : names) {
            String path = ToolUtils.findCommand(name, folder);
            if (path != null) {
                return path;
            }
        }
        return null;
    }
}
