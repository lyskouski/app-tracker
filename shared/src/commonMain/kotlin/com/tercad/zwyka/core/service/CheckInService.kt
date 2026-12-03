// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.core.service

import com.tercad.zwyka.core.model.CheckIn
import com.tercad.zwyka.core.repository.CheckInRepository

class CheckInService(
    private val checkIns: CheckInRepository,
) {
    suspend fun getRange(from: String, to: String): List<CheckIn> = checkIns.getRange(from, to)

    suspend fun save(checkIn: CheckIn) = checkIns.upsert(checkIn)
}
