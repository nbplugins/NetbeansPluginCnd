/*
 * Copyright 2026 nbplugins contributors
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
package io.github.nbplugins.cnd.nbm.installer;

import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.modules.InstalledFileLocator;
import org.openide.modules.ModuleInstall;
import org.openide.util.SharedClassObject;

/**
 * The single installer of the plugin module: forwards the lifecycle events to the
 * installers of the upstream CND modules bundled into it.
 */
public final class CndInstaller extends ModuleInstall {

    private static final Logger LOG = Logger.getLogger(CndInstaller.class.getName());

    /**
     * Opens the terminal API to the debugger and the options API to the formatting
     * settings before any class of these is loaded.
     */
    @Override
    public void validate() {
        try {
            FriendAccess.befriend(CndInstaller.class,
                    "org.netbeans.lib.terminalemulator",
                    "org.netbeans.modules.terminal",
                    "org.netbeans.modules.terminal.nb",
                    "org.netbeans.modules.options.editor");
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // the rest of the plugin works without them
            LOG.log(Level.WARNING, "No access to friend APIs: the C/C++ debugger and formatting options will not work", ex);
        }
    }

    /**
     * Makes the run wrapper script executable: the NBM is built without the list of
     * executable files, so the IDE unpacks the script as a plain file.
     */
    @Override
    public void restored() {
        File script = InstalledFileLocator.getDefault().locate("bin/dorun.sh", "io.github.nbplugins.cnd", false);
        if (script == null) {
            LOG.warning("bin/dorun.sh is missing: C/C++ projects cannot be configured or run");
        } else if (!script.canExecute() && !script.setExecutable(true, false)) {
            LOG.log(Level.WARNING, "Cannot make {0} executable", script);
        }
    }

    /** Lets the toolchain support and the debugger know that the IDE is shutting down. */
    @Override
    public void close() {
        SharedClassObject.findObject(org.netbeans.modules.cnd.toolchain.Installer.class, true).close();
        SharedClassObject.findObject(org.netbeans.modules.cnd.debugger.common2.DbgGuiModule.class, true).close();
    }
}
