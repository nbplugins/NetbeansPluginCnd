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
package org.netbeans.modules.cnd.lsp.server;

import io.github.nbplugins.cnd.lsp.notification.ClangdNotification;
import io.github.nbplugins.cnd.lsp.server.ClangdExitWatcher;
import java.io.File;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.time.Duration;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.event.SwingPropertyChangeSupport;
import org.netbeans.modules.lsp.client.spi.LanguageServerProvider.LanguageServerDescription;
import org.netbeans.modules.lsp.client.spi.ServerRestarter;

/**
 * The unique instance of the clangd LSP server, serving many projects at once.
 *
 * @author antonio
 */
public final class ClangdProcess {

    private static final Logger LOG = Logger.getLogger(ClangdProcess.class.getName());

    private static final ClangdProcess INSTANCE = new ClangdProcess();

    /**
     * Returns the ClangdProcess shared among different Projects.
     *
     * @return The running instance of ClangdProcess, or null.
     */
    public static final ClangdProcess getInstance() {
        return INSTANCE;
    }

    public static final String PROP_STATE = "state"; // NOI18N

    /** An error exit this soon after the start means that clangd does not work. */
    private static final Duration START_TIME = Duration.ofSeconds(10);

    private final SwingPropertyChangeSupport propertyChangeSupport;
    private Process process;
    private LanguageServerDescription languageServerDescription;
    private LSPServerState serverState;
    private ServerRestarter serverRestarter;
    private ClangdExitWatcher processWatcher;

    private ClangdProcess() {
        this.propertyChangeSupport = new SwingPropertyChangeSupport(this, true);
        this.serverState = LSPServerState.STOPPED;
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
        ClangdOptions options = ClangdOptions.load();
        File clangd = options.getClangdExecutable();
        ArrayList<String> commands = new ArrayList<>();
        commands.add(clangd.getAbsolutePath());
        commands.add("--clang-tidy"); // NOI18N
        commands.add("--completion-style=detailed"); // NOI18N
        commands.add("--offset-encoding=utf-8"); // NOI18N
        commands.addAll(options.getCommandLineOptions());
        return commands.toArray(new String[commands.size()]);
    }

    public void start(ServerRestarter serverRestarter) throws IOException {
        this.serverRestarter = serverRestarter;
        if (this.process != null && this.process.isAlive() && serverRestarter != null) {
            this.processWatcher.expectExit();
            fireStateChange(LSPServerState.STOPPED);
            serverRestarter.restart();
        }
        ClangdOptions options = ClangdOptions.load();
        if (options.isMisconfigured()) {
            fireStateChange(LSPServerState.MISCONFIGURED);
            File clangd = options.getClangdExecutable();
            ClangdNotification.getInstance().misconfigured(clangd);
            throw new IOException(String.format("Cannot execute clangd at path: %s", clangd == null ? "[NOT SET]" : clangd.getAbsolutePath()));
        } else {
            if (this.serverState == LSPServerState.MISCONFIGURED) {
                ClangdNotification.getInstance().reset();
            }
            fireStateChange(LSPServerState.STOPPED);
        }
        String[] commands = getCommands();
        try {
            ProcessBuilder processBuilder = new ProcessBuilder(commands);
            File logFile = options.getLogFile();
            if (logFile != null) {
                processBuilder.redirectError(logFile);
            } else {
                processBuilder.redirectError(Redirect.INHERIT);
            }
            this.process = processBuilder.start();
            LOG.log(Level.INFO, String.format("Started clangd with arguments: %s",
                    String.join(" ", commands)));
            this.languageServerDescription = LanguageServerDescription.create(process.getInputStream(), process.getOutputStream(), process);
            fireStateChange(LSPServerState.RUNNING);
            watch(this.process);
        } catch (Throwable e) {
            LOG.log(Level.SEVERE, String.format("Failed to start LSP Server: %s:%s",
                    e.getMessage(), e.getClass().getName()), e);
            fireStateChange(LSPServerState.ERROR);
            ClangdNotification.getInstance().cannotStart(e.getMessage());
            throw e;
        }
    }

    private void watch(Process started) {
        this.processWatcher = new ClangdExitWatcher(started, START_TIME, new ClangdExitWatcher.Listener() {
            @Override
            public void running() {
                // a message about an earlier failure is out of date
                if (started == process) {
                    ClangdNotification.getInstance().reset();
                }
            }

            @Override
            public void exited(int exitCode, boolean failed) {
                LOG.log(Level.INFO, "clangd process exited with code {0}", exitCode);
                // an older process must not change the state of its successor
                if (started == process) {
                    fireStateChange(failed ? LSPServerState.ERROR : LSPServerState.STOPPED);
                    if (failed) {
                        ClangdNotification.getInstance().exited(exitCode);
                    }
                }
            }
        });
        this.processWatcher.start();
    }

    public LanguageServerDescription getLanguageServerDescription() {
        return languageServerDescription;
    }

    /**
     * Only LSPServerSupport is expected to be a listener of this class. Other
     * objects should listen to LSPServerSupport in the project's lookup.
     *
     * @param propertyChangeListener
     */
    void addPropertyChangeListener(LSPServerSupport propertyChangeListener) {
        propertyChangeSupport.addPropertyChangeListener(propertyChangeListener);
    }

    /**
     * Only LSPServerSupport is expected to be a listener of this class. Other
     * objects should listen to LSPServerSupport in the project's lookup.
     *
     * @param propertyChangeListener
     */
    void removePropertyChangeListener(LSPServerSupport propertyChangeListener) {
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

    /** Restarts clangd on a request of the user, who is told again if it fails. */
    public void restart() {
        ClangdNotification.getInstance().reset();
        try {
            // start() asks the client to restart only if the old process is alive
            if (this.process != null && !this.process.isAlive() && this.serverRestarter != null) {
                this.serverRestarter.restart();
            }
            start(this.serverRestarter);
        } catch (IOException ex) {
            // the user has been told by a notification
            LOG.log(Level.INFO, "Cannot restart clangd", ex);
        }
    }

}
