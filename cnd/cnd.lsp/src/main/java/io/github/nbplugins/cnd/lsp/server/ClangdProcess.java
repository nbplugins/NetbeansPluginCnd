/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
/*
 * Modifications Copyright 2027 nbplugins contributors
 */
package io.github.nbplugins.cnd.lsp.server;

import io.github.nbplugins.cnd.lsp.notification.ClangdNotification;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.lang.ref.WeakReference;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.swing.event.SwingPropertyChangeSupport;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.EditorRegistry;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ui.OpenProjects;
import org.netbeans.modules.cnd.lsp.server.ClangdOptions;
import org.netbeans.modules.cnd.lsp.server.LSPServerState;
import org.netbeans.modules.cnd.utils.MIMENames;
import org.netbeans.modules.lsp.client.LSPBindings;
import org.netbeans.modules.lsp.client.spi.LanguageServerProvider.LanguageServerDescription;
import org.netbeans.modules.lsp.client.spi.ServerRestarter;

/**
 * The unique instance of the clangd LSP server, serving many projects at once.
 * <p>
 * The process is started only when {@code lsp.client} asks for it. A restart
 * stops the process, makes the client forget the servers of all projects and
 * asks it for them again.
 * <p>
 * The client calls {@link #start} holding its lock, so the lock of this object
 * is always taken after that one.
 * <p>
 * Based on {@code org.netbeans.modules.cnd.lsp.server.ClangdProcess}
 * (apache/netbeans, branch cnd).
 *
 * @author antonio
 */
public final class ClangdProcess {

    /** What a restart needs from {@code lsp.client}. */
    interface Client {

        /** The lock which the client holds while it starts a server. */
        Object lock();

        /** The documents which the client reads while it holds its lock. */
        List<Document> openDocuments();

        /** Asks for the server of the project, unless the project is closed. */
        void ensureRunning(Project project);
    }

    /** Creates the process. */
    interface Launcher {

        Process launch(ProcessBuilder processBuilder) throws IOException;
    }

    private static final class LspClient implements Client {

        @Override
        public Object lock() {
            return LSPBindings.class;
        }

        @Override
        public List<Document> openDocuments() {
            return EditorRegistry.componentList().stream()
                    .map(JTextComponent::getDocument)
                    .distinct()
                    .toList();
        }

        @Override
        public void ensureRunning(Project project) {
            if (OpenProjects.getDefault().isProjectOpen(project)) {
                // one server handles all the C/C++ types
                LSPBindings.ensureServerRunning(project, MIMENames.CPLUSPLUS_MIME_TYPE);
            }
        }
    }

    /**
     * The restarter outlives the project: the client keeps what it knows about a
     * closed project, also that it has given up on its server.
     */
    private static final class Registration {

        private final WeakReference<Project> project;
        private final ServerRestarter restarter;

        Registration(Project project, ServerRestarter restarter) {
            this.project = new WeakReference<>(project);
            this.restarter = restarter;
        }
    }

    private static final Logger LOG = Logger.getLogger(ClangdProcess.class.getName());

    private static final ClangdProcess INSTANCE = new ClangdProcess(ClangdOptions::load,
            ProcessBuilder::start, new LspClient(), ClangdNotification.getInstance());

    /**
     * Returns the ClangdProcess shared among different Projects.
     *
     * @return The running instance of ClangdProcess, or null.
     */
    public static ClangdProcess getInstance() {
        return INSTANCE;
    }

    public static final String PROP_STATE = "state"; // NOI18N

    /**
     * How long a stopped clangd may take to answer its pending requests, which
     * may be minutes for heavy C++. Waiting costs nothing: it ends by itself.
     */
    private static final Duration STOP_TIME = Duration.ofMinutes(10);

    /** An error exit this soon after the start means that clangd does not work. */
    private static final Duration START_TIME = Duration.ofSeconds(10);

    private final Supplier<ClangdOptions> options;
    private final Launcher launcher;
    private final Client client;
    private final ClangdNotification notification;
    private final SwingPropertyChangeSupport propertyChangeSupport;
    /** The client remembers a server by the directory of its project. */
    private final Map<URI, Registration> registrations = new HashMap<>();
    private Process process;
    private LanguageServerDescription languageServerDescription;
    private volatile LSPServerState serverState = LSPServerState.STOPPED;
    private ClangdExitWatcher processWatcher;

    ClangdProcess(Supplier<ClangdOptions> options, Launcher launcher, Client client,
            ClangdNotification notification) {
        this.options = options;
        this.launcher = launcher;
        this.client = client;
        this.notification = notification;
        this.propertyChangeSupport = new SwingPropertyChangeSupport(this, true);
    }

    /**
     * Returns the state of clangd.
     *
     * @return The state of the clangd process.
     */
    public LSPServerState getState() {
        return serverState;
    }

    public String[] getCommands() {
        return commands(options.get());
    }

    private static String[] commands(ClangdOptions options) {
        ArrayList<String> commands = new ArrayList<>();
        commands.add(options.getClangdExecutable().getAbsolutePath());
        commands.add("--clang-tidy"); // NOI18N
        commands.add("--completion-style=detailed"); // NOI18N
        commands.add("--offset-encoding=utf-8"); // NOI18N
        commands.addAll(options.getCommandLineOptions());
        return commands.toArray(new String[commands.size()]);
    }

    /**
     * Gives the running server to a project, starting one if there is none.
     *
     * @param project the project which the client asks for
     * @param restarter makes the client forget the server of the project
     * @return the server
     * @throws IOException if clangd cannot be started; the user has been told
     */
    public synchronized LanguageServerDescription start(Project project, ServerRestarter restarter)
            throws IOException {
        registrations.put(project.getProjectDirectory().toURI(), new Registration(project, restarter));
        if (process != null && process.isAlive()) {
            return languageServerDescription;
        }
        ClangdOptions current = options.get();
        if (current.isMisconfigured()) {
            fireStateChange(LSPServerState.MISCONFIGURED);
            File clangd = current.getClangdExecutable();
            notification.misconfigured(clangd);
            throw new IOException(String.format("Cannot execute clangd at path: %s", clangd == null ? "[NOT SET]" : clangd.getAbsolutePath()));
        }
        if (serverState == LSPServerState.MISCONFIGURED) {
            notification.reset();
        }
        fireStateChange(LSPServerState.STOPPED);
        String[] commands = commands(current);
        try {
            ProcessBuilder processBuilder = new ProcessBuilder(commands);
            File logFile = current.getLogFile();
            if (logFile != null) {
                processBuilder.redirectError(logFile);
            } else {
                processBuilder.redirectError(Redirect.INHERIT);
            }
            process = new DrainingProcess(launcher.launch(processBuilder), STOP_TIME);
            LOG.log(Level.INFO, String.format("Started clangd with arguments: %s",
                    String.join(" ", commands)));
            languageServerDescription = LanguageServerDescription.create(process.getInputStream(), process.getOutputStream(), process);
            fireStateChange(LSPServerState.RUNNING);
            watch(process);
            return languageServerDescription;
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.SEVERE, String.format("Failed to start LSP Server: %s:%s",
                    e.getMessage(), e.getClass().getName()), e);
            fireStateChange(LSPServerState.ERROR);
            notification.cannotStart(e.getMessage());
            throw e;
        }
    }

    private void watch(Process started) {
        processWatcher = new ClangdExitWatcher(started, START_TIME, new ClangdExitWatcher.Listener() {
            @Override
            public void running() {
                succeeded(started);
            }

            @Override
            public void exited(int exitCode, boolean failed) {
                ended(started, exitCode, failed);
            }
        });
        processWatcher.start();
    }

    private synchronized void succeeded(Process started) {
        if (started == process) {
            // a message about an earlier failure is out of date
            notification.reset();
        }
    }

    private synchronized void ended(Process started, int exitCode, boolean failed) {
        LOG.log(Level.INFO, "clangd process exited with code {0}", exitCode);
        // a process which has been stopped must not change the state
        if (started == process) {
            fireStateChange(failed ? LSPServerState.ERROR : LSPServerState.STOPPED);
            if (failed) {
                notification.exited(exitCode);
            }
        }
    }

    /**
     * Restarts clangd for all projects on a request of the user, who is told
     * again if it fails. Returns at once.
     * <p>
     * The client takes the read locks of the open documents while it holds its
     * own lock, and a change of a document takes them in the opposite order. So
     * the restart, on the event thread, locks the documents first.
     */
    public void restart() {
        SwingUtilities.invokeLater(() -> lockDocuments(client.openDocuments().iterator(), this::restartNow));
    }

    private static void lockDocuments(Iterator<Document> documents, Runnable action) {
        if (documents.hasNext()) {
            documents.next().render(() -> lockDocuments(documents, action));
        } else {
            action.run();
        }
    }

    private void restartNow() {
        notification.reset();
        List<Registration> forget;
        // the client cannot ask for a server until the old one is gone
        synchronized (client.lock()) {
            Process old;
            synchronized (this) {
                old = process;
                forget = new ArrayList<>(registrations.values());
                process = null;
                processWatcher = null;
                languageServerDescription = null;
                fireStateChange(LSPServerState.STOPPED);
            }
            for (Registration registration : forget) {
                try {
                    // shuts the server down, while it is still running
                    registration.restarter.restart();
                } catch (RuntimeException e) {
                    LOG.log(Level.INFO, "Cannot shut down clangd", e);
                }
            }
            if (old != null) {
                old.destroy();
            }
        }
        for (Registration registration : forget) {
            Project project = registration.project.get();
            if (project != null) {
                client.ensureRunning(project);
            }
        }
    }

    /** The thread which watches the current process, or {@code null}. */
    synchronized Thread watcher() {
        return processWatcher;
    }

    /**
     * Only LSPServerSupport is expected to be a listener of this class. Other
     * objects should listen to LSPServerSupport in the project's lookup.
     *
     * @param propertyChangeListener
     */
    public void addPropertyChangeListener(PropertyChangeListener propertyChangeListener) {
        propertyChangeSupport.addPropertyChangeListener(propertyChangeListener);
    }

    /**
     * Only LSPServerSupport is expected to be a listener of this class. Other
     * objects should listen to LSPServerSupport in the project's lookup.
     *
     * @param propertyChangeListener
     */
    public void removePropertyChangeListener(PropertyChangeListener propertyChangeListener) {
        propertyChangeSupport.removePropertyChangeListener(propertyChangeListener);
    }

    private void fireStateChange(LSPServerState newState) {
        LSPServerState oldState = this.serverState;
        if (oldState != newState) {
            this.serverState = newState;
            LOG.log(Level.INFO, "Clangd server state changed from {0} to {1}", new Object[] { oldState, newState});
            propertyChangeSupport.firePropertyChange(PROP_STATE, oldState, newState);
        }
    }

}
