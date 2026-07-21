package org.netbeans.modules.terminal.api.ui;

import java.awt.Component;
import java.awt.Container;
import org.openide.windows.IOContainer;

public class TerminalContainer extends Container {

    public static TerminalContainer createMuxable(Object tc, String name) {
        return new TerminalContainer();
    }

    public void setActive(boolean active) {
    }

    public void append(String text) {
    }

    public void clear() {
    }

    public void componentActivated() {
    }

    public void componentDeactivated() {
    }

    public IOContainer ioContainer() {
        return null;
    }
}
