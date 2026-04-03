/*
 * Stub for org.netbeans.api.project.ProjectManager
 */
package org.netbeans.api.project;

import java.io.File;
import java.util.Set;

public class ProjectManager {
    public static ProjectManager getDefault() { return null; }
    public static Project getProject(File projectDirectory) { return null; }
    public static Project[] findProjectRoots(File[] roots) { return new Project[0]; }
    public static boolean isProject(File dir) { return false; }
    public Set<Project> getProjects() { return java.util.Collections.emptySet(); }
}