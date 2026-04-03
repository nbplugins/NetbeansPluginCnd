package org.netbeans.modules.remote.spi;

import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;

public interface FileSystemProvider {

    static java.util.Optional<ExecutionEnvironment> getExecutionEnvironment(FileObject fo) {
        return java.util.Optional.of(new ExecutionEnvironment());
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

    static boolean isLocal(Object env) {
        return true;
    }

    static boolean isRemote(Object env) {
        return false;
    }

    interface FileSystemProblemListener {
        void onError(String path, Throwable error);
    }

    enum WarmupMode {
        NONE,
        LAZY,
        EAGER
    }
}