package org.netbeans.modules.nativeexecution.api;

public class ExecutionEnvironmentFactory {
    public static ExecutionEnvironment getLocal() {
        return new ExecutionEnvironment();
    }
    
    public static ExecutionEnvironment fromString(String host) {
        return new ExecutionEnvironment();
    }
    
    public static ExecutionEnvironment fromHost(String host, int port) {
        return new ExecutionEnvironment();
    }
    
    public static String toUniqueID(ExecutionEnvironment env) {
        return env.isLocal() ? "local" : "remote";
    }
}