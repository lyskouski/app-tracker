// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.integration

import androidx.test.platform.app.InstrumentationRegistry
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.tercad.zwyka.infrastructures.Database

// Without a name the database is kept in memory.
actual fun createTestDatabase(): Database = Database(
    AndroidSqliteDriver(
        Database.Schema.synchronous(),
        InstrumentationRegistry.getInstrumentation().targetContext,
        null,
    ),
)
