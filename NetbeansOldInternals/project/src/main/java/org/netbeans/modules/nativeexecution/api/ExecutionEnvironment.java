package org.netbeans.modules.nativeexecution.api;

public class ExecutionEnvironment {

    private final String displayName;
    private final String host;

    public ExecutionEnvironment() {
        this("Local", "localhost");
    }

    public ExecutionEnvironment(String displayName) {
        this(displayName, "localhost");
    }

    public ExecutionEnvironment(String displayName, String host) {
        this.displayName = displayName;
        this.host = host;
    }

    public boolean isLocal() {
        return true;
    }

    public boolean isRemote() {
        return false;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getHost() {
        return host;
    }

    public ExecutionEnvironment getExecutionEnvironment() {
        return this;
    }
}