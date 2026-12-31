/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
/*
 * Modifications Copyright 2026 nbplugins contributors
 */

package io.github.nbplugins.cnd.utils.ui.chooser;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import javax.swing.Icon;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileView;
import org.netbeans.modules.cnd.utils.ui.FileChooser;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;
import org.openide.filesystems.FileSystem;
import org.openide.util.Exceptions;
import org.openide.util.ImageUtilities;
import org.openide.util.RequestProcessor;

/**
 * File choosers of the local file system. The host arguments are kept from the
 * remote-aware original; the only host is the local one.
 *
 * Based on {@code org.netbeans.modules.cnd.api.remote.ui.RemoteFileChooserUtil}
 * (apache/netbeans, branch cnd).
 */
public final class LocalFileChooserUtil {

    private static final RequestProcessor RP = new RequestProcessor("LocalFileChooser"); //NOI18N

    private LocalFileChooserUtil() {
    }

    public static JFileChooser createFileChooser(FileSystem fs,
            String titleText, String buttonText, int mode, FileFilter[] filters,
            String initialPath, boolean useParent) {
        return createFileChooser((ExecutionEnvironment) null, titleText, buttonText, mode, filters, initialPath, useParent);
    }

    public static JFileChooser createFileChooser(ExecutionEnvironment execEnv,
            String titleText, String buttonText, int mode, FileFilter[] filters,
            String initialPath, boolean useParent) {
        JFileChooser fileChooser = createFileChooser(initialPath);
        configure(fileChooser, titleText, buttonText, mode, filters);
        return fileChooser;
    }

    /**
     * Use this method when the calculation of the initial path can take a long time.
     *
     * @param initialPath invoked in a background thread
     */
    public static JFileChooser createFileChooser(ExecutionEnvironment execEnv,
            String titleText, String buttonText, int mode, FileFilter[] filters,
            Callable<String> initialPath, boolean useParent) {
        JFileChooser fileChooser = createFileChooser();
        configure(fileChooser, titleText, buttonText, mode, filters);
        RP.post(() -> {
            try {
                String path = initialPath.call();
                SwingUtilities.invokeLater(() -> show(fileChooser, path));
            } catch (Exception ex) {
                Exceptions.printStackTrace(ex);
            }
        });
        return fileChooser;
    }

    private static void configure(JFileChooser fileChooser,
            String titleText, String buttonText, int mode, FileFilter[] filters) {
        fileChooser.setApproveButtonText(buttonText);
        fileChooser.setDialogTitle(titleText);
        fileChooser.setFileSelectionMode(mode);
        if (filters != null) {
            for (FileFilter filter : filters) {
                fileChooser.addChoosableFileFilter(filter);
            }
            fileChooser.setFileFilter(filters[0]);
        }
    }

    public static JFileChooser createFileChooser() {
        return createFileChooser((String) null);
    }

    /**
     * @param initialPath the directory to show, or the file to select
     */
    public static JFileChooser createFileChooser(String initialPath) {
        JFileChooser fileChooser = new JFileChooser() {
            @Override
            public File getSelectedFile() {
                File result = super.getSelectedFile();
                return result == null ? getCurrentDirectory() : result;
            }
        };
        fileChooser.setFileHidingEnabled(false);
        show(fileChooser, initialPath);
        return fileChooser;
    }

    private static void show(JFileChooser fileChooser, String initialPath) {
        if (initialPath != null && !initialPath.isEmpty()) {
            File file = new File(initialPath);
            if (file.isDirectory()) {
                fileChooser.setCurrentDirectory(file);
            } else {
                fileChooser.setCurrentDirectory(file.getParentFile());
                if (file.isFile()) {
                    fileChooser.setSelectedFile(file);
                }
            }
        }
    }

    public static JFileChooser createProjectChooser(ExecutionEnvironment execEnv,
            String titleText, String description, String buttonText, String initialPath) {
        JFileChooser fileChooser = createFileChooser(execEnv,
                titleText, buttonText, JFileChooser.DIRECTORIES_ONLY, null, initialPath, true);
        fileChooser.setFileView(new ProjectSelectionFileView(fileChooser));
        return fileChooser;
    }

    /**
     * @return the folder last used for selecting files, or {@code null}
     */
    public static String getCurrentChooserFile(String key, ExecutionEnvironment env) {
        return getCurrentChooserFile(env);
    }

    public static String getCurrentChooserFile(ExecutionEnvironment env) {
        File file = FileChooser.getCurrentChooserFile();
        return file == null ? null : file.getPath();
    }

    public static void setCurrentChooserFile(String key, String path, ExecutionEnvironment env) {
        setCurrentChooserFile(path, env);
    }

    public static void setCurrentChooserFile(String path, ExecutionEnvironment env) {
        if (path != null) {
            FileChooser.setCurrentChooserFile(new File(path));
        }
    }

    private static final class ProjectSelectionFileView extends FileView implements Runnable {

        private final JFileChooser chooser;
        private final Map<File, Icon> knownProjectIcons = new HashMap<>();
        private final RequestProcessor.Task task = new RequestProcessor("ProjectIconFileView").create(this); //NOI18N
        private File lookingForIcon;

        ProjectSelectionFileView(JFileChooser chooser) {
            this.chooser = chooser;
        }

        @Override
        public Icon getIcon(File f) {
            if (f.isDirectory() && // #173958: do not call ProjectManager.isProject now, could block
                    !f.toString().matches("/[^/]+") && // Unix: /net, /proc, etc. //NOI18N
                    f.getParentFile() != null) { // do not consider drive roots
                synchronized (this) {
                    Icon icon = knownProjectIcons.get(f);
                    if (icon != null) {
                        return icon;
                    } else if (lookingForIcon == null) {
                        lookingForIcon = f;
                        // Only calculate one at a time. When the view refreshes, the next
                        // unknown icon should trigger the task to be reloaded.
                        task.schedule(20);
                    }
                }
            }
            return chooser.getFileSystemView().getSystemIcon(f);
        }

        @Override
        public void run() {
            Icon icon = chooser.getFileSystemView().getSystemIcon(lookingForIcon);
            if (new File(lookingForIcon, "nbproject/project.xml").exists() //NOI18N
                    && new File(lookingForIcon, "nbproject/configurations.xml").exists()) { //NOI18N
                icon = ImageUtilities.loadImageIcon("org/netbeans/modules/cnd/makeproject/resources/makeProject.gif", true); // NOI18N
            }
            synchronized (this) {
                knownProjectIcons.put(lookingForIcon, icon);
                lookingForIcon = null;
            }
            chooser.repaint();
        }
    }
}
