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

import java.io.File;
import java.util.function.Function;
import org.netbeans.api.options.OptionsDisplayer;
import org.openide.awt.Notification;
import org.openide.awt.NotificationDisplayer;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle.Messages;

/**
 * Tells the user that there is no code assistance because clangd does not work.
 * A click opens the settings of clangd. A message is not repeated until
 * {@link #reset()}; a different one replaces it.
 */
@Messages({
    "ClangdNotification.notFound=clangd was not found",
    "# {0} - path of the executable",
    "ClangdNotification.cannotRun=clangd cannot be run: {0}",
    "# {0} - reason",
    "ClangdNotification.cannotStart=clangd cannot be started: {0}",
    "# {0} - exit code",
    "ClangdNotification.exited=clangd stopped with exit code {0}",
    "ClangdNotification.details=Code completion and error marks are unavailable. Click to set the path."
})
public final class ClangdNotification {

    private static final ClangdNotification INSTANCE = new ClangdNotification(ClangdNotification::display);

    /** Shows a message and returns what removes it. */
    private final Function<String, Runnable> presenter;
    private String shown;
    private Runnable dismiss;

    /**
     * @param presenter shows a message and returns what removes it
     */
    public ClangdNotification(Function<String, Runnable> presenter) {
        this.presenter = presenter;
    }

    public static ClangdNotification getInstance() {
        return INSTANCE;
    }

    /**
     * There is no usable executable.
     *
     * @param clangd the configured executable, or {@code null} if none is
     * configured and there is none on the {@code PATH}
     */
    public void misconfigured(File clangd) {
        show(clangd == null
                ? Bundle.ClangdNotification_notFound()
                : Bundle.ClangdNotification_cannotRun(clangd.getAbsolutePath()));
    }

    /** The process could not be created. */
    public void cannotStart(String reason) {
        show(Bundle.ClangdNotification_cannotStart(reason));
    }

    /** The process has ended with an error right after its start. */
    public void exited(int exitCode) {
        show(Bundle.ClangdNotification_exited(String.valueOf(exitCode)));
    }

    /** Removes the message, so that the next failure is told again. */
    public synchronized void reset() {
        if (dismiss != null) {
            dismiss.run();
        }
        dismiss = null;
        shown = null;
    }

    private synchronized void show(String title) {
        if (!title.equals(shown)) {
            reset();
            shown = title;
            dismiss = presenter.apply(title);
        }
    }

    private static Runnable display(String title) {
        Notification notification = NotificationDisplayer.getDefault().notify(title,
                ImageUtilities.loadImageIcon("org/netbeans/modules/cnd/lsp/makeproject/ui/resources/clangd.llvm.org.png", false), // NOI18N
                Bundle.ClangdNotification_details(),
                // See LSPServerOptionsPanelController for location/id
                event -> OptionsDisplayer.getDefault().open("CPlusPlus/clangd"), // NOI18N
                NotificationDisplayer.Priority.HIGH);
        return notification::clear;
    }
}
