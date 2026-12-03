// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.infrastructures

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.tercad.zwyka.core.model.CheckIn
import com.tercad.zwyka.core.notifications.NoReminderScheduler
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CheckInServiceTest {
    private fun database() = Database(
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, schema = Database.Schema.synchronous()),
    )

    @Test
    fun skippedCheckInIsStored() = runTest {
        val checkIns = database().createServices(NoReminderScheduler).checkIns
        assertEquals(emptyList(), checkIns.getRange("2026-12-03", "2026-12-03"))

        checkIns.save(CheckIn("2026-12-03"))

        assertEquals(listOf(CheckIn("2026-12-03")), checkIns.getRange("2026-12-03", "2026-12-03"))
    }

    @Test
    fun answersAreReplacedAndOrderedByDate() = runTest {
        val checkIns = database().createServices(NoReminderScheduler).checkIns
        checkIns.save(CheckIn("2026-12-03", mood = 1, sleep = 1))
        checkIns.save(CheckIn("2026-12-01", mood = 5))
        checkIns.save(CheckIn("2026-12-03", mood = 3, sleep = 4))
        checkIns.save(CheckIn("2026-11-01", sleep = 2))

        assertEquals(
            listOf(CheckIn("2026-12-01", mood = 5), CheckIn("2026-12-03", mood = 3, sleep = 4)),
            checkIns.getRange("2026-12-01", "2026-12-31"),
        )
    }

    @Test
    fun rejectsAnswersOutOfScale() {
        assertFailsWith<IllegalArgumentException> { CheckIn("2026-12-03", mood = 0) }
        assertFailsWith<IllegalArgumentException> { CheckIn("2026-12-03", sleep = 6) }
    }

    @Test
    fun checkInIsEnabledByDefault() = runTest {
        val settings = database().createServices(NoReminderScheduler).settings
        assertTrue(settings.load().isCheckInEnabled)

        settings.save(settings.load().copy(isCheckInEnabled = false))

        assertFalse(settings.load().isCheckInEnabled)
    }
}
