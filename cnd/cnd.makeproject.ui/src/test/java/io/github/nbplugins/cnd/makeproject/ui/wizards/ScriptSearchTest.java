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

import java.io.IOException;
import javax.swing.filechooser.FileFilter;
import org.junit.jupiter.api.Test;
import org.netbeans.modules.cnd.api.toolchain.CompilerSet;
import org.netbeans.modules.cnd.makeproject.api.wizards.PreBuildSupport.PreBuildArtifact;
import org.netbeans.modules.cnd.makeproject.api.wizards.PreBuildSupport.PreBuildArtifactProvider;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ScriptSearchTest {

    /** Accepts CMakeLists.txt by name and never finds a usable one, as without the cmake tool. */
    private static final PreBuildArtifactProvider PROVIDER = new PreBuildArtifactProvider() {
        @Override
        public PreBuildArtifact findScriptInFolder(FileObject folder, ExecutionEnvironment ee, CompilerSet cs) {
            return null;
        }

        @Override
        public PreBuildArtifact scriptToArtifact(FileObject script) {
            return "CMakeLists.txt".equals(script.getNameExt()) ? artifact(script) : null;
        }

        @Override
        public boolean isSupported(PreBuildArtifact script) {
            return true;
        }

        @Override
        public String getToolName() {
            return "cmake";
        }

        @Override
        public String getDisplayName() {
            return "CMake";
        }

        @Override
        public String getHint() {
            return "";
        }

        @Override
        public String getFileChooserTitle() {
            return "";
        }

        @Override
        public FileFilter[] getFileFilter() {
            return new FileFilter[0];
        }
    };

    private static PreBuildArtifact artifact(FileObject script) {
        return new PreBuildArtifact() {
            @Override
            public FileObject getScript() {
                return script;
            }

            @Override
            public String getArguments(ExecutionEnvironment ee, CompilerSet def, String flags) {
                return flags;
            }

            @Override
            public String getCommandLine(String arguments, String workingDir) {
                return arguments;
            }

            @Override
            public String validate(ExecutionEnvironment ee, CompilerSet compilerSet) {
                return "no tool";
            }
        };
    }

    private final FileObject root = FileUtil.createMemoryFileSystem().getRoot();

    @Test
    void findsScriptOfTheFirstFolderWhichHasIt() throws IOException {
        FileObject build = root.createFolder("build");
        FileObject script = root.createData("CMakeLists.txt");

        assertEquals(script, ScriptSearch.find(PROVIDER, build, null, root).getScript());
    }

    @Test
    void prefersTheEarlierFolder() throws IOException {
        FileObject sub = root.createFolder("sub");
        FileObject script = sub.createData("CMakeLists.txt");
        root.createData("CMakeLists.txt");

        assertEquals(script, ScriptSearch.find(PROVIDER, sub, root).getScript());
    }

    @Test
    void returnsNullWithoutScript() throws IOException {
        root.createData("Makefile");
        root.createFolder("CMakeLists.txt");

        assertNull(ScriptSearch.find(PROVIDER, root));
    }
}
