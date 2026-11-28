// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.core.security

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PinCodeTest {
    @Test
    fun verifiesOnlyTheSamePin() {
        val stored = hashPin("1234")
        assertNotEquals("1234", stored)
        assertTrue(verifyPin("1234", stored))
        assertFalse(verifyPin("1235", stored))
    }

    @Test
    fun validatesInput() {
        assertEquals("1234", sanitizePin("12a3 4"))
        assertEquals(PIN_MAX_LENGTH, sanitizePin("1234567890").length)
        assertFalse(isValidPin("123"))
        assertTrue(isValidPin("1234"))
    }
}
