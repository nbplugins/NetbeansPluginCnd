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

package io.github.nbplugins.cnd.discovery.projectimport;

import io.github.nbplugins.cnd.discovery.codeassistance.CodeAssistance;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ui.OpenProjects;
import org.netbeans.modules.cnd.actions.CMakeAction;
import org.netbeans.modules.cnd.actions.QMakeAction;
import org.netbeans.modules.cnd.actions.ShellRunAction;
import org.netbeans.modules.cnd.api.toolchain.CompilerSet;
import org.netbeans.modules.cnd.api.utils.ImportUtils;
import org.netbeans.modules.cnd.builds.CMakeExecSupport;
import org.netbeans.modules.cnd.builds.QMakeExecSupport;
import org.netbeans.modules.cnd.execution.ShellExecSupport;
import org.netbeans.modules.cnd.makeproject.api.MakeArtifact;
import org.netbeans.modules.cnd.makeproject.api.MakeProjectOptions;
import org.netbeans.modules.cnd.makeproject.api.ProjectSupport;
import org.netbeans.modules.cnd.makeproject.api.SourceFolderInfo;
import org.netbeans.modules.cnd.makeproject.api.configurations.ConfigurationDescriptorProvider;
import org.netbeans.modules.cnd.makeproject.api.configurations.Folder;
import org.netbeans.modules.cnd.makeproject.api.configurations.MakeConfiguration;
import org.netbeans.modules.cnd.makeproject.api.configurations.MakeConfigurationDescriptor;
import org.netbeans.modules.cnd.makeproject.api.ui.wizard.WizardConstants;
import org.netbeans.modules.cnd.makeproject.api.wizards.PreBuildSupport;
import org.netbeans.modules.cnd.makeproject.api.wizards.ProjectGenerator;
import org.netbeans.modules.cnd.support.Interrupter;
import org.netbeans.modules.cnd.utils.CndPathUtilities;
import org.netbeans.modules.cnd.utils.FSPath;
import org.netbeans.modules.cnd.utils.MIMENames;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironmentFactory;
import org.netbeans.modules.nativeexecution.api.ExecutionListener;
import org.openide.WizardDescriptor;
import org.openide.awt.StatusDisplayer;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.nodes.Node;
import org.openide.util.Exceptions;
import org.openide.util.NbBundle;
import org.openide.util.RequestProcessor;

/**
 * Creates a make project for existing sources: configures and builds them as the
 * wizard asks and sets up the code model from the build.
 *
 * Based on {@code org.netbeans.modules.cnd.discovery.projectimport.ImportProject} (apache/netbeans, branch cnd).
 */
final class ImportProject implements PropertyChangeListener {

