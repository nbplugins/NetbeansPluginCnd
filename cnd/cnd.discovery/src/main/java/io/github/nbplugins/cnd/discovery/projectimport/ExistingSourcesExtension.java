/*
 * Copyright 2026 nbplugins contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.nbplugins.cnd.discovery.projectimport;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import org.netbeans.api.project.Project;
import org.netbeans.modules.cnd.makeproject.api.ui.wizard.IteratorExtension;
import org.openide.WizardDescriptor;
import org.openide.filesystems.FileObject;
import org.openide.util.lookup.ServiceProvider;

/**
 * Creates projects from existing sources for the new project wizard. Projects
 * from binary files are not supported.
 */
@ServiceProvider(service = IteratorExtension.class)
public final class ExistingSourcesExtension implements IteratorExtension {

    @Override
    public Set<FileObject> createProject(WizardDescriptor wizard) throws IOException {
        return new ImportProject(wizard).create();
    }

    @Override
    public void discoverArtifacts(Map<String, Object> map) {
    }

    @Override
    public void discoverProject(Map<String, Object> map, Project project, ProjectKind projectKind) {
    }

    @Override
    public void discoverHeadersByModel(Project project) {
    }

    @Override
    public void disableModel(Project project) {
    }
}
