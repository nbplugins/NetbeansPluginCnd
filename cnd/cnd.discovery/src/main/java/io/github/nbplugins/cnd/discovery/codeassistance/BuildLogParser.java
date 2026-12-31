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

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the compiler command lines in the output of a build. */
final class BuildLogParser {

    private static final Pattern DIRECTORY = Pattern.compile(
            ".*\\b(Entering|Leaving) directory [`'\"](.*)['\"]\\s*"); // NOI18N
    private static final Pattern COMPILER = Pattern.compile(
            "(.*-)?(cc|c\\+\\+|gcc|g\\+\\+|clang|clang\\+\\+)(-[0-9.]+)?(\\.exe)?"); // NOI18N

    private BuildLogParser() {
    }

    static List<CompileCommand> parse(File log, String buildDirectory) throws IOException {
        List<CompileCommand> result = new ArrayList<>();
        // the directories that make has entered and not left, the latest first;
        // the jobs of a parallel build enter and leave them in any order
        Deque<String> directories = new ArrayDeque<>();
        // a log may contain bytes that are not valid UTF-8, they must not stop reading
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(Files.newInputStream(log.toPath()), StandardCharsets.UTF_8))) {
            StringBuilder joined = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.endsWith("\\")) { // NOI18N
                    joined.append(line, 0, line.length() - 1);
                    continue;
                }
                String full = joined.append(line).toString();
                joined.setLength(0);
                Matcher directory = DIRECTORY.matcher(full);
                if (directory.matches()) {
                    if ("Entering".equals(directory.group(1))) { // NOI18N
                        directories.push(directory.group(2));
                    } else {
                        directories.removeFirstOccurrence(directory.group(2));
                    }
                    continue;
                }
                List<String> candidates = candidates(directories, buildDirectory);
                List<String> changes = new ArrayList<>();
                for (List<String> command : CommandLineSplitter.split(full)) {
                    if (command.size() == 2 && "cd".equals(command.get(0))) { // NOI18N
                        changes.add(command.get(1));
                        continue;
                    }
                    int start = compilerIndex(command);
                    if (start >= 0) {
                        result.addAll(parse(candidates, changes, command.subList(start, command.size())));
                    }
                }
            }
        }
        return result;
    }

    /**
     * The directories that a command may run in. That is the latest entered one,
     * unless directories that are not inside each other are open at once: only
     * the jobs of a parallel build do that, and then any of them may be meant.
     */
    private static List<String> candidates(Deque<String> directories, String buildDirectory) {
        String latest = directories.peek();
        if (latest == null) {
            return List.of(buildDirectory);
        }
        if (directories.stream().allMatch(d -> latest.equals(d) || latest.startsWith(d + '/'))) {
            return List.of(latest);
        }
        List<String> result = new ArrayList<>(directories);
        result.add(buildDirectory);
        return result;
    }

    /**
     * Parses a compiler command line in the first of the candidate directories
     * that has its sources, or in the first one if none has them: in the log of
     * a parallel build the latest entered directory may be that of another job.
     *
     * @param changes the directories of the {@code cd} commands before it
     */
    private static List<CompileCommand> parse(List<String> candidates, List<String> changes,
            List<String> command) {
        List<CompileCommand> first = null;
        for (String candidate : candidates) {
            String directory = candidate;
            for (String change : changes) {
                directory = Paths2.resolve(directory, change);
            }
            List<CompileCommand> found = CompileCommand.parse(directory, command);
            if (found.stream().allMatch(c -> new File(c.file).isFile())) {
                return found;
            }
            if (first == null) {
                first = found;
            }
        }
        return first;
    }

    /** The compiler may follow a wrapper such as ccache or libtool. */
    private static int compilerIndex(List<String> command) {
        for (int i = 0; i < Math.min(command.size(), 6); i++) {
            if (COMPILER.matcher(new File(command.get(i)).getName()).matches()) {
                return i;
            }
        }
        return -1;
    }
}
