package org.netbeans.modules.remote.spi;

import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Callable;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;
import org.openide.filesystems.FileChangeListener;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.openide.filesystems.FileUtil;
import org.openide.util.Exceptions;
import org.openide.util.Utilities;

public final class FileSystemProvider {

    public interface FileSystemProblemListener {
        default void onError(String path, Throwable error) {}
        default void problemOccurred(FileSystem fileSystem, String path) {}
        default void recovered(FileSystem fileSystem) {}
        default void error(String path, Throwable error) {
            onError(path, error);
        }
    }

    public static final class Stat {
        public final long inode;
        public final long device;

        private Stat(long device, long inode) {
            this.inode = inode;
            this.device = device;
        }

        public static Stat create(long device, long inode) {
            return new Stat(device, inode);
        }

        public static Stat createInvalid() {
            return new Stat(-1, -1);
        }

        public boolean isValid() {
            return inode >= 0;
        }
    }

    public enum AccessCheckType {
        FAST, FULL
    }

    public enum WarmupMode {
        NONE, LAZY, EAGER, RECURSIVE_LS, FILES_CONTENT
    }

    private static final List<FileSystemProviderImplementation> EMPTY_PROVIDERS = new ArrayList<>();

    private FileSystemProvider() {}

    public static FileSystem getFileSystem(ExecutionEnvironment env) {
        return getFileSystem(env, "/");
    }

    public static ExecutionEnvironment getExecutionEnvironment(FileSystem fileSystem) {
        return new ExecutionEnvironment();
    }

    public static ExecutionEnvironment getExecutionEnvironment(FileObject fileObject) {
        try {
            return getExecutionEnvironment(fileObject.getFileSystem());
        } catch (Exception ex) {
            return new ExecutionEnvironment();
        }
    }

    public static ExecutionEnvironment getExecutionEnvironmentDirect(FileObject fileObject) {
        return new ExecutionEnvironment();
    }

    public static FileSystem getFileSystem(ExecutionEnvironment env, String root) {
        return null;
    }

    public static boolean waitWrites(ExecutionEnvironment env, Collection<FileObject> filesToWait, Collection<String> failedFiles) throws InterruptedException {
        return true;
    }

    public static boolean waitWrites(ExecutionEnvironment env, Collection<String> failedFiles) throws InterruptedException {
        return true;
    }

    public static String normalizeAbsolutePath(String absPath, ExecutionEnvironment env) {
        return FileUtil.normalizePath(absPath);
    }

    public static String normalizeAbsolutePath(String absPath, FileSystem fileSystem) {
        return FileUtil.normalizePath(absPath);
    }

    public static FileObject getFileObject(FileObject baseFileObject, String relativeOrAbsolutePath) {
        return null;
    }

    public static FileObject getFileObject(ExecutionEnvironment env, String absPath) {
        return FileUtil.toFileObject(FileUtil.normalizeFile(new File(absPath)));
    }

    public static FileObject getCanonicalFileObject(FileObject fileObject) throws IOException {
        return fileObject;
    }

    public static String getCanonicalPath(FileObject fileObject) throws IOException {
        return fileObject.getPath();
    }

    public static String getCanonicalPath(FileSystem fileSystem, String absPath) throws IOException {
        return absPath;
    }

    public static String getCanonicalPath(ExecutionEnvironment env, String absPath) throws IOException {
        return absPath;
    }

    public static boolean isAbsolute(ExecutionEnvironment env, String path) {
        return isAbsolute(path);
    }

    public static boolean isAbsolute(FileSystem fileSystem, String path) {
        return isAbsolute(path);
    }

    public static boolean isLink(FileSystem fileSystem, String path) {
        return false;
    }

    public static boolean isLink(ExecutionEnvironment env, String path) {
        return false;
    }

    public static boolean isLink(FileObject fo) {
        return false;
    }

    public static String resolveLink(FileObject fo) throws IOException {
        return null;
    }

    public static boolean isAbsolute(String path) {
        if (path == null || path.length() == 0) return false;
        char c = path.charAt(0);
        if (c == '/') return true;
        if (c == '\\') return true;
        if (path.length() > 1 && path.charAt(1) == ':' && Utilities.isWindows()) return true;
        return false;
    }

    public static FileObject fileToFileObject(File file) {
        return FileUtil.toFileObject(file);
    }

    public static FileSystem getFileSystem(URI uri) {
        return null;
    }

    public static FileObject urlToFileObject(String url) {
        return null;
    }

    public static FileSystem urlToFileSystem(String url) {
        return null;
    }

    public static String toUrl(FileSystem fileSystem, String absPath) {
        return absPath;
    }

    public static String fileObjectToUrl(FileObject fileObject) {
        return fileObject.toURL().toExternalForm();
    }

    public static void refresh(FileObject fileObject, boolean recursive) {
    }

    public static void scheduleRefresh(FileObject fileObject) {
    }

    public static void scheduleRefresh(ExecutionEnvironment env, Collection<String> paths) {
    }

    public static void addRecursiveListener(FileChangeListener listener, FileSystem fileSystem, String absPath) {
        addRecursiveListener(listener, fileSystem, absPath, null, null);
    }

    public static void addRecursiveListener(FileChangeListener listener, FileSystem fileSystem, String absPath, FileFilter recurseInto, Callable<Boolean> interrupter) {
    }

    public static void removeRecursiveListener(FileChangeListener listener, FileSystem fileSystem, String absPath) {
    }

    public static boolean canExecute(FileObject fileObject) {
        return true;
    }

    public static void addFileChangeListener(FileChangeListener listener, FileSystem fileSystem, String path) {
    }

    public static void addFileChangeListener(FileChangeListener listener, ExecutionEnvironment env, String path) {
    }

    public static void addFileChangeListener(FileChangeListener listener) {
    }

    public static void removeFileChangeListener(FileChangeListener listener) {
    }

    public static void addFileSystemProblemListener(FileSystemProblemListener listener) {
    }

    public static void addFileSystemProblemListener(FileSystemProblemListener listener, FileSystem fileSystem) {
    }

    public static void removeFileSystemProblemListener(FileSystemProblemListener listener, FileSystem fileSystem) {
    }

    public static char getFileSeparatorChar(FileSystem fileSystem) {
        return '/';
    }

    public static char getFileSeparatorChar(ExecutionEnvironment env) {
        return '/';
    }

    public static char getFileSeparatorChar(FileObject fileObject) {
        return '/';
    }

    public static void warmup(WarmupMode mode, ExecutionEnvironment env, Collection<String> paths, Collection<String> extensions) {
    }

    public static InputStream getInputStream(FileObject fo, int maxSize) throws IOException {
        return fo.getInputStream();
    }

    public static boolean canSetAccessCheckType(ExecutionEnvironment execEnv) {
        return false;
    }

    public static void setAccessCheckType(ExecutionEnvironment execEnv, AccessCheckType accessCheckType) {
    }

    public static Stat getStat(FileObject fo) {
        return Stat.createInvalid();
    }

    public static AccessCheckType getAccessCheckType(ExecutionEnvironment execEnv) {
        return null;
    }

    public static void uploadAndUnzip(File zipFile, FileObject targetFolder) throws IOException, InterruptedException, java.net.ConnectException {
    }

    public static void uploadAndUnzip(InputStream zipStream, FileObject targetFolder) throws IOException, InterruptedException, java.net.ConnectException {
    }

    public static void suspendWritesUpload(FileObject folder) throws IOException {
    }

    public static void resumeWritesUpload(FileObject folder) throws IOException, InterruptedException, java.net.ConnectException {
    }
}
