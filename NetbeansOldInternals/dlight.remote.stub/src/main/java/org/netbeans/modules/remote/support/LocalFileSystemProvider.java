/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.netbeans.modules.remote.support;

import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.openide.filesystems.FileUtil;
import java.io.File;

/**
 * Stub implementation providing local file system only.
 */
public class LocalFileSystemProvider implements org.netbeans.modules.remote.spi.FileSystemProvider {

    @Override
    public FileSystem getFileSystem(String rootPath) {
        if (rootPath == null || rootPath.isEmpty()) {
            return null;
        }
        File file = new File(rootPath);
        if (!file.isDirectory()) {
            file = file.getParentFile();
        }
        if (file != null && file.isDirectory()) {
            try {
                FileObject fo = FileUtil.toFileObject(FileUtil.normalizeFile(file));
                return fo != null ? fo.getFileSystem() : null;
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    @Override
    public FileObject getFileObject(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        try {
            File file = new File(path);
            return FileUtil.toFileObject(FileUtil.normalizeFile(file));
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public boolean isRemote(String path) {
        return false; // Always local in this stub
    }
}