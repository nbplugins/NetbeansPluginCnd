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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClangdExitWatcherTest {

    /** A process which has ended before anybody looked at it. */
    private static final class EndedProcess extends Process {

        private final int exitCode;

        EndedProcess(int exitCode) {
            this.exitCode = exitCode;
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

    private ClangdExitWatcher watcher(int exitCode, Duration startTime) {
        return new ClangdExitWatcher(new EndedProcess(exitCode), startTime,
                (code, failed) -> reports.add(code + " " + failed));
    }

    @Test
    void earlyErrorExitIsAFailure() {
        watcher(127, Duration.ofMinutes(1)).run();
        assertEquals(List.of("127 true"), reports);
    }

    @Test
    void normalExitIsNoFailure() {
        watcher(0, Duration.ofMinutes(1)).run();
        assertEquals(List.of("0 false"), reports);
    }

    @Test
    void lateErrorExitIsNoFailure() {
        watcher(1, Duration.ZERO).run();
        assertEquals(List.of("1 false"), reports);
    }

    @Test
    void expectedExitIsNoFailure() {
        ClangdExitWatcher watcher = watcher(143, Duration.ofMinutes(1));
        watcher.expectExit();
        watcher.run();
        assertEquals(List.of("143 false"), reports);
    }
}
