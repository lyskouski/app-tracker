// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.integration

import com.tercad.zwyka.core.files.FileTransfer

/** Files "saved" and "picked" by the user, kept in memory instead of the platform dialogs */
class MemoryFileTransfer : FileTransfer {
    val files = mutableMapOf<String, String>()

    override suspend fun save(fileName: String, content: String): Boolean {
        files[fileName] = content
        return true
    }

    /** The last saved file */
    override suspend fun open(extensions: List<String>): ByteArray? = files.values.lastOrNull()?.encodeToByteArray()
}
