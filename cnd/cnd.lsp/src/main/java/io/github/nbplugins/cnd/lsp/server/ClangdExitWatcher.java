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

/**
 * Waits for the end of a clangd process and tells whether it is a failure: an
 * error exit soon after the start, which nobody has asked for.
 */
public final class ClangdExitWatcher extends Thread {

    /** Receives the end of the watched process. */
    public interface Listener {

        /**
         * @param exitCode the exit code of the process
         * @param failed whether clangd has failed to work
         */
        void exited(int exitCode, boolean failed);
    }

    private final Process process;
    private final Duration startTime;
    private final Listener listener;
    private final long started = System.nanoTime();
    private volatile boolean exitExpected;

    /**
     * @param process the process, which has just been started
     * @param startTime how long after the start an error exit is a failure
     * @param listener is called from this thread when the process ends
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
            int exitCode = process.waitFor();
            boolean early = System.nanoTime() - started < startTime.toNanos();
            listener.exited(exitCode, early && exitCode != 0 && !exitExpected);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
