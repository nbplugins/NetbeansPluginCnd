/*
 * Copyright 2027 nbplugins contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.nbplugins.cnd.lsp.server;

import io.github.nbplugins.cnd.lsp.notification.ClangdNotification;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.PlainDocument;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.netbeans.api.project.Project;
import org.netbeans.modules.cnd.lsp.server.ClangdOptions;
import org.netbeans.modules.cnd.lsp.server.LSPServerState;
import org.netbeans.modules.lsp.client.spi.LanguageServerProvider.LanguageServerDescription;
import org.netbeans.modules.lsp.client.spi.ServerRestarter;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Lookup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(value = 30, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ClangdProcessTest {

    private static final class FakeProcess extends Process {

        private final CountDownLatch ended = new CountDownLatch(1);
        private volatile int exitCode;

        void end(int code) {
            exitCode = code;
            ended.countDown();
        }

        @Override
        public int waitFor() throws InterruptedException {
            ended.await();
            return exitCode;
        }

        @Override
        public boolean waitFor(long timeout, TimeUnit unit) throws InterruptedException {
            return ended.await(timeout, unit);
        }

        @Override
        public int exitValue() {
            if (ended.getCount() > 0) {
                throw new IllegalThreadStateException();
            }
            return exitCode;
        }

        @Override
        public void destroy() {
            end(137);
        }

        /** Like clangd, the process ends when its input is closed. */
        @Override
        public OutputStream getOutputStream() {
            return new OutputStream() {
                @Override
                public void write(int b) {
                }

                @Override
                public void close() {
                    end(1);
                }
            };
        }

        @Override
        public InputStream getInputStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public InputStream getErrorStream() {
            return InputStream.nullInputStream();
        }
    }

    private static final class FakeProject implements Project {

        private final FileObject directory;

        FakeProject(FileObject directory) {
            this.directory = directory;
        }

        @Override
        public FileObject getProjectDirectory() {
            return directory;
        }

        @Override
        public Lookup getLookup() {
            return Lookup.EMPTY;
        }
    }

    private final Object clientLock = new Object();
    private final List<FakeProcess> processes = Collections.synchronizedList(new ArrayList<>());
    private final List<String> events = Collections.synchronizedList(new ArrayList<>());
    /** What was done on the wrong thread, with a wrong lock or in a wrong order. */
    private final List<String> violations = Collections.synchronizedList(new ArrayList<>());
    private final ClangdOptions options = new ClangdOptions();
    private final Document document = new PlainDocument();
    private volatile long launchMillis;
    private Project first;
    private Project second;
    private ClangdProcess clangd;

    @BeforeEach
    void create(@TempDir Path directory) throws IOException {
        File executable = Files.createFile(directory.resolve("clangd")).toFile();
        assertTrue(executable.setExecutable(true));
        options.setClangdExecutable(executable);
        FileObject root = FileUtil.createMemoryFileSystem().getRoot();
        first = new FakeProject(root.createFolder("first"));
        second = new FakeProject(root.createFolder("second"));
        ClangdNotification notification = new ClangdNotification(title -> {
            events.add(title);
            return () -> { };
        });
        clangd = new ClangdProcess(() -> options, builder -> {
            sleep(launchMillis);
            FakeProcess process = new FakeProcess();
            processes.add(process);
            return process;
        }, new ClangdProcess.Client() {
            @Override
            public Object lock() {
                return clientLock;
            }

            @Override
            public List<Document> openDocuments() {
                return List.of(document);
            }

            @Override
            public void ensureRunning(Project project) {
                check(SwingUtilities.isEventDispatchThread(), "ensure off the event thread");
                events.add("ensure " + name(project));
                try {
                    clangd.start(project, restarter(project));
                } catch (IOException e) {
                    events.add("failed " + name(project));
                }
            }
        }, notification);
    }

    @AfterEach
    void noViolations() {
        assertEquals(List.of(), violations);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private void check(boolean condition, String violation) {
        if (!condition) {
            violations.add(violation);
        }
    }

    private String name(Project project) {
        return project.getProjectDirectory().getName();
    }

    private ServerRestarter restarter(Project project) {
        String name = name(project);
        return () -> {
            check(SwingUtilities.isEventDispatchThread(), "restart off the event thread");
            check(Thread.holdsLock(clientLock), "restart without the lock of the client");
            check(!Thread.holdsLock(clangd), "restart with the lock of the process");
            check(processes.isEmpty() || processes.get(processes.size() - 1).isAlive(),
                    "process destroyed before the shutdown of the server");
            events.add("restart " + name);
        };
    }

    private LanguageServerDescription start(Project project) {
        try {
            return clangd.start(project, restarter(project));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Restarts and waits until the event thread has done it. */
    private void restart() throws Exception {
        clangd.restart();
        SwingUtilities.invokeAndWait(() -> { });
    }

    private long count(String prefix) {
        synchronized (events) {
            return events.stream().filter(e -> e.startsWith(prefix)).count();
        }
    }

    @Test
    void allProjectsShareOneProcess() {
        assertSame(start(first), start(second));
        assertEquals(1, processes.size());
        assertEquals(LSPServerState.RUNNING, clangd.getState());
    }

    @Test
    void concurrentRequestsStartOneProcess() throws InterruptedException {
        launchMillis = 100;
        Thread other = new Thread(() -> start(second));
        other.start();
        start(first);
        other.join();

        assertEquals(1, processes.size());
    }

    @Test
    void restartRestartsTheServerOfEveryProject() throws Exception {
        LanguageServerDescription old = start(first);
        start(second);
        Thread oldWatcher = clangd.watcher();

        restart();
        oldWatcher.join();

        assertEquals(2, count("restart "));
        assertEquals(2, count("ensure "));
        assertEquals(2, processes.size());
        assertFalse(processes.get(0).isAlive());
        assertTrue(processes.get(1).isAlive());
        assertNotSame(old, start(first));
        assertEquals(LSPServerState.RUNNING, clangd.getState());
        assertEquals(0, count("clangd "), events.toString());
    }

    /** Typing, or a worker of the client which formats the line. */
    @Test
    void aChangeOfAnOpenDocumentDuringARestartDoesNotDeadlock() throws Exception {
        start(first);
        CountDownLatch changing = new CountDownLatch(1);
        document.addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                // the document is write locked, and the listener of the client wants its lock
                changing.countDown();
                sleep(100);
                synchronized (clientLock) {
                    events.add("changed");
                }
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
            }
        });
        Thread writer = new Thread(() -> {
            try {
                document.insertString(0, "x", null);
            } catch (BadLocationException e) {
                throw new IllegalStateException(e);
            }
        });
        writer.start();
        changing.await();

        restart();
        writer.join();

        assertEquals(1, count("changed"));
        assertEquals(1, count("restart "));
    }

    @Test
    void aClosedProjectIsForgottenByTheClientEvenAfterItsCollection() throws Exception {
        WeakReference<Project> collected = startCollectableProject();
        for (int i = 0; i < 100 && collected.get() != null; i++) {
            System.gc();
            sleep(10);
        }
        assertNull(collected.get());

        restart();

        assertEquals(List.of("restart third"), events);
    }

    private WeakReference<Project> startCollectableProject() throws IOException {
        Project project = new FakeProject(FileUtil.createMemoryFileSystem().getRoot().createFolder("third"));
        start(project);
        return new WeakReference<>(project);
    }

    @Test
    void aFailedRestartKeepsItsState() throws Exception {
        start(first);
        Thread oldWatcher = clangd.watcher();
        options.setClangdExecutable(new File("no-such-clangd"));

        restart();
        oldWatcher.join();

        assertEquals(LSPServerState.MISCONFIGURED, clangd.getState());
        assertTrue(events.contains("failed first"));
        assertFalse(processes.get(0).isAlive());
    }

    @Test
    void afterARestartTheSameFailureIsToldAgain() throws Exception {
        options.setClangdExecutable(new File("no-such-clangd"));
        assertThrows(UncheckedIOException.class, () -> start(first));

        restart();

        assertEquals(2, count("clangd cannot be run"));
    }

    @Test
    void restartWithoutProjectsStartsNothing() throws Exception {
        restart();

        assertEquals(List.of(), events);
        assertEquals(0, processes.size());
    }

    @Test
    void anEarlyErrorExitIsTold() throws InterruptedException {
        start(first);
        Thread watcher = clangd.watcher();

        processes.get(0).end(1);
        watcher.join();

        assertEquals(LSPServerState.ERROR, clangd.getState());
        assertEquals(List.of("clangd stopped with exit code 1"), events);
        start(first);
        assertEquals(2, processes.size());
    }
}
