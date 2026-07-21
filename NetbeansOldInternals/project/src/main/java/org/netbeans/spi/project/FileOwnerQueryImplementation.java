package org.netbeans.spi.project;

import org.netbeans.api.project.Project;
import org.openide.filesystems.FileObject;
import java.net.URI;

public interface FileOwnerQueryImplementation {
    Project getOwner(FileObject file);
    Project getOwner(URI uri);
}