// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.core.security

const val PIN_MIN_LENGTH = 4
const val PIN_MAX_LENGTH = 8

fun sanitizePin(input: String): String = input.filter { it in '0'..'9' }.take(PIN_MAX_LENGTH)

fun isValidPin(pin: String): Boolean = pin.length in PIN_MIN_LENGTH..PIN_MAX_LENGTH && pin.all { it in '0'..'9' }

/** Only the hash of the PIN code is stored. */
fun hashPin(pin: String): String = pin.hashCode().toString()

fun verifyPin(pin: String, stored: String): Boolean = hashPin(pin) == stored
