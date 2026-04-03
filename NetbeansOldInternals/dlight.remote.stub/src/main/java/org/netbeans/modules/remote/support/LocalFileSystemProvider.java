/*
 * Stub implementation providing local file system only.
 */
package org.netbeans.modules.remote.support;

import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.openide.filesystems.FileUtil;
import org.openide.filesystems.FileStateInvalidException;
import java.io.File;

public class LocalFileSystemProvider implements org.netbeans.modules.remote.spi.FileSystemProvider {

    @Override
    public FileSystem getFileSystem(String rootPath) {
        if (rootPath == null || rootPath.isEmpty()) {
            return null;
        }
        File file = new File(rootPath);
        if (!file.isDirectory()) {
            file = file.getParentFile();
        }
        if (file != null && file.isDirectory()) {
            try {
                FileObject fo = FileUtil.toFileObject(FileUtil.normalizeFile(file));
                return fo != null ? fo.getFileSystem() : null;
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    @Override
    public FileObject getFileObject(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        try {
            File file = new File(path);
            return FileUtil.toFileObject(FileUtil.normalizeFile(file));
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public FileObject getFileObject(FileObject baseFileObject, String relativeOrAbsolutePath) {
        return getFileObject(relativeOrAbsolutePath);
    }

    @Override
    public boolean isRemote(String path) {
        return false;
    }

    @Override
    public FileObject getCanonicalFileObject(FileObject fo) {
        return fo;
    }

    @Override
    public FileSystem getFileSystem(FileObject fo) {
        return fo != null ? fo.getFileSystem() : null;
    }

    @Override
    public String normalizeAbsolutePath(String absPath) {
        if (absPath == null) return null;
        return new File(absPath).getAbsolutePath();
    }

    @Override
    public String normalizeAbsolutePath(String absPath, Object host) {
        return normalizeAbsolutePath(absPath);
    }

    @Override
    public FileSystem getFileSystemForHost(Object host) {
        return null;
    }
}