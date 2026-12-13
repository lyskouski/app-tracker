// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.integration

import com.tercad.zwyka.infrastructures.Database

/** Empty in-memory database of the platform, with the current schema */
expect fun createTestDatabase(): Database
