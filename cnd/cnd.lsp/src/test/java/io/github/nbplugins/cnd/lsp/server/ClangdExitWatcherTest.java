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

import java.io.InputStream;
import java.io.OutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClangdExitWatcherTest {

    /** A process which ends either before or after the start time. */
    private static final class FakeProcess extends Process {

        private final int exitCode;
        private final boolean early;

        FakeProcess(int exitCode, boolean early) {
            this.exitCode = exitCode;
            this.early = early;
        }

        @Override
        public boolean waitFor(long timeout, TimeUnit unit) {
            return early;
        }

        @Override
        public int waitFor() {
            return exitCode;
        }

        @Override
        public int exitValue() {
            return exitCode;
        }

        @Override
        public OutputStream getOutputStream() {
            return OutputStream.nullOutputStream();
        }

        @Override
        public InputStream getInputStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public InputStream getErrorStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public void destroy() {
        }
    }

    private final List<String> reports = new ArrayList<>();

    private ClangdExitWatcher watcher(int exitCode, boolean early) {
        return new ClangdExitWatcher(new FakeProcess(exitCode, early), Duration.ofSeconds(1),
                new ClangdExitWatcher.Listener() {
            @Override
            public void running() {
                reports.add("running");
            }

            @Override
            public void exited(int code, boolean failed) {
                reports.add(code + " " + failed);
            }
        });
    }

    @Test
    void earlyErrorExitIsAFailure() {
        watcher(127, true).run();
        assertEquals(List.of("127 true"), reports);
    }

    @Test
    void earlyNormalExitIsNoFailure() {
        watcher(0, true).run();
        assertEquals(List.of("0 false"), reports);
    }

    @Test
    void afterTheStartTimeTheStartHasSucceededAndAnExitIsNoFailure() {
        watcher(1, false).run();
        assertEquals(List.of("running", "1 false"), reports);
    }

    @Test
    void expectedExitIsNoFailure() {
        ClangdExitWatcher watcher = watcher(143, true);
        watcher.expectExit();
        watcher.run();
        assertEquals(List.of("143 false"), reports);
    }
}