    private static final String BUILD_COMMAND = MakeArtifact.MAKE_MACRO + " -f Makefile"; // NOI18N
    private static final String CLEAN_COMMAND = MakeArtifact.MAKE_MACRO + " -f Makefile clean"; // NOI18N
    private static final String COMPILATION_DATABASE = "compile_commands.json"; // NOI18N
    private static final Logger LOG = Logger.getLogger(ImportProject.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(ImportProject.class.getName(), 2);

    private final String nativeProjectPath;
    private final FileObject nativeProjectFO;
    private final FSPath projectFolder;
    private final String hostUID;
    private final MakeProjectOptions.PathMode pathMode;
    private final CodeAssistance codeAssistance = new CodeAssistance();
    private final CountDownLatch waitSources = new CountDownLatch(1);
    private final AtomicInteger openState = new AtomicInteger(0);
    private String projectName;
    private String makefilePath;
    private String configurePath;
    private String configureRunFolder;
    private String configureArguments;
    private String configureCommand;
    private boolean runConfigure = false;
    private CompilerSet toolchain;
    private boolean defaultToolchain;
    private String workingDir;
    private String buildCommand = BUILD_COMMAND;
    private String cleanCommand = CLEAN_COMMAND;
    private String buildResult = ""; // NOI18N
    private Project makeProject;
    private boolean runMake;
    private String includeDirectories = ""; // NOI18N
    private String macros = ""; // NOI18N
    private Iterator<? extends SourceFolderInfo> sources;
    private Iterator<? extends SourceFolderInfo> tests;
    private String sourceFoldersFilter = null;
    private FileObject configureFileObject;
    private File existingBuildLog;
    private Interrupter interrupter;
    private boolean resolveSymLinks;

    ImportProject(WizardDescriptor wizard) {
        projectFolder = WizardConstants.PROPERTY_PROJECT_FOLDER.get(wizard);
        nativeProjectPath = WizardConstants.PROPERTY_NATIVE_PROJ_DIR.get(wizard);
        nativeProjectFO = WizardConstants.PROPERTY_NATIVE_PROJ_FO.get(wizard);
        String uid = WizardConstants.PROPERTY_HOST_UID.get(wizard);
        hostUID = uid != null ? uid : ExecutionEnvironmentFactory.toUniqueID(ExecutionEnvironmentFactory.getLocal());
        pathMode = MakeProjectOptions.getPathMode();
        if (Boolean.TRUE.equals(WizardConstants.PROPERTY_SIMPLE_MODE.get(wizard))) { // NOI18N
            simpleSetup(wizard);
        } else {
            customSetup(wizard);
        }
    }

    private void simpleSetup(WizardDescriptor wizard) {
        projectName = CndPathUtilities.getBaseName(projectFolder.getPath());
        workingDir = nativeProjectPath;
        runConfigure = Boolean.TRUE.equals(WizardConstants.PROPERTY_RUN_CONFIGURE.get(wizard));
        if (runConfigure) {
            configurePath = WizardConstants.PROPERTY_CONFIGURE_SCRIPT_PATH.get(wizard);
            configureArguments = WizardConstants.PROPERTY_CONFIGURE_SCRIPT_ARGS.get(wizard);
            configureRunFolder = WizardConstants.PROPERTY_CONFIGURE_RUN_FOLDER.get(wizard);
            configureCommand = WizardConstants.PROPERTY_CONFIGURE_COMMAND.get(wizard);
        }
        runMake = Boolean.TRUE.equals(WizardConstants.PROPERTY_RUN_REBUILD.get(wizard));
        if (runMake) {
            makefilePath = WizardConstants.PROPERTY_USER_MAKEFILE_PATH.get(wizard);
            if (makefilePath == null) {
                makefilePath = nativeProjectPath + "/Makefile"; // NOI18N;
            }
            buildCommand = WizardConstants.PROPERTY_BUILD_COMMAND.get(wizard);
            cleanCommand = WizardConstants.PROPERTY_CLEAN_COMMAND.get(wizard);
        }
        toolchain = WizardConstants.PROPERTY_TOOLCHAIN.get(wizard);
        defaultToolchain = Boolean.TRUE.equals(WizardConstants.PROPERTY_TOOLCHAIN_DEFAULT.get(wizard));

        List<SourceFolderInfo> list = new ArrayList<>();
        list.add(new SourceFolderInfo() {

            @Override
            public FileObject getFileObject() {
                return nativeProjectFO;
            }

            @Override
            public String getFolderName() {
                return nativeProjectFO.getNameExt();
            }

            @Override
            public boolean isAddSubfoldersSelected() {
                return true;
            }
        });
        sources = list.iterator();
        sourceFoldersFilter = MakeConfigurationDescriptor.DEFAULT_IGNORE_FOLDERS_PATTERN_EXISTING_PROJECT;
        resolveSymLinks = MakeProjectOptions.getResolveSymbolicLinks();
    }

    private void customSetup(WizardDescriptor wizard) {
        projectName = WizardConstants.PROPERTY_NAME.get(wizard);
        workingDir = WizardConstants.PROPERTY_WORKING_DIR.get(wizard);
        buildCommand = WizardConstants.PROPERTY_BUILD_COMMAND.get(wizard);
        cleanCommand = WizardConstants.PROPERTY_CLEAN_COMMAND.get(wizard);
        buildResult = WizardConstants.PROPERTY_BUILD_RESULT.get(wizard);
        includeDirectories = WizardConstants.PROPERTY_INCLUDES.get(wizard);
        macros = WizardConstants.PROPERTY_MACROS.get(wizard);
        makefilePath = WizardConstants.PROPERTY_USER_MAKEFILE_PATH.get(wizard);
        configurePath = WizardConstants.PROPERTY_CONFIGURE_SCRIPT_PATH.get(wizard);
        configureRunFolder = WizardConstants.PROPERTY_CONFIGURE_RUN_FOLDER.get(wizard);
        configureArguments = WizardConstants.PROPERTY_CONFIGURE_SCRIPT_ARGS.get(wizard);
        configureCommand = WizardConstants.PROPERTY_CONFIGURE_COMMAND.get(wizard);
        runConfigure = Boolean.TRUE.equals(WizardConstants.PROPERTY_RUN_CONFIGURE.get(wizard));
        sources = WizardConstants.PROPERTY_SOURCE_FOLDERS.get(wizard);
        tests = WizardConstants.PROPERTY_TEST_FOLDERS.get(wizard);
        sourceFoldersFilter = WizardConstants.PROPERTY_SOURCE_FOLDERS_FILTER.get(wizard);
        runMake = Boolean.TRUE.equals(WizardConstants.PROPERTY_RUN_REBUILD.get(wizard));
        String path = WizardConstants.PROPERTY_BUILD_LOG.get(wizard);
        if (path != null && !path.isEmpty()) {
            FileObject fo = FileUtil.toFileObject(FileUtil.normalizeFile(new File(path)));
            if (fo != null && fo.isValid()) {
                existingBuildLog = new File(path);
            }
        }
        toolchain = WizardConstants.PROPERTY_TOOLCHAIN.get(wizard);
        defaultToolchain = Boolean.TRUE.equals(WizardConstants.PROPERTY_TOOLCHAIN_DEFAULT.get(wizard));
        Boolean resolve = WizardConstants.PROPERTY_RESOLVE_SYM_LINKS.get(wizard);
        if (resolve != null) {
            resolveSymLinks = resolve;
        } else {
            resolveSymLinks = MakeProjectOptions.getResolveSymbolicLinks();
        }
    }

    public Set<FileObject> create() throws IOException {
        Set<FileObject> resultSet = new HashSet<>();
        // Read a compilation database that is already there before the code model of the
        // new project replaces it.
        codeAssistance.readCompilationDatabase(new File(workingDir, COMPILATION_DATABASE));
        MakeConfiguration extConf = MakeConfiguration.createConfiguration(projectFolder, "Default", // NOI18N
                MakeConfiguration.TYPE_MAKEFILE, null, hostUID, toolchain, defaultToolchain);
        if (runConfigure) {
            if (configureRunFolder != null && !configureRunFolder.isEmpty()){
                String workingDirRel = ProjectSupport.toProperPath(projectFolder, CndPathUtilities.naturalizeSlashes(configureRunFolder), pathMode);
                workingDirRel = CndPathUtilities.normalizeSlashes(workingDirRel);
                extConf.getPreBuildConfiguration().getPreBuildCommandWorkingDir().setValue(workingDirRel);
                extConf.getPreBuildConfiguration().getPreBuildCommand().setValue(configureCommand);
            }
        }
        String workingDirRel = ProjectSupport.toProperPath(projectFolder, CndPathUtilities.naturalizeSlashes(workingDir), pathMode);
        workingDirRel = CndPathUtilities.normalizeSlashes(workingDirRel);
        extConf.getMakefileConfiguration().getBuildCommandWorkingDir().setValue(workingDirRel);
        extConf.getMakefileConfiguration().getBuildCommand().setValue(buildCommand);
        extConf.getMakefileConfiguration().getCleanCommand().setValue(cleanCommand);
        // Build result
        if (buildResult != null && buildResult.length() > 0) {
            FileObject fo = FileUtil.toFileObject(FileUtil.normalizeFile(new File(buildResult)));
            if (fo != null && fo.isValid() && fo.isFolder()) {
                // do not set build result
            } else {
                buildResult = ProjectSupport.toProperPath(projectFolder, CndPathUtilities.naturalizeSlashes(buildResult), pathMode);
                buildResult = CndPathUtilities.normalizeSlashes(buildResult);
                extConf.getMakefileConfiguration().getOutput().setValue(buildResult);
            }
        }
        extConf.getProfile().setRunDirectory(workingDirRel);
        extConf.getProfile().setBuildFirst(false);
        // Include directories
        if (includeDirectories != null && includeDirectories.length() > 0) {
            StringTokenizer tokenizer = new StringTokenizer(includeDirectories, ";"); // NOI18N
            List<String> includeDirectoriesVector = new ArrayList<>();
            while (tokenizer.hasMoreTokens()) {
                String includeDirectory = tokenizer.nextToken();
                includeDirectory = CndPathUtilities.toRelativePath(projectFolder.getPath(), CndPathUtilities.naturalizeSlashes(includeDirectory));
                includeDirectory = CndPathUtilities.normalizeSlashes(includeDirectory);
                includeDirectoriesVector.add(includeDirectory);
            }
            extConf.getCCompilerConfiguration().getIncludeDirectories().setValue(includeDirectoriesVector);
            extConf.getCCCompilerConfiguration().getIncludeDirectories().setValue(new ArrayList<>(includeDirectoriesVector));
        }
        extConf.getCodeAssistanceConfiguration().getResolveSymbolicLinks().setValue(resolveSymLinks);
        
        // Macros
        if (macros != null && macros.length() > 0) {
            StringTokenizer tokenizer = new StringTokenizer(macros, "; "); // NOI18N
            ArrayList<String> list = new ArrayList<>();
            while (tokenizer.hasMoreTokens()) {
                list.add(tokenizer.nextToken());
            }
            // FIXUP
            extConf.getCCompilerConfiguration().getPreprocessorConfiguration().getValue().addAll(list);
            extConf.getCCCompilerConfiguration().getPreprocessorConfiguration().getValue().addAll(list);
        }
        // Add makefile and configure script to important files
        ArrayList<String> importantItems = new ArrayList<>();
        if (makefilePath != null && makefilePath.length() > 0) {
            makefilePath = ProjectSupport.toProperPath(projectFolder, CndPathUtilities.naturalizeSlashes(makefilePath), pathMode);
            makefilePath = CndPathUtilities.normalizeSlashes(makefilePath);
        }
        if (configurePath != null && configurePath.length() > 0) {
            configureFileObject = FileUtil.toFileObject(FileUtil.normalizeFile(new File(configurePath)));
            configurePath = ProjectSupport.toProperPath(projectFolder, CndPathUtilities.naturalizeSlashes(configurePath), pathMode);
            configurePath = CndPathUtilities.normalizeSlashes(configurePath);
            importantItems.add(configurePath);
        }
        {
            String launcher = projectFolder.getPath()+"/nbproject/private/launcher.properties"; //NOI18N
            launcher = ProjectSupport.toProperPath(projectFolder, CndPathUtilities.naturalizeSlashes(launcher), pathMode);
            launcher = CndPathUtilities.normalizeSlashes(launcher);
            importantItems.add(launcher);
        }
        Iterator<String> importantItemsIterator = importantItems.iterator();
        if (!importantItemsIterator.hasNext()) {
            importantItemsIterator = null;
        }
        ProjectGenerator.ProjectParameters prjParams = new ProjectGenerator.ProjectParameters(projectName, projectFolder);
        prjParams
                .setConfiguration(extConf)
                .setSourceFolders(Collections.<SourceFolderInfo>emptyList().iterator())
                .setSourceFoldersFilter(sourceFoldersFilter)
                .setTestFolders(tests)
                .setImportantFiles(importantItemsIterator)
                .setHostUID(hostUID);
        if (makefilePath != null) {
            prjParams.setMakefileName(makefilePath);
        } else {
            prjParams.setMakefileName(""); //NOI18N
        }
        makeProject = ProjectGenerator.getDefault().createProject(prjParams);
        FileObject dir = projectFolder.getFileObject();
        resultSet.add(dir);
        OpenProjects.getDefault().addPropertyChangeListener(this);
        return resultSet;
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (openState.get() == 0) {
            if (evt.getPropertyName().equals(OpenProjects.PROPERTY_OPEN_PROJECTS)) {
                if (evt.getNewValue() instanceof Project[]) {
                    Project[] projects = (Project[])evt.getNewValue();
                    if (projects.length == 0) {
                        return;
                    }
                    interrupter = new Interrupter() {

                        @Override
                        public boolean cancelled() {
                            return !isProjectOpened();
                        }
                    };
                    openState.incrementAndGet();
                    RP.post(new Runnable() {

                        @Override
                        public void run() {
                            doWork();
                        }
                    });
                }
            }
        } else if (openState.get() == 1) {
            if (evt.getPropertyName().equals(OpenProjects.PROPERTY_OPEN_PROJECTS)) {
                if (evt.getNewValue() instanceof Project[]) {
                    Project[] projects = (Project[])evt.getNewValue();
                    for(Project p : projects) {
                        if (p == makeProject) {
                            return;
                        }
                    }
                    openState.incrementAndGet();
                    OpenProjects.getDefault().removePropertyChangeListener(this);
                }
            }
        }
    }

    private boolean isProjectOpened() {
        return openState.get() == 1;
    }

    private void doWork() {
        try {
            ConfigurationDescriptorProvider pdp = makeProject.getLookup().lookup(ConfigurationDescriptorProvider.class);
            pdp.getConfigurationDescriptor();
            if (pdp.gotDescriptor()) {
                final MakeConfigurationDescriptor configurationDescriptor = pdp.getConfigurationDescriptor();
                if (sources != null) {
                    RP.post(new Runnable() {
                        @Override
                        public void run() {
                            ProgressHandle handle = ProgressHandle.createHandle(NbBundle.getMessage(ImportProject.class, "ImportProject.Progress.AnalyzeRoot"));
                            handle.start();
                            while(sources.hasNext()) {
                                SourceFolderInfo next = sources.next();
                                configurationDescriptor.addFilesFromRoot(configurationDescriptor.getLogicalFolders(), next.getFileObject(), handle, interrupter, true, Folder.Kind.SOURCE_DISK_FOLDER, null);
                            }
                            handle.finish();
                            waitSources.countDown();
                        }
                    });
                } else {
                    waitSources.countDown();
                }
                if (configurationDescriptor.getActiveConfiguration() != null) {
                    if (runConfigure &&
                        (configurePath != null && configurePath.length() > 0 && configureFileObject != null && configureFileObject.isValid() ||
                        configureCommand != null)) {
                        waitSources.await(); // or should it be waitConfigurationDescriptor() ?
                        configureProject();
                    } else {
                        if (runMake) {
                            postClean();
                        } else {
                            finish(existingBuildLog);
                        }
                    }
                } else {
                    LOG.log(Level.INFO, "Project {0} has no configuration", projectName); // NOI18N
                }
            } else {
                LOG.log(Level.INFO, "Project {0} has no configuration", projectName); // NOI18N
            }
        } catch (Throwable ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    private static File createTempFile(String prefix) {
        try {
            File file = File.createTempFile(prefix, ".log"); // NOI18N
            file.deleteOnExit();
            return file;
        } catch (IOException ex) {
            LOG.log(Level.INFO, "Cannot create a temporary file", ex); // NOI18N
            return null;
        }
    }

    private void configureProject() {
        ExecutionListener listener = new ExecutionListener() {
            @Override
            public void executionStarted(int pid) {
            }

            @Override
            public void executionFinished(int rc) {
                readCompilationDatabases();
                if (runMake && rc == 0) {
                    // when run scripts we do full "clean && build" to
                    // remove old build artifacts as well
                    postClean();
                } else {
                    finish(existingBuildLog);
                }
            }
        };
        if (configurePath != null && configurePath.length() > 0 && configureFileObject != null && configureFileObject.isValid()) {
            try {
                DataObject dObj = DataObject.find(configureFileObject);
                Node node = dObj.getNodeDelegate();
                postConfigure(node, listener);
            } catch (Throwable e) {
                LOG.log(Level.INFO, "Cannot configure project", e); // NOI18N
                finish(existingBuildLog);
            }
        } else {
            try {
                ExecuteCommand ec = new ExecuteCommand(makeProject, configureDirectory(), configureCommand);
                ec.setName(NbBundle.getMessage(ImportProject.class, "CONFIGURE_LABEL")); // NOI18N
                if (ec.performAction(listener, null, null) == null) {
                    LOG.log(Level.INFO, "Cannot execute configure command"); // NOI18N
                }
            } catch (Throwable ex) {
                Exceptions.printStackTrace(ex);
            }
        }
    }

    /** Where a custom configure command runs: the folder the user chose, else the build folder. */
    private String configureDirectory() {
        if (configureRunFolder == null || configureRunFolder.isEmpty()) {
            return workingDir;
        }
        File folder = new File(configureRunFolder);
        if (!folder.isAbsolute()) {
            folder = new File(nativeProjectPath, configureRunFolder);
        }
        if (!folder.isDirectory() && !folder.mkdirs()) {
            LOG.log(Level.INFO, "Cannot create the configure folder {0}", folder); // NOI18N
            return workingDir;
        }
        return folder.getPath();
    }

    private void postConfigure(Node node, ExecutionListener listener) throws Exception {
        if (!isProjectOpened()) {
            return;
        }
        String mime = FileUtil.getMIMEType(configureFileObject);
        // Add arguments to configure script?
        if (configureArguments != null) {
            Map<String, String> map = new HashMap<>();
            configureArguments = PreBuildSupport.expandMacros(configureArguments, toolchain, map);
            if (MIMENames.SHELL_MIME_TYPE.equals(mime)){
                ShellExecSupport ses = node.getLookup().lookup(ShellExecSupport.class);
                try {
                    // Keep user arguments as is in args[0]
                    ses.setArguments(new String[]{configureArguments});
                    // duplicate configure variables in environment
                    List<String> vars = ImportUtils.parseEnvironment(configureArguments);
                    ses.setEnvironmentVariables(vars.toArray(new String[vars.size()]));
                    if (configureRunFolder != null) {
                        FileObject createdFolder = mkDir(configureFileObject.getParent(), CndPathUtilities.toRelativePath(configureFileObject.getParent(), configureRunFolder));
                        if (createdFolder != null) {
                            ses.setRunDirectory(createdFolder.getPath());
                        }
                    } else {
                        ses.setRunDirectory(configureFileObject.getParent().getPath());
                    }
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            } else if (MIMENames.CMAKE_MIME_TYPE.equals(mime)){
                CMakeExecSupport ses = node.getLookup().lookup(CMakeExecSupport.class);
                try {
                    // extract configure variables in environment
                    List<String> vars = ImportUtils.parseEnvironment(configureArguments);
                    for (String s : ImportUtils.quoteList(vars)) {
                        int i = configureArguments.indexOf(s);
                        if (i >= 0){
                            configureArguments = configureArguments.substring(0, i) + configureArguments.substring(i + s.length());
                        }
                    }
                    ses.setArguments(new String[]{configureArguments});
                    ses.setEnvironmentVariables(vars.toArray(new String[vars.size()]));
                    if (configureRunFolder != null) {
                        FileObject createdFolder = mkDir(configureFileObject.getParent(), CndPathUtilities.toRelativePath(configureFileObject.getParent(), configureRunFolder));
                        if (createdFolder != null) {
                            ses.setRunDirectory(createdFolder.getPath());
                        }
                    } else {
                        ses.setRunDirectory(configureFileObject.getParent().getPath());
                    }
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            } else if (MIMENames.QTPROJECT_MIME_TYPE.equals(mime)){
                QMakeExecSupport ses = node.getLookup().lookup(QMakeExecSupport.class);
                try {
                    ses.setArguments(new String[]{configureArguments});
                    List<String> vars = new ArrayList<>();
                    ses.setEnvironmentVariables(vars.toArray(new String[vars.size()]));
                    if (configureRunFolder != null) {
                        FileObject createdFolder = mkDir(configureFileObject.getParent(), CndPathUtilities.toRelativePath(configureFileObject.getParent(), configureRunFolder));
                        if (createdFolder != null) {
                            ses.setRunDirectory(createdFolder.getPath());
                        }
                    } else {
                        ses.setRunDirectory(configureFileObject.getParent().getPath());
                    }
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
        LOG.log(Level.FINE, "#{0} {1}", new Object[]{configureFileObject, configureArguments}); // NOI18N
        if (MIMENames.SHELL_MIME_TYPE.equals(mime)){
            Future<Integer> task = ShellRunAction.performAction(node, listener, null, makeProject, null);
            if (task == null) {
                throw new Exception("Cannot execute configure script"); // NOI18N
            }
        } else if (MIMENames.CMAKE_MIME_TYPE.equals(mime)){
            Future<Integer> task = CMakeAction.performAction(node, listener, null, makeProject, null);
            if (task == null) {
                throw new Exception("Cannot execute cmake"); // NOI18N
            }
        } else if (MIMENames.QTPROJECT_MIME_TYPE.equals(mime)){
            Future<Integer> task = QMakeAction.performAction(node, listener, null, makeProject, null);
            if (task == null) {
                throw new Exception("Cannot execute qmake"); // NOI18N
            }
        } else {
            LOG.log(Level.INFO, "Configure script {0} is not supported", configureFileObject); // NOI18N
            finish(existingBuildLog);
        }
    }

    private FileObject mkDir(FileObject parent, String relative) {
        if (relative != null) {
            try {
                relative = relative.replace('\\', '/'); // NOI18N
                for (String segment : relative.split("/")) { // NOI18N
                    if (parent == null) {
                        return null;
                    }
                    if (segment.isEmpty()) {
                        continue;
                    } else if (".".equals(segment)) { // NOI18N
                        continue;
                    } else if ("..".equals(segment)) { // NOI18N
                        parent = parent.getParent();
                    } else {
                        FileObject test = parent.getFileObject(segment, null);
                        if (test != null) {
                            parent = test;
                        } else {
                            parent = parent.createFolder(segment);
                        }

                    }
                }
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
                return null;
            }
            return parent;
        }
        return null;
    }

    private void postClean() {
        if (!isProjectOpened()) {
            return;
        }
        ExecutionListener listener = new ExecutionListener() {

            @Override
            public void executionStarted(int pid) {
            }

            @Override
            public void executionFinished(int rc) {
                postMake();
            }
        };
        LOG.log(Level.FINE, "#{0}", cleanCommand); // NOI18N
        try {
            ExecuteCommand ec = new ExecuteCommand(makeProject, workingDir, cleanCommand);
            ec.setName(NbBundle.getMessage(ImportProject.class, "CLEAN_LABEL")); // NOI18N
            if (ec.performAction(listener, null, null) == null) {
                LOG.log(Level.INFO, "Cannot execute clean command"); // NOI18N
            }
        } catch (Throwable ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    private void postMake() {
        if (!isProjectOpened()) {
            return;
        }
        final File makeLog = createTempFile("make"); // NOI18N
        Writer outputListener = null;
        if (makeLog != null) {
            try {
                outputListener = Files.newBufferedWriter(makeLog.toPath(), StandardCharsets.UTF_8);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
        }
        ExecutionListener listener = new ExecutionListener() {
            @Override
            public void executionStarted(int pid) {
            }

            @Override
            public void executionFinished(int rc) {
                readCompilationDatabases();
                finish(makeLog);
            }
        };
        List<String> vars = new ArrayList<>();
        if (configureArguments != null) {
            configureArguments = PreBuildSupport.expandMacros(configureArguments, toolchain, new HashMap<>());
            vars.addAll(ImportUtils.parseEnvironment(configureArguments));
        }
        // makefiles of automake hide the compiler command lines unless asked
        vars.add("V=1"); // NOI18N
        // the build log is parsed, make names the directories it enters in the user's language
        vars.add("LC_MESSAGES=C"); // NOI18N
        // keep what the jobs of a parallel build print together with their directory;
        // only GNU make reads this variable
        addMakeFlag(vars, "--output-sync=target"); // NOI18N
        LOG.log(Level.FINE, "#{0}", buildCommand); // NOI18N
        try {
            ExecuteCommand ec = new ExecuteCommand(makeProject, workingDir, buildCommand);
            ec.setName(NbBundle.getMessage(ImportProject.class, "BUILD_LABEL")); // NOI18N
            if (ec.performAction(listener, outputListener, vars) == null) {
                LOG.log(Level.INFO, "Cannot execute build command"); // NOI18N
            }
        } catch (Throwable ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * Adds a flag to GNUMAKEFLAGS, keeping the value that the build would have:
     * that of the configure arguments, else that of the IDE.
     */
    private static void addMakeFlag(List<String> vars, String flag) {
        String prefix = "GNUMAKEFLAGS="; // NOI18N
        String value = System.getenv("GNUMAKEFLAGS"); // NOI18N
        for (Iterator<String> it = vars.iterator(); it.hasNext();) {
            String var = it.next();
            if (var.startsWith(prefix)) {
                value = var.substring(prefix.length());
                it.remove();
            }
        }
        vars.add(prefix + (value == null || value.isEmpty() ? flag : value + ' ' + flag));
    }

    private void readCompilationDatabases() {
        codeAssistance.readCompilationDatabase(new File(workingDir, COMPILATION_DATABASE));
        if (configureRunFolder != null && !configureRunFolder.isEmpty()) {
            File folder = new File(configureRunFolder);
            if (!folder.isAbsolute()) {
                folder = new File(nativeProjectPath, configureRunFolder);
            }
            codeAssistance.readCompilationDatabase(new File(folder, COMPILATION_DATABASE));
        }
    }

    /** The last step: sets up the code model from what is known about the build. */
    private void finish(File buildLog) {
        if (!isProjectOpened()) {
            return;
        }
        try {
            waitSources.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return;
        }
        if (buildLog != null) {
            codeAssistance.readBuildLog(buildLog, workingDir);
        }
        ConfigurationDescriptorProvider provider = makeProject.getLookup().lookup(ConfigurationDescriptorProvider.class);
        MakeConfigurationDescriptor descriptor = provider.getConfigurationDescriptor();
        if (descriptor == null) {
            return;
        }
        // the build may have created source files
        for (Folder folder : descriptor.getLogicalFolders().getFolders()) {
            if (folder.isDiskFolder()) {
                folder.refreshDiskFolder(interrupter);
            }
        }
        int configured = codeAssistance.apply(makeProject, descriptor);
        StatusDisplayer.getDefault().setStatusText(
                NbBundle.getMessage(ImportProject.class, "CODE_ASSISTANCE", configured)); // NOI18N
    }
}
