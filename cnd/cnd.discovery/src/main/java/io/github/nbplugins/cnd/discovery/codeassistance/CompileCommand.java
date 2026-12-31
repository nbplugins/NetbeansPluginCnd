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
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The part of the compilation of one source file that the code model needs.
 * Include directories are absolute, as are the files included by the command
 * line that could be found.
 */
final class CompileCommand {

    private static final Pattern SOURCE = Pattern.compile(".*\\.(c|cc|cpp|cxx|c\\+\\+|C)"); // NOI18N

    private static final List<String> INCLUDE_OPTIONS = List.of("-I", "-iquote", "-isystem", "-idirafter"); // NOI18N

    final String file;
    final List<String> includes;
    final List<String> includeFiles;
    final List<String> macros;
    final String standard;

    private CompileCommand(String file, List<String> includes, List<String> includeFiles,
            List<String> macros, String standard) {
        this.file = file;
        this.includes = includes;
        this.includeFiles = includeFiles;
        this.macros = macros;
        this.standard = standard;
    }

    /**
     * Returns the compilations of a compiler command line: one for every source
     * file in it.
     *
     * @param directory the directory the compiler runs in
     * @param arguments the command line after the shell has processed it
     */
    static List<CompileCommand> parse(String directory, List<String> arguments) {
        List<String> files = new ArrayList<>();
        // the include directories of the options, in the order the compiler searches them
        List<String> quoted = new ArrayList<>();
        List<String> plain = new ArrayList<>();
        List<String> system = new ArrayList<>();
        List<String> after = new ArrayList<>();
        List<String> includeFiles = new ArrayList<>();
        List<String> macros = new ArrayList<>();
        String standard = null;
        for (int i = 1; i < arguments.size(); i++) {
            String argument = arguments.get(i);
            String next = i + 1 < arguments.size() ? arguments.get(i + 1) : null;
            String option = INCLUDE_OPTIONS.stream().filter(argument::startsWith).findFirst().orElse(null);
            if (option != null) {
                String path = argument.substring(option.length());
                if (path.isEmpty()) {
                    path = next;
                    i++;
                }
                if (path != null) {
                    List<String> list = option.equals("-iquote") ? quoted // NOI18N
                            : option.equals("-isystem") ? system // NOI18N
                            : option.equals("-idirafter") ? after : plain; // NOI18N
                    list.add(Paths2.resolve(directory, path));
                }
            } else if (argument.equals("-D")) { // NOI18N
                if (next != null) {
                    macros.add(next);
                    i++;
                }
            } else if (argument.startsWith("-D")) { // NOI18N
                macros.add(argument.substring(2));
            } else if (argument.startsWith("-std=")) { // NOI18N
                standard = argument.substring("-std=".length()); // NOI18N
            } else if (argument.equals("-include")) { // NOI18N
                if (next != null) {
                    includeFiles.add(next);
                    i++;
                }
            } else if (argument.equals("-o") || argument.equals("-MF") || argument.equals("-MT") // NOI18N
                    || argument.equals("-MQ")) { // NOI18N
                i++;
            } else if (!argument.startsWith("-") && SOURCE.matcher(argument).matches()) { // NOI18N
                files.add(Paths2.resolve(directory, argument));
            }
        }
        // only now all include directories are known
        List<String> includes = new ArrayList<>(quoted);
        includes.addAll(plain);
        includes.addAll(system);
        includes.addAll(after);
        includeFiles.replaceAll(name -> findIncludeFile(directory, includes, name));
        List<CompileCommand> result = new ArrayList<>(files.size());
        for (String file : files) {
            result.add(new CompileCommand(file, includes, includeFiles, macros, standard));
        }
        return result;
    }

    /**
     * The compiler takes a file of {@code -include} from its working directory,
     * else from the include directories.
     */
    private static String findIncludeFile(String directory, List<String> includes, String name) {
        String local = Paths2.resolve(directory, name);
        if (new File(local).isFile()) {
            return local;
        }
        for (String include : includes) {
            String found = Paths2.resolve(include, name);
            if (new File(found).isFile()) {
                return found;
            }
        }
        return name;
    }
}
