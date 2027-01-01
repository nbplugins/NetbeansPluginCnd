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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A language server process which answers its pending requests before it ends.
 * <p>
 * {@link Process#destroy()} also closes the stream of the answers, so a request
 * which the server has not answered yet stays pending for ever, and with it the
 * thread of {@code lsp.client} which waits for it. Here {@code destroy} only
 * closes the input of the server, which then answers and ends by itself. A
 * server which is still there after a long time is taken for stuck and killed
 * forcibly: clangd answers a termination signal by ending in its own time.
 */
final class DrainingProcess extends Process {

    private static final Logger LOG = Logger.getLogger(DrainingProcess.class.getName());

    private final Process process;
    private final Duration patience;
    private boolean destroyed;

    DrainingProcess(Process process, Duration patience) {
        this.process = process;
        this.patience = patience;
    }

    @Override
    public synchronized void destroy() {
        if (destroyed) {
            return;
        }
        destroyed = true;
        start(this::killIfItStays, "clangd killer"); // NOI18N
        // closing waits for a write which the server does not read, maybe for ever
        start(this::closeInput, "clangd input closer"); // NOI18N
    }

    private static void start(Runnable task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void closeInput() {
        try {
            process.getOutputStream().close();
        } catch (IOException e) {
            LOG.log(Level.FINE, "Cannot close the input of the server", e);
        }
    }

    private void killIfItStays() {
        try {
            if (!process.waitFor(patience.toNanos(), TimeUnit.NANOSECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            process.destroyForcibly();
        }
    }

    @Override
    public OutputStream getOutputStream() {
        return process.getOutputStream();
    }

    @Override
    public InputStream getInputStream() {
        return process.getInputStream();
    }

    @Override
    public InputStream getErrorStream() {
        return process.getErrorStream();
    }

    @Override
    public int waitFor() throws InterruptedException {
        return process.waitFor();
    }

    @Override
    public boolean waitFor(long timeout, TimeUnit unit) throws InterruptedException {
        return process.waitFor(timeout, unit);
    }

    @Override
    public int exitValue() {
        return process.exitValue();
    }

    @Override
    public boolean isAlive() {
        return process.isAlive();
    }
}
