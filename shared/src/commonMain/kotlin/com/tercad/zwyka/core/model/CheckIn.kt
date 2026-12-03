// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.core.model

/** Number of points of each check-in scale */
const val CHECK_IN_SCALE = 5

/*
 * Answers of the daily check-in
 *
 * mood:  1 (awful) .. 5 (great)
 * sleep: 1 (5 hours or less), 2 (6), 3 (7), 4 (8), 5 (9 hours or more)
 *        NULL: skipped question
 */
data class CheckIn(
    val date: String,
    val mood: Int? = null,
    val sleep: Int? = null,
) {
    init {
        require(mood == null || mood in 1..CHECK_IN_SCALE) { "Mood is out of range: $mood" }
        require(sleep == null || sleep in 1..CHECK_IN_SCALE) { "Sleep is out of range: $sleep" }
    }
}
