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
import java.util.concurrent.atomic.AtomicBoolean;
import org.netbeans.api.options.OptionsDisplayer;
import org.openide.awt.NotificationDisplayer;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle.Messages;

/**
 * Tells the user that there is no code assistance because clangd cannot be run.
 * A click opens the settings of clangd. Shown once per IDE session.
 */
public final class ClangdNotification {

    private static final AtomicBoolean SHOWN = new AtomicBoolean();

    private ClangdNotification() {
    }

    /**
     * Shows the notification unless it has been shown already.
     *
     * @param clangd the executable which cannot be run, or {@code null} if none
     * is configured and there is none on the {@code PATH}
     */
    @Messages({
        "ClangdNotification.notFound=clangd was not found",
        "# {0} - path of the executable",
        "ClangdNotification.cannotRun=clangd cannot be run: {0}",
        "ClangdNotification.details=Code completion and error marks are unavailable. Click to set the path."
    })
    public static void show(File clangd) {
        if (!SHOWN.compareAndSet(false, true)) {
            return;
        }
        String title = clangd == null
                ? Bundle.ClangdNotification_notFound()
                : Bundle.ClangdNotification_cannotRun(clangd.getAbsolutePath());
        NotificationDisplayer.getDefault().notify(title,
                ImageUtilities.loadImageIcon("org/netbeans/modules/cnd/lsp/makeproject/ui/resources/clangd.llvm.org.png", false), // NOI18N
                Bundle.ClangdNotification_details(),
                // See LSPServerOptionsPanelController for location/id
                event -> OptionsDisplayer.getDefault().open("CPlusPlus/clangd"), // NOI18N
                NotificationDisplayer.Priority.HIGH);
    }
}
