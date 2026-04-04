package org.netbeans.modules.dlight.api.terminal;

import java.awt.Component;
import org.netbeans.modules.nativeexecution.api.ExecutionEnvironment;
import org.openide.filesystems.FileObject;

public class TerminalSupport {
    public static class DefaultTerminal extends Component {}
    public static DefaultTerminal getDefaultTerminal() { return new DefaultTerminal(); }
    public static boolean isTerminalSupported() { return false; }
    public static void openTerminal(String title, ExecutionEnvironment env, String workDir) {}
}
