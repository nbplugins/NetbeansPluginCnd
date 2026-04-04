package org.netbeans.modules.remote.spi;

import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.openide.filesystems.FileChangeListener;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;
import java.util.Optional;

public interface FileSystemProvider {

    static Optional<ExecutionEnvironment> getExecutionEnvironmentOptional(FileObject fo) {
        return Optional.of(new ExecutionEnvironment());
    }

    static ExecutionEnvironment getExecutionEnvironment(FileObject fo) {
        return new ExecutionEnvironment();
    }

    static ExecutionEnvironment getExecutionEnvironmentDirect(FileObject fo) {
        return new ExecutionEnvironment();
    }

    static ExecutionEnvironment getExecutionEnvironment(FileSystem fs) {
        return new ExecutionEnvironment();
    }

    static FileSystem getFileSystem(Object env) {
        return null;
    }

    static FileObject getFileObject(Object env, String path) {
        if (env instanceof FileObject) {
            return getFileObject((FileObject) env, path);
        }
        return null;
    }

    static FileObject getFileObject(FileObject baseFileObject, String relativeOrAbsolutePath) {
        return null;
    }

    static FileSystem getFileSystemForHost(Object host) {
        return null;
    }

    static boolean isRemote(String path) {
        return false;
    }

    static boolean isAbsolute(String path) {
        return path != null && (path.startsWith("/") || path.matches("^[a-zA-Z]:\\\\.*"));
    }

    static FileObject getCanonicalFileObject(FileObject fo) {
        try {
            return fo != null ? fo.getCanonicalFileObject() : null;
        } catch (java.io.IOException e) {
            return fo;
        }
    }

    static FileSystem getFileSystem(FileObject fo) {
        try {
            return fo != null ? fo.getFileSystem() : null;
        } catch (org.openide.filesystems.FileStateInvalidException e) {
            return null;
        }
    }

    static String normalizeAbsolutePath(String absPath, Object host) {
        return absPath;
    }

    static String getCanonicalPath(FileObject fo) throws java.io.IOException {
        return fo != null ? fo.getPath() : null;
    }

    static boolean isLocal(Object env) {
        return true;
    }

    static boolean isRemote(Object env) {
        return false;
    }

    static void suspendWritesUpload(FileObject fo) {
    }

    static void resumeWritesUpload(FileObject fo) throws java.io.IOException, java.lang.InterruptedException, java.net.ConnectException {
    }

    static boolean isAbsolute(ExecutionEnvironment env, String path) {
        return path != null && (path.startsWith("/") || path.matches("^[a-zA-Z]:\\\\.*"));
    }

    static void addFileChangeListener(FileChangeListener listener, FileSystem fs, String path) {
    }

    static void addRecursiveListener(Object folder, FileSystem fs, String path, java.io.FileFilter filter, java.util.concurrent.Callable<Boolean> callable) {
    }

    static char getFileSeparatorChar(FileSystem fs) {
        return '/';
    }

    static char getFileSeparatorChar(FileObject fo) {
        return '/';
    }

    static char getFileSeparatorChar(ExecutionEnvironment env) {
        return '/';
    }

    static boolean canExecute(FileObject fo) {
        return fo != null && fo.isData();
    }

    static void scheduleRefresh(FileObject fo) {
    }

    static boolean isLink(FileObject fo) {
        return false;
    }

    static String resolveLink(FileObject fo) {
        return null;
    }

    static void removeRecursiveListener(Object folder, FileSystem fs, String path) {
    }

    static String getCanonicalPath(FileSystem fs, String path) throws java.io.IOException {
        return path;
    }

    static String getCanonicalPath(ExecutionEnvironment env, String path) throws java.io.IOException {
        return path;
    }

    static void warmup(WarmupMode mode, ExecutionEnvironment env, java.util.Collection<String> paths, java.util.Collection<String> extensions) {
    }

    interface FileSystemProblemListener {
        void onError(String path, Throwable error);
    }

    enum WarmupMode {
        NONE,
        LAZY,
        EAGER,
        RECURSIVE_LS,
        FILES_CONTENT
    }
}