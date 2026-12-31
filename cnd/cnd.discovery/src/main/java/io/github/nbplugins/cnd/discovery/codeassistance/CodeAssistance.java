/*
 * Copyright 2026 nbplugins contributors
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

package io.github.nbplugins.cnd.discovery.codeassistance;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.netbeans.api.project.Project;
import org.netbeans.modules.cnd.makeproject.api.configurations.CCCCompilerConfiguration;
import org.netbeans.modules.cnd.makeproject.api.configurations.CCCompilerConfiguration;
import org.netbeans.modules.cnd.makeproject.api.configurations.CCompilerConfiguration;
import org.netbeans.modules.cnd.makeproject.api.configurations.Item;
import org.netbeans.modules.cnd.makeproject.api.configurations.ItemConfiguration;
import org.netbeans.modules.cnd.makeproject.api.configurations.MakeConfiguration;
import org.netbeans.modules.cnd.makeproject.api.configurations.MakeConfigurationDescriptor;
import org.netbeans.modules.cnd.utils.CndPathUtilities;

/**
 * Collects how the sources of an imported project are compiled and puts include
 * directories, macros and language standards into its configuration, from which
 * the code model is fed.
 */
public final class CodeAssistance {

    private static final Logger LOG = Logger.getLogger(CodeAssistance.class.getName());

    private final Map<String, CompileCommand> commands = new LinkedHashMap<>();

    /** Adds the entries of a compilation database, if the file exists. */
    public void readCompilationDatabase(File database) {
        if (database.isFile()) {
            try {
                add(CompilationDatabaseReader.read(database));
            } catch (IOException ex) {
                LOG.log(Level.INFO, "Cannot read " + database, ex); // NOI18N
            }
        }
    }

    /** Adds the compiler command lines of a build log. */
    public void readBuildLog(File log, String buildDirectory) {
        if (log.isFile()) {
            try {
                add(BuildLogParser.parse(log, buildDirectory));
            } catch (IOException ex) {
                LOG.log(Level.INFO, "Cannot read " + log, ex); // NOI18N
            }
        }
    }

    private void add(List<CompileCommand> found) {
        for (CompileCommand command : found) {
            commands.put(command.file, command);
        }
    }

    /**
     * Configures the project items that have a known compilation.
     *
     * @return the number of configured items
     */
    public int apply(Project project, MakeConfigurationDescriptor descriptor) {
        MakeConfiguration configuration = descriptor.getActiveConfiguration();
        if (configuration == null || commands.isEmpty()) {
            return 0;
        }
        String base = descriptor.getBaseDir();
        int count = 0;
        for (Item item : descriptor.getProjectItems()) {
            CompileCommand command = commands.get(Paths2.resolve(base, item.getAbsolutePath()));
            ItemConfiguration itemConfiguration = command == null ? null : item.getItemConfiguration(configuration);
            if (itemConfiguration == null) {
                continue;
            }
            CCCCompilerConfiguration compiler = null;
            CCompilerConfiguration c = itemConfiguration.getCCompilerConfiguration();
            CCCompilerConfiguration cpp = itemConfiguration.getCCCompilerConfiguration();
            if (c != null) {
                compiler = c;
                int standard = cStandard(command.standard);
                if (standard >= 0) {
                    c.getCStandard().setValue(standard);
                }
            } else if (cpp != null) {
                compiler = cpp;
                int standard = cppStandard(command.standard);
                if (standard >= 0) {
                    cpp.getCppStandard().setValue(standard);
                }
            }
            if (compiler == null) {
                continue;
            }
            List<String> includes = new ArrayList<>(command.includes.size());
            for (String include : command.includes) {
                includes.add(CndPathUtilities.normalizeSlashes(CndPathUtilities.toRelativePath(base, include)));
            }
            compiler.getIncludeDirectories().setValue(includes);
            List<String> includeFiles = new ArrayList<>(command.includeFiles.size());
            for (String name : command.includeFiles) {
                String include = notShadowed(base, name, command.foundFiles.get(name));
                includeFiles.add(new File(include).isAbsolute()
                        ? CndPathUtilities.normalizeSlashes(CndPathUtilities.toRelativePath(base, include))
                        : include);
            }
            compiler.getIncludeFiles().setValue(includeFiles);
            if (!command.includesAfter.isEmpty()) {
                // the configuration has no such kind of include directories
                compiler.getCommandLineConfiguration().setValue(includeAfterOptions(base, command.includesAfter));
            }
            compiler.getPreprocessorConfiguration().setValue(new ArrayList<>(command.macros));
            count++;
        }
        if (count > 0) {
            descriptor.setModified();
            descriptor.save();
            descriptor.checkForChangedItems(project, null, null);
        }
        LOG.log(Level.INFO, "Code assistance: {0} of {1} known compilations applied", // NOI18N
                new Object[]{count, commands.size()});
        return count;
    }

    /**
     * The code model runs the compiler in the project directory and looks there
     * first: a name that stands for another file must not be found there.
     *
     * @param found the file of the name, null if the name is all that is known
     */
    private static String notShadowed(String base, String name, String found) {
        if (found == null) {
            return name;
        }
        String local = Paths2.resolve(base, name);
        return new File(local).isFile() && !local.equals(found) ? found : name;
    }

    private static String includeAfterOptions(String base, List<String> directories) {
        StringBuilder options = new StringBuilder();
        for (String directory : directories) {
            String path = CndPathUtilities.normalizeSlashes(CndPathUtilities.toRelativePath(base, directory));
            options.append("-idirafter \"").append(path).append("\" "); // NOI18N
        }
        return options.toString().trim();
    }

    private static int cStandard(String standard) {
        if (standard == null) {
            return -1;
        }
        switch (standard.replace("gnu", "c")) { // NOI18N
            case "c89": // NOI18N
            case "c90": // NOI18N
                return CCompilerConfiguration.STANDARD_C89;
            case "c99": // NOI18N
                return CCompilerConfiguration.STANDARD_C99;
            case "c11": // NOI18N
                return CCompilerConfiguration.STANDARD_C11;
            case "c17": // NOI18N
            case "c18": // NOI18N
                return CCompilerConfiguration.STANDARD_C17;
            case "c2x": // NOI18N
            case "c23": // NOI18N
                return CCompilerConfiguration.STANDARD_C23;
            default:
                return -1;
        }
    }

    private static int cppStandard(String standard) {
        if (standard == null) {
            return -1;
        }
        switch (standard.replace("gnu++", "c++")) { // NOI18N
            case "c++98": // NOI18N
            case "c++03": // NOI18N
                return CCCompilerConfiguration.STANDARD_CPP98;
            case "c++0x": // NOI18N
            case "c++11": // NOI18N
                return CCCompilerConfiguration.STANDARD_CPP11;
            case "c++1y": // NOI18N
            case "c++14": // NOI18N
                return CCCompilerConfiguration.STANDARD_CPP14;
            case "c++1z": // NOI18N
            case "c++17": // NOI18N
                return CCCompilerConfiguration.STANDARD_CPP17;
            case "c++2a": // NOI18N
            case "c++20": // NOI18N
                return CCCompilerConfiguration.STANDARD_CPP20;
            case "c++2b": // NOI18N
            case "c++23": // NOI18N
                return CCCompilerConfiguration.STANDARD_CPP23;
            default:
                return -1;
        }
    }
}
