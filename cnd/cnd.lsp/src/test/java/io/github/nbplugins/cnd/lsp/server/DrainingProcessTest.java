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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(value = 30, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class DrainingProcessTest {

    /** Ends when its input is closed, if it is willing to. */
    private static final class FakeServer extends Process {

        private final CountDownLatch inputClosed = new CountDownLatch(1);
        private final CountDownLatch ended = new CountDownLatch(1);
        private final InputStream answers = new ByteArrayInputStream(new byte[] {42});
        private final boolean endsWithItsInput;
        private volatile boolean killed;
        /** Whether a blocked write keeps the input from being closed. */
        private volatile boolean stopsReading;

        FakeServer(boolean endsWithItsInput) {
            this.endsWithItsInput = endsWithItsInput;
        }

        @Override
        public OutputStream getOutputStream() {
            return new OutputStream() {
                @Override
                public void write(int b) {
                }

                @Override
                public void close() throws IOException {
                    if (stopsReading) {
                        try {
                            ended.await();
                        } catch (InterruptedException e) {
                            throw new IOException(e);
                        }
                    }
                    inputClosed.countDown();
                    if (endsWithItsInput) {
                        ended.countDown();
                    }
                }
            };
        }

        @Override
        public InputStream getInputStream() {
            return answers;
        }

        @Override
        public InputStream getErrorStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public int waitFor() throws InterruptedException {
            ended.await();
            return 0;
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
            return 0;
        }

        /** Like a busy clangd, which only a forced kill stops at once. */
        @Override
        public void destroy() {
        }

        @Override
        public Process destroyForcibly() {
            killed = true;
            ended.countDown();
            return this;
        }
    }

    @Test
    void destroyClosesTheInputAndLeavesTheAnswersReadable() throws Exception {
        FakeServer server = new FakeServer(true);
        Process process = new DrainingProcess(server, Duration.ofSeconds(20));

        process.destroy();

        server.inputClosed.await();
        assertEquals(42, process.getInputStream().read());
        process.waitFor();
        assertTrue(!server.killed);
    }

    @Test
    void destroyDoesNotWaitForAServerWhichStopsReading() throws Exception {
        FakeServer server = new FakeServer(false);
        server.stopsReading = true;
        Process process = new DrainingProcess(server, Duration.ofMillis(10));

        process.destroy();
        process.waitFor();

        assertTrue(server.killed);
    }

    @Test
    void aServerWhichStaysIsKilled() throws Exception {
        FakeServer server = new FakeServer(false);
        Process process = new DrainingProcess(server, Duration.ofMillis(10));

        process.destroy();
        process.waitFor();

        assertTrue(server.killed);
    }
}
