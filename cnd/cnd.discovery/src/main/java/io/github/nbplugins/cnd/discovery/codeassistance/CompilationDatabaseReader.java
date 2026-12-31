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
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

/**
 * Reads a <a href="https://clang.llvm.org/docs/JSONCompilationDatabase.html">compilation
 * database</a>, which for example CMake writes.
 */
final class CompilationDatabaseReader {

    private CompilationDatabaseReader() {
    }

    static List<CompileCommand> read(File database) throws IOException {
        List<CompileCommand> result = new ArrayList<>();
        try (Reader reader = Files.newBufferedReader(database.toPath(), StandardCharsets.UTF_8)) {
            Object root = new JSONParser().parse(reader);
            if (!(root instanceof JSONArray)) {
                return result;
            }
            for (Object element : (JSONArray) root) {
                if (!(element instanceof JSONObject)) {
                    continue;
                }
                JSONObject entry = (JSONObject) element;
                Object directory = entry.get("directory"); // NOI18N
                if (!(directory instanceof String)) {
                    continue;
                }
                Object arguments = entry.get("arguments"); // NOI18N
                Object command = entry.get("command"); // NOI18N
                List<String> words = new ArrayList<>();
                if (arguments instanceof JSONArray) {
                    for (Object argument : (JSONArray) arguments) {
                        words.add(String.valueOf(argument));
                    }
                } else if (command instanceof String) {
                    CommandLineSplitter.split((String) command).forEach(words::addAll);
                }
                result.addAll(CompileCommand.parse((String) directory, words));
            }
        } catch (ParseException ex) {
            throw new IOException("Malformed " + database, ex); // NOI18N
        }
        return result;
    }
}
