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
package org.netbeans.modules.remote.spi;

import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;

/**
 * Stub implementation of FileSystemProvider for local file system only.
 * This replaces the removed dlight.remote module.
 */
public interface FileSystemProvider {

    /**
     * Get the file system for a given root.
     * @param rootPath the root path
     * @return the file system, or null if not available
     */
    FileSystem getFileSystem(String rootPath);

    /**
     * Get the file object for a path.
     * @param path the path
     * @return the file object, or null
     */
    FileObject getFileObject(String path);

    /**
     * Check if a path is on a remote file system.
     * @param path the path to check
     * @return true if remote
     */
    boolean isRemote(String path);

    /**
     * Listener for file system events.
     */
    interface FileSystemProblemListener {
        void onError(String path, Throwable error);
    }

    /**
     * Warmup mode for file system initialization.
     */
    enum WarmupMode {
        NONE,
        LAZY,
        EAGER
    }
}