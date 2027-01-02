/*
 * Copyright 2027 nbplugins contributors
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
package org.netbeans.modules.cnd.makeproject.ui.wizards;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.netbeans.modules.cnd.makeproject.api.ui.wizard.WizardConstants;
import org.openide.WizardDescriptor;

class NewProjectWizardUtilsTest {

    @Test
    void relativeFolderIsResolvedAgainstSourceRoot() {
        assertEquals("/src/app/build", NewProjectWizardUtils.resolveFolder("build", "/src/app"));
        assertEquals("/src/build", NewProjectWizardUtils.resolveFolder("../build", "/src/app"));
    }

    @Test
    void absoluteFolderIsKept() {
        assertEquals("/tmp/build", NewProjectWizardUtils.resolveFolder("/tmp/build", "/src/app"));
    }

    @Test
    void emptyFolderIsTheSourceRoot() {
        assertEquals("/src/app", NewProjectWizardUtils.resolveFolder("", "/src/app"));
    }

    @Test
    void folderIsKeptWithoutSourceRoot() {
        assertEquals("build", NewProjectWizardUtils.resolveFolder("build", (String) null));
    }

    @Test
    void sourceRootIsTheFolderOfTheWizard() {
        WizardDescriptor wizard = new WizardDescriptor(new WizardDescriptor.Panel[0]);
        WizardConstants.PROPERTY_SIMPLE_MODE_FOLDER.put(wizard, "/src/app");
        assertEquals("/src/app/build", NewProjectWizardUtils.resolveFolder("build", wizard));
    }
}
