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

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.StyledDocument;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.netbeans.modules.cnd.utils.MIMENames;
import org.openide.cookies.EditorCookie;
import org.openide.cookies.LineCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.URLMapper;
import org.openide.text.Line;
import org.openide.text.NbDocument;
import org.openide.util.Exceptions;
import org.openide.util.Mutex;

/**
 * The text of the sources. clangd is started with UTF-8 offsets, so its columns
 * count bytes and those of the editor count characters.
 */
final class SourceText {

    private SourceText() {
    }

    static String toUri(FileObject file) {
        // the same form as lsp.client uses to open documents
        return file.toURI().toString().replace("file:/", "file:///"); // NOI18N
    }

    static FileObject fromUri(String uri) {
        try {
            return URLMapper.findFileObject(URI.create(uri).toURL());
        } catch (MalformedURLException | IllegalArgumentException ex) {
            Exceptions.printStackTrace(ex);
            return null;
        }
    }

    static boolean isHeader(String uri) {
        FileObject file = fromUri(uri);
        return file != null && MIMENames.HEADER_MIME_TYPE.equals(file.getMIMEType());
    }

    /** A line without its end, empty if there is no such line. */
    static String line(FileObject file, int number) {
        if (file == null || number < 0) {
            return ""; // NOI18N
        }
        try {
            EditorCookie editor = file.getLookup().lookup(EditorCookie.class);
            StyledDocument document = editor == null ? null : editor.getDocument();
            if (document != null) {
                Element lines = NbDocument.findLineRootElement(document);
                if (number >= lines.getElementCount()) {
                    return ""; // NOI18N
                }
                Element line = lines.getElement(number);
                String text = document.getText(line.getStartOffset(),
                        line.getEndOffset() - line.getStartOffset());
                return text.endsWith("\n") ? text.substring(0, text.length() - 1) : text; // NOI18N
            }
            List<String> lines = file.asLines();
            return number < lines.size() ? lines.get(number) : ""; // NOI18N
        } catch (IOException | BadLocationException ex) {
            Exceptions.printStackTrace(ex);
            return ""; // NOI18N
        }
    }

    /** Converts a column of clangd to a column of the editor. */
    static int toColumn(String line, int bytes) {
        byte[] utf8 = line.getBytes(StandardCharsets.UTF_8);
        return new String(utf8, 0, Math.max(0, Math.min(bytes, utf8.length)), StandardCharsets.UTF_8).length();
    }

    /** Converts a position of the editor to a position of clangd. */
    static Position toServer(FileObject file, Position position) {
        String line = line(file, position.getLine());
        int column = Math.min(position.getCharacter(), line.length());
        return new Position(position.getLine(), line.substring(0, column).getBytes(StandardCharsets.UTF_8).length);
    }

    /** The first position of a name within a range, or {@code null}. */
    static Position find(FileObject file, Range range, String name) {
        for (int i = range.getStart().getLine(); i <= range.getEnd().getLine(); i++) {
            String line = line(file, i);
            int column = line.indexOf(name);
            if (column >= 0) {
                return toServer(file, new Position(i, column));
            }
        }
        return null;
    }

    static String identifierAt(FileObject file, int number, int column) {
        String line = line(file, number);
        int start = Math.min(column, line.length());
        int end = start;
        while (start > 0 && Character.isJavaIdentifierPart(line.charAt(start - 1))) {
            start--;
        }
        while (end < line.length() && Character.isJavaIdentifierPart(line.charAt(end))) {
            end++;
        }
        return line.substring(start, end);
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); // NOI18N
    }

    static void open(String uri, Position position) {
        FileObject file = fromUri(uri);
        LineCookie cookie = file == null ? null : file.getLookup().lookup(LineCookie.class);
        if (cookie == null) {
            return;
        }
        int column = toColumn(line(file, position.getLine()), position.getCharacter());
        Mutex.EVENT.readAccess(() -> cookie.getLineSet().getCurrent(position.getLine())
                .show(Line.ShowOpenType.OPEN, Line.ShowVisibilityType.FOCUS, column));
    }
}
