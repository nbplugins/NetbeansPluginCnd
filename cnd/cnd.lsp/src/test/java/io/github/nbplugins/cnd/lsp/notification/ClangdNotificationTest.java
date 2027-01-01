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
package io.github.nbplugins.cnd.lsp.notification;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClangdNotificationTest {

    private final List<String> events = new ArrayList<>();

    private final ClangdNotification notification = new ClangdNotification(title -> {
        events.add("+ " + title);
        return () -> events.add("- " + title);
    });

    @Test
    void theSameFailureIsToldOnce() {
        notification.misconfigured(null);
        notification.misconfigured(null);
        assertEquals(List.of("+ clangd was not found"), events);
    }

    @Test
    void anotherFailureReplacesTheMessage() {
        notification.misconfigured(null);
        notification.exited(127);
        assertEquals(List.of("+ clangd was not found", "- clangd was not found",
                "+ clangd stopped with exit code 127"), events);
    }

    @Test
    void afterResetTheFailureIsToldAgain() {
        notification.cannotStart("no log directory");
        notification.reset();
        notification.cannotStart("no log directory");
        String title = "clangd cannot be started: no log directory";
        assertEquals(List.of("+ " + title, "- " + title, "+ " + title), events);
    }
}
