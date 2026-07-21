package org.netbeans.modules.remote.api;

import java.util.List;
import java.io.File;
import java.io.InputStream;
import java.util.concurrent.Future;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;

public abstract class RemoteBinaryService {
    public Future<RemoteBinaryResult> uploadFiles(List<String> sourcePaths, String targetDir) {
        throw new UnsupportedOperationException("Not supported yet.");
    }
    public Future<RemoteBinaryResult> downloadFiles(List<String> sourcePaths, File targetDir) {
        throw new UnsupportedOperationException("Not supported yet.");
    }
    public Future<RemoteBinaryResult> syncDirectories(String sourceDir, String targetDir, InputStream metadata) {
        throw new UnsupportedOperationException("Not supported yet.");
    }
    
    protected RemoteBinaryResult getRemoteBinaryImpl(ExecutionEnvironment execEnv, String remotePath) {
        return null;
    }
}