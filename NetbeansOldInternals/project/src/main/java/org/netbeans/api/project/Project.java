/*
 * Stub for org.netbeans.api.project.Project
 */
package org.netbeans.api.project;

import org.openide.filesystems.FileObject;
import org.openide.util.Lookup;

public interface Project extends Lookup.Provider {
    FileObject getProjectDirectory();
    Lookup getLookup();
    Project[] getMainProject();
    void addPropertyChangeListener(java.beans.PropertyChangeListener listener);
    void removePropertyChangeListener(java.beans.PropertyChangeListener listener);
}