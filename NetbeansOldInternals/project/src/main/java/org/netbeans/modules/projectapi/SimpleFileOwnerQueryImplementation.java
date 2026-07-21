package org.netbeans.modules.projectapi;

import org.netbeans.spi.project.FileOwnerQueryImplementation;
import org.netbeans.api.project.Project;
import org.openide.filesystems.FileObject;
import java.net.URI;

public class SimpleFileOwnerQueryImplementation implements FileOwnerQueryImplementation {
    
    public static void reset() {
    }
    
    @Override
    public Project getOwner(FileObject file) {
        return null;
    }

    @Override
    public Project getOwner(URI uri) {
        return null;
    }
}