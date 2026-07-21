package org.netbeans.modules.remote.api;

import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;

public class ConnectionNotifier {
    
    public ConnectionNotifier() {}
    
    public abstract static class NamedRunnable implements Runnable {
        public NamedRunnable(String name) {}
        public String getName() { return "Task"; }
        @Override
        public final void run() { runImpl(); }
        protected abstract void runImpl();
    }
    
    public interface ExplicitConnectionListener {
        void connected();
    }
    
    public static void addTask(ExecutionEnvironment executionEnvironment, NamedRunnable task) {}
    public static void removeTask(ExecutionEnvironment executionEnvironment, NamedRunnable task) {}
    public static void removeAllTasks(ExecutionEnvironment executionEnvironment) {}
    public static void notify(ExecutionEnvironment executionEnvironment, CharSequence message) {}
    public static void notify(ExecutionEnvironment executionEnvironment, CharSequence message, boolean important) {}
    public static void notify(ExecutionEnvironment executionEnvironment, CharSequence message, boolean important, ExplicitConnectionListener listener) {}
    
    public static void addExplicitConnectionListener(ExecutionEnvironment env, Object listener) {}
}
