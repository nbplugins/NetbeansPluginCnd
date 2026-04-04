package org.netbeans.modules.terminal;

import java.awt.Component;
import org.openide.filesystems.FileObject;

public class TerminalSupport {
    public static class DefaultTerminal extends Component {}
    public static DefaultTerminal getDefaultTerminal() { return new DefaultTerminal(); }
    public static boolean isTerminalSupported() { return false; }
}
