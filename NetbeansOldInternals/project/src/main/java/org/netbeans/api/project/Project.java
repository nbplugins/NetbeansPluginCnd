/*
 * Stub for org.netbeans.api.project.Project
 */
package org.netbeans.api.project;

import org.openide.filesystems.FileObject;
import org.openide.util.Lookup;

public interface Project extends Lookup.Provider {
    FileObject getProjectDirectory();
    Lookup getLookup();
    default Project[] getMainProject() { return new Project[0]; }
    default void addPropertyChangeListener(java.beans.PropertyChangeListener listener) {}
    default void removePropertyChangeListener(java.beans.PropertyChangeListener listener) {}
}