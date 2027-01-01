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

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Watches a clangd process. It tells when the start has succeeded, that is the
 * process still runs after the start time, and whether its end is a failure: an
 * error exit before that, which nobody has asked for.
 */
public final class ClangdExitWatcher extends Thread {

    /** Receives what happens to the watched process. */
    public interface Listener {

        /** The process still runs after the start time. */
        void running();

        /**
         * @param exitCode the exit code of the process
         * @param failed whether clangd has failed to work
         */
        void exited(int exitCode, boolean failed);
    }

    private final Process process;
    private final Duration startTime;
    private final Listener listener;
    private volatile boolean exitExpected;

    /**
     * @param process the process, which has just been started
     * @param startTime how long the process has to run for a successful start
     * @param listener is called from this thread
     */
    public ClangdExitWatcher(Process process, Duration startTime, Listener listener) {
        super("clangd process watcher"); // NOI18N
        this.process = process;
        this.startTime = startTime;
        this.listener = listener;
    }

    /** Tells that the process is going to be stopped on purpose. */
    public void expectExit() {
        exitExpected = true;
    }

    @Override
    public void run() {
        try {
            // returns at once if the process has ended already
            boolean early = process.waitFor(startTime.toNanos(), TimeUnit.NANOSECONDS);
            if (!early) {
                listener.running();
            }
            int exitCode = process.waitFor();
            listener.exited(exitCode, early && exitCode != 0 && !exitExpected);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
