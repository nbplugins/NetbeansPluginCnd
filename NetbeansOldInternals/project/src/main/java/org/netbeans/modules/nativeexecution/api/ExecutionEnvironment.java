package org.netbeans.modules.nativeexecution.api;

public class ExecutionEnvironment {

    private final String displayName;
    private final String host;
    private String user = "";
    private int port = 22;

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

    public String getUser() {
        return user;
    }

    public void setUser(String user) {
        this.user = user;
    }

    public int getSSHPort() {
        return port;
    }

    public void setSSHPort(int port) {
        this.port = port;
    }

    public ExecutionEnvironment getExecutionEnvironment() {
        return this;
    }
}