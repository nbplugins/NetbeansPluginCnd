package org.netbeans.api.project;

import java.io.File;
import java.io.IOException;
import java.util.Set;
import javax.swing.Icon;
import org.openide.filesystems.FileObject;
import org.openide.util.Lookup;

public final class ProjectManager {

    private static final ProjectManager DEFAULT = new ProjectManager();
    
    private ProjectManager() {}
    
    public static ProjectManager getDefault() {
        return DEFAULT;
    }

    public static Project getProject(File projectDirectory) {
        return null;
    }
    
    public Project findProject(FileObject projectDirectory) throws IOException, IllegalArgumentException {
        if (projectDirectory == null) {
            throw new IllegalArgumentException("Attempted to pass a null directory to findProject");
        }
        if (!projectDirectory.isFolder()) {
            throw new IllegalArgumentException("Attempted to pass a non-directory to findProject: " + projectDirectory);
        }
        return null;
    }

    public static Project[] findProjectRoots(File[] roots) {
        return new Project[0];
    }

    public static boolean isProject(File dir) {
        return false;
    }

    public Set<Project> getProjects() {
        return java.util.Collections.emptySet();
    }

    public static class Result {
        private final Project project;
        public Result(Project project) { this.project = project; }
        public Result(Project project, String message, Icon icon) { this.project = project; }
        public Project getProject() { return project; }
    }
}