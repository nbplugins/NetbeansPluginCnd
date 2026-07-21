package org.netbeans.modules.remote.api.ui;

import java.io.File;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;

public class FileChooserBuilder {

    public interface JFileChooserEx {
        void setFileFilter(FileFilter filter);
    }

    private File initialDirectory;
    private String title;
    private FileFilter fileFilter;
    private boolean directoriesOnly = false;
    private boolean multiSelection = false;
    private ExecutionEnvironment env;

    public FileChooserBuilder(String title) {
        this.title = title;
    }

    public FileChooserBuilder(ExecutionEnvironment env) {
        this.env = env;
    }

    public FileChooserBuilder setInitialDirectory(File dir) {
        this.initialDirectory = dir;
        return this;
    }

    public FileChooserBuilder setInitialDirectory(String path) {
        if (path != null) {
            this.initialDirectory = new File(path);
        }
        return this;
    }

    public FileChooserBuilder setFileFilter(FileFilter filter) {
        this.fileFilter = filter;
        return this;
    }

    public FileChooserBuilder setDirectoriesOnly(boolean directoriesOnly) {
        this.directoriesOnly = directoriesOnly;
        return this;
    }

    public FileChooserBuilder setMultiSelectionEnabled(boolean multiSelection) {
        this.multiSelection = multiSelection;
        return this;
    }

    public JFileChooser createJFileChooser() {
        JFileChooser chooser = new JFileChooser(initialDirectory != null ? initialDirectory : new File(System.getProperty("user.home")));
        chooser.setDialogTitle(title);
        if (fileFilter != null) {
            chooser.setFileFilter(fileFilter);
        }
        if (directoriesOnly) {
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        }
        return chooser;
    }

    public JFileChooser createFileChooser() {
        return createJFileChooser();
    }

    public JFileChooser createFileChooser(String path) {
        if (path != null && !path.isEmpty()) {
            this.initialDirectory = new File(path);
        }
        return createJFileChooser();
    }

    public JFileChooser createFileChooser(java.util.concurrent.Callable<String> callable) {
        return createJFileChooser();
    }

    public FileChooserBuilder setPreferences(Object prefs) {
        return this;
    }
}
