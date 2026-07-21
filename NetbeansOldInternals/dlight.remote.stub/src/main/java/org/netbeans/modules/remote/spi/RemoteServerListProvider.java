package org.netbeans.modules.remote.spi;

import java.util.Collection;
import java.util.List;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;

public interface RemoteServerListProvider {
    List<ExecutionEnvironment> getRemoteServers();
    ExecutionEnvironment getDefailtServer();
    default Collection<ExecutionEnvironment> getServerList() {
        return getRemoteServers();
    }
    default void addServer(ExecutionEnvironment env) {}
    default void removeServer(ExecutionEnvironment env) {}
}
