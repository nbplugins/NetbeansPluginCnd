package org.netbeans.modules.remote.spi;

import org.openide.filesystems.FileSystem;
import java.util.Map;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;

public interface FileSystemCacheProvider {
    Map<String, FileSystem> getFileSystems();
    void clearCache(FileSystem fs);
    void clearAllCaches();
    
    static String getCacheRoot(ExecutionEnvironment env) {
        return null;
    }
}
