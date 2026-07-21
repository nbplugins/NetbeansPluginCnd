package org.netbeans.modules.remote.spi;

import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import java.util.Collection;

public interface RemoteFileSystemHintsProvider {
    default Collection<String> getExtensions(FileSystem fs) {
        return java.util.Collections.emptyList();
    }
    default Collection<String> getExcludedExtensions(FileSystem fs) {
        return java.util.Collections.emptyList();
    }
    default boolean isSourceFile(FileSystem fs, String relativePath) {
        return false;
    }
    boolean isSniffing(String fileNameExt);
}
