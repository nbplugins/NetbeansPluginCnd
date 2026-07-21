package org.netbeans.modules.remote.api;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;

public class RemoteBinaryResult {
    public String localFName;
    private final String path;
    private final Future<?> future;
    private String timestamp;
    private List<String> failedFiles = new ArrayList<>();
    private String errorMessage;
    private boolean successful;

    public RemoteBinaryResult(String path, Future<?> future) {
        this.path = path;
        this.future = future;
        this.successful = false;
        this.localFName = path;
    }

    public boolean isSuccessful() {
        return successful;
    }

    public List<String> getFailedFiles() {
        return failedFiles;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setTimeStamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getTimeStamp() {
        return timestamp;
    }

    public String getPath() {
        return path;
    }

    public String getLocalPath() {
        return path;
    }

    public String getLocalFName() {
        return localFName;
    }

    public Future<?> getFuture() {
        return future;
    }

    public void setSuccessful(boolean successful) {
        this.successful = successful;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public void addFailedFile(String file) {
        this.failedFiles.add(file);
    }
}