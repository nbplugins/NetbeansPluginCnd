package org.netbeans.modules.remote.spi;

import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;

/**
 * Stub implementation of FileSystemProvider for local file system only.
 */
public interface FileSystemProvider {

    static java.util.Optional<ExecutionEnvironment> getExecutionEnvironment(FileObject fo) {
        return new ExecutionEnvironment();
    }

    static ExecutionEnvironment getExecutionEnvironment(FileSystem fs) {
        return new ExecutionEnvironment();
    }

    static FileSystem getFileSystem(Object env) {
        return null;
    }

    static FileObject getFileObject(FileObject baseFileObject, String relativeOrAbsolutePath) {
        return new org.netbeans.modules.remote.support.LocalFileSystemProvider().getFileObject(baseFileObject, relativeOrAbsolutePath);
    }

    static FileSystem getFileSystemForHost(Object host) {
        return null;
    }

    static boolean isRemote(String path) {
        return false;
    }

    static FileObject getCanonicalFileObject(FileObject fo) {
        return fo;
    }

    static FileSystem getFileSystem(FileObject fo) {
        return fo != null ? fo.getFileSystem() : null;
    }

    static String normalizeAbsolutePath(String absPath, Object host) {
        return absPath;
    }

    static Object getExecutionEnvironment(FileObject fo) {
        return null;
    }

    static Object getExecutionEnvironment(FileSystem fs) {
        return null;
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