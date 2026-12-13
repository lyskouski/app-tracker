// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.integration

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.runComposeUiTest
import com.tercad.zwyka.App
import com.tercad.zwyka.components.sleepLabels
import com.tercad.zwyka.core.model.ALL_DAYS
import com.tercad.zwyka.core.model.AppSettings
import com.tercad.zwyka.core.model.CheckIn
import com.tercad.zwyka.core.model.DONE_MARK
import com.tercad.zwyka.core.model.DayState
import com.tercad.zwyka.core.model.Habit
import com.tercad.zwyka.core.model.HabitDraft
import com.tercad.zwyka.core.model.INACTIVE_MARK
import com.tercad.zwyka.core.notifications.NoReminderScheduler
import com.tercad.zwyka.core.time.formatTime
import com.tercad.zwyka.defines.AppVersion
import com.tercad.zwyka.defines.CompletenessType
import com.tercad.zwyka.defines.HomeView
import com.tercad.zwyka.infrastructures.createServices
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.accept_and_continue
import com.tercad.zwyka.resources.add_goal
import com.tercad.zwyka.resources.add_habit
import com.tercad.zwyka.resources.add_habit_time
import com.tercad.zwyka.resources.app_version
import com.tercad.zwyka.resources.apply
import com.tercad.zwyka.resources.back
import com.tercad.zwyka.resources.backup_created
import com.tercad.zwyka.resources.calendar
import com.tercad.zwyka.resources.check_in_mood
import com.tercad.zwyka.resources.check_in_enabled
import com.tercad.zwyka.resources.check_in_sleep
import com.tercad.zwyka.resources.completed_skipped
import com.tercad.zwyka.resources.completeness_colors
import com.tercad.zwyka.resources.completeness_type
import com.tercad.zwyka.resources.create_backup
import com.tercad.zwyka.resources.delete_habit
import com.tercad.zwyka.resources.done
import com.tercad.zwyka.resources.edit_day_state
import com.tercad.zwyka.resources.edit_habit
import com.tercad.zwyka.resources.goal_group
import com.tercad.zwyka.resources.goal_title
import com.tercad.zwyka.resources.habit_name
import com.tercad.zwyka.resources.habit_remarks
import com.tercad.zwyka.resources.info
import com.tercad.zwyka.resources.max_streak
import com.tercad.zwyka.resources.metrics
import com.tercad.zwyka.resources.moods
import com.tercad.zwyka.resources.numeric_target
import com.tercad.zwyka.resources.overall
import com.tercad.zwyka.resources.pin_code
import com.tercad.zwyka.resources.pin_confirm
import com.tercad.zwyka.resources.pin_set
import com.tercad.zwyka.resources.pin_wrong
import com.tercad.zwyka.resources.restore_backup
import com.tercad.zwyka.resources.save
import com.tercad.zwyka.resources.settings
import com.tercad.zwyka.resources.skip
import com.tercad.zwyka.resources.status_50_percent
import com.tercad.zwyka.resources.sync
import com.tercad.zwyka.resources.target_type
import com.tercad.zwyka.resources.target_value
import com.tercad.zwyka.resources.timer
import com.tercad.zwyka.resources.timer_next_events
import com.tercad.zwyka.resources.today
import com.tercad.zwyka.resources.unlock
import com.tercad.zwyka.resources.weekly
import com.tercad.zwyka.resources.welcome_title
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock

/*
 * Main user flows through the whole app: the real pages, services and SQL storage over an in-memory database
 * of the platform, on the desktop (jvmTest), the iOS simulator (iosSimulatorArm64Test)
 * and an Android device (connectedAndroidDeviceTest).
 *
 * Every test starts from an empty database. The UI is driven by its semantics, as a screen reader does,
 * and by the strings of the current locale; the outcome is checked in the UI and in the storage.
 */
@OptIn(ExperimentalTestApi::class)
class AppIntegrationTest {
    private val database = createTestDatabase()
    private val services = database.createServices(NoReminderScheduler)
    private val fileTransfer = MemoryFileTransfer()
    private val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()

    /** Changed to start the app anew over the same database, as after a restart. */
    private var launch by mutableIntStateOf(0)

    @Test
    fun firstRunAcceptsTermsAndAsksForCheckIn() = runComposeUiTest {
        start()
        awaitNode(hasText(text(Res.string.welcome_title)))
        button(Res.string.accept_and_continue).performClick()

        // The daily check-in: the mood, then the hours of sleep.
        awaitNode(hasText(text(Res.string.check_in_mood)))
        val good = getStringArray(Res.array.moods)[3]
        onNode(hasContentDescription(good) and hasClickAction()).performClick()
        awaitNode(hasText(text(Res.string.check_in_sleep)))
        onNode(hasText(sleepLabels.last()) and hasClickAction()).performClick()

        awaitNode(hasContentDescription(text(Res.string.add_habit)))
        // A new database has sample habits, shown by the "Overall" table.
        SAMPLE_HABITS.forEach { awaitNode(hasContentDescription(it)) }
        awaitIdle()
        assertTrue(services.settings.load().isTermsAccepted, "Terms are accepted")
        assertEquals(listOf(CheckIn(today, mood = 4, sleep = sleepLabels.size)), services.checkIns.getRange(today, today))
    }

    @Test
    fun habitIsCreatedMarkedEditedAndDeleted() = runComposeUiTest {
        returningUser(homeView = HomeView.TODAY)
        start()
        createHabit("Morning run", remarks = "5 km before work")

        val habit = services.habits.getAll().single()
        assertEquals("Morning run", habit.title)
        assertEquals("5 km before work", habit.remarks)

        // Done by the action of the row (the swipe to the right).
        todayRow(habit.title).performCustomAccessibilityActionWithLabel(text(Res.string.done))
        awaitNode(hasText(text(Res.string.completed_skipped)))
        awaitIdle()
        assertEquals(DONE_MARK, markOf(habit))

        // Skipped by the action of the row (the swipe to the left).
        todayRow(habit.title).performCustomAccessibilityActionWithLabel(text(Res.string.skip))
        awaitIdle()
        assertEquals(INACTIVE_MARK, markOf(habit))

        // Partly done by the day state dialog.
        todayRow(habit.title).performClick()
        awaitNode(hasText(text(Res.string.edit_day_state)))
        button(Res.string.status_50_percent).performClick()
        awaitIdle()
        assertEquals("|", markOf(habit))

        // The same habit in the other views of the home page.
        selectTab(Res.string.weekly)
        awaitNode(hasText(habit.title))
        selectTab(Res.string.overall)
        awaitNode(hasContentDescription(habit.title))
        selectTab(Res.string.today)

        // Renamed by the editor.
        editHabit(habit.title)
        field(Res.string.habit_name).performTextReplacement("Evening run")
        button(Res.string.save).performClick()
        awaitNode(todayRowMatcher("Evening run"))
        assertEquals("Evening run", services.habits.getAll().single().title)

        // Deleted after the confirmation.
        editHabit("Evening run")
        button(Res.string.delete_habit).performClick()
        button(Res.string.delete_habit).performClick()
        awaitGone(todayRowMatcher("Evening run"))
        assertTrue(services.habits.getAll().isEmpty(), "The habit is deleted")
        assertTrue(services.dayStates.getRange(today, today).isEmpty(), "Its marks are deleted")
    }

    @Test
    fun numericTargetTakesTheReachedValue() = runComposeUiTest {
        returningUser(homeView = HomeView.TODAY)
        start()
        createHabit("Water", target = "8" to "glasses")

        val habit = services.habits.getAll().single()
        assertEquals(8.0, habit.targetValue)
        assertEquals("glasses", habit.targetType)
        awaitNode(hasText("0 / 8 glasses"))

        // Done asks for the value, prefilled with the target.
        todayRow(habit.title).performCustomAccessibilityActionWithLabel(text(Res.string.done))
        field(Res.string.target_value).performTextReplacement("3")
        button(Res.string.apply).performClick()

        awaitNode(hasText("3 / 8 glasses"))
        awaitIdle()
        assertEquals("3", markOf(habit))
    }

    @Test
    fun goalsOfHabitAreAddedAndFinished() = runComposeUiTest {
        returningUser(homeView = HomeView.TODAY)
        val habit = seedHabit("Reading")
        start()

        // A long click opens the details of the habit.
        todayRow(habit.title).performSemanticsAction(SemanticsActions.OnLongClick)
        awaitNode(hasText(text(Res.string.max_streak, "").trim(), substring = true))

        onNode(hasContentDescription(text(Res.string.add_goal)) and hasClickAction()).performClick()
        field(Res.string.goal_title).performTextInput("Finish a novel")
        field(Res.string.goal_group).performTextInput("This year")
        button(Res.string.save).performClick()

        val goal = awaitNode(hasText("Finish a novel", substring = true) and isToggleable())
        goal.assertIsOff()
        goal.performClick()
        awaitNode(hasText("Finish a novel", substring = true) and isToggleable()).assertIsOn()
        awaitIdle()

        val grouped = services.goals.getForHabit(habit.id).single()
        assertEquals("This year", grouped.group.title)
        assertTrue(grouped.goals.single().isFinished, "The goal is finished")

        button(Res.string.back).performClick()
        awaitNode(todayRowMatcher(habit.title))
    }

    @Test
    fun scheduleIsPlannedAndShownByTimer() = runComposeUiTest {
        returningUser()
        val habit = seedHabit("Yoga")
        start()

        button(Res.string.calendar).performClick()
        // The schedule loads after the page is shown.
        awaitNode(hasText(formatTime(0)))

        // The new time range belongs to the first habit, from the next hour, for an hour.
        onNode(hasContentDescription(text(Res.string.add_habit_time)) and hasClickAction()).performClick()
        awaitNode(hasText(text(Res.string.add_habit_time)))
        button(Res.string.save).performClick()
        awaitNode(hasContentDescription("${habit.title}, ", substring = true))
        awaitIdle()

        val habitTime = services.schedule.load().habitTimes.single()
        assertEquals(habit.id, habitTime.habitId)
        assertEquals(60, habitTime.timeEnd - habitTime.timeStart)

        button(Res.string.timer).performClick()
        awaitNode(hasText(text(Res.string.timer_next_events)))

        button(Res.string.back).performClick()
        button(Res.string.back).performClick()
        awaitNode(hasContentDescription(text(Res.string.add_habit)))
    }

    @Test
    fun metricsInfoAndSyncPagesAreReachable() = runComposeUiTest {
        returningUser()
        val habit = seedHabit("Meditation")
        services.dayStates.setMark(DayState(habit.id, today, DONE_MARK))
        start()

        // Today's progress (the corner cell of the "Overall" table) opens the metrics.
        awaitNode(hasClickAction() and hasContentDescription("%", substring = true)).performClick()
        awaitNode(hasText(text(Res.string.metrics)))
        button(Res.string.back).performClick()

        button(Res.string.settings).performClick()
        onNode(hasContentDescription(text(Res.string.info)) and hasClickAction()).performClick()
        awaitNode(hasText(text(Res.string.app_version, AppVersion.NAME, AppVersion.BUILD)))
        button(Res.string.back).performClick()

        button(Res.string.sync).performClick()
        awaitNode(hasText(text(Res.string.create_backup)))
        button(Res.string.back).performClick()
        button(Res.string.back).performClick()
        awaitNode(hasContentDescription(text(Res.string.add_habit)))
    }

    @Test
    fun backupIsCreatedAndRestored() = runComposeUiTest {
        // The sample habits of a new database are kept by the backup.
        services.settings.save(AppSettings(isTermsAccepted = true, isCheckInEnabled = false))
        val habits = services.habits.getAll()
        start()

        button(Res.string.settings).performClick()
        button(Res.string.sync).performClick()
        button(Res.string.create_backup).performClick()
        awaitNode(hasText(text(Res.string.backup_created)))
        val backup = fileTransfer.files.values.single()
        assertTrue(habits.all { it.title in backup }, "Every habit is in the backup")

        clearData()
        assertTrue(services.habits.getAll().isEmpty(), "The data is deleted")

        // Restored after the confirmation.
        button(Res.string.restore_backup).performClick()
        button(Res.string.restore_backup).performClick()
        awaitGone(hasText(text(Res.string.restore_backup)) and hasClickAction() and hasAnyAncestor(isDialog()))
        awaitIdle()
        assertEquals(habits.map { it.title }, services.habits.getAll().map { it.title })

        button(Res.string.back).performClick()
        button(Res.string.back).performClick()
        // Reloaded by the home page.
        habits.forEach { awaitNode(hasContentDescription(it.title)) }
    }

    @Test
    fun settingsAreStoredAndPinLocksTheApp() = runComposeUiTest {
        returningUser(isCheckInEnabled = true)
        // Answered already: the check-in is not asked again today.
        services.checkIns.save(CheckIn(today, mood = 3))
        start()

        button(Res.string.settings).performClick()
        onNode(hasContentDescription(text(Res.string.completeness_type)))
            .performScrollTo()
            .performClick()
        button(Res.string.completeness_colors).performClick()
        onNode(hasText(text(Res.string.check_in_enabled)) and isToggleable())
            .performScrollTo()
            .performClick()

        // The last button of the page: its center is under the "Info" button when scrolled to.
        button(Res.string.pin_set).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        field(Res.string.pin_code).performTextInput(PIN)
        field(Res.string.pin_confirm).performTextInput(PIN)
        button(Res.string.save).performClick()
        awaitIdle()

        val settings = services.settings.load()
        assertEquals(CompletenessType.COLORS, settings.completenessType)
        assertEquals(false, settings.isCheckInEnabled)
        assertNotNull(settings.pinHash, "The PIN code is stored")

        // Started anew, the app is locked until the PIN code is entered.
        restart()
        awaitNode(hasText(text(Res.string.unlock)) and hasClickAction())
        field(Res.string.pin_code).performTextInput("1357")
        button(Res.string.unlock).performClick()
        awaitNode(hasText(text(Res.string.pin_wrong)))

        field(Res.string.pin_code).performTextInput(PIN)
        button(Res.string.unlock).performClick()
        awaitNode(hasContentDescription(text(Res.string.add_habit)))
    }

    // ---- App ----

    private fun ComposeUiTest.start() {
        setContent {
            key(launch) {
                App(database = database, fileTransfer = fileTransfer)
            }
        }
    }

    private fun ComposeUiTest.restart() {
        runOnUiThread { launch++ }
        waitForIdle()
    }

    /**
     * A user who has accepted the terms and has no habits yet (the sample ones are deleted);
     * the daily check-in is off unless [isCheckInEnabled].
     */
    private suspend fun returningUser(homeView: HomeView = HomeView.OVERALL, isCheckInEnabled: Boolean = false) {
        clearData()
        services.settings.save(
            AppSettings(isTermsAccepted = true, isCheckInEnabled = isCheckInEnabled, homeView = homeView),
        )
    }

    /** Deletes all the data, as the restore of a backup does. */
    private suspend fun clearData() = with(database.databaseQueries) {
        deleteAllGoals()
        deleteAllGoalGroups()
        deleteAllDayStates()
        deleteAllHabitTimes()
        deleteAllIntents()
        deleteAllHabits()
        deleteAllCheckIns()
        deleteAllSettings()
    }

    private suspend fun seedHabit(title: String): Habit =
        services.habits.save(id = null, draft = HabitDraft(title, null, null, null, ALL_DAYS), weekStart = AppSettings().weekStart)
            .single { it.title == title }

    private suspend fun markOf(habit: Habit): String? =
        services.dayStates.getRange(today, today).firstOrNull { it.habitId == habit.id }?.mark

    // ---- Home page ----

    private suspend fun ComposeUiTest.createHabit(
        title: String,
        remarks: String? = null,
        target: Pair<String, String>? = null,
    ) {
        awaitNode(hasContentDescription(text(Res.string.add_habit)) and hasClickAction()).performClick()
        field(Res.string.habit_name).performTextInput(title)
        remarks?.let { field(Res.string.habit_remarks).performTextInput(it) }
        target?.let { (value, type) ->
            onNode(hasText(text(Res.string.numeric_target)) and isToggleable()).performScrollTo().performClick()
            field(Res.string.target_value).performTextInput(value)
            field(Res.string.target_type).performTextInput(type)
        }
        button(Res.string.save).performClick()
        awaitNode(todayRowMatcher(title))
        awaitIdle()
    }

    /** Opens the editor by the icon of the habit in the "Today" view. */
    private suspend fun ComposeUiTest.editHabit(title: String) {
        onNode(hasContentDescription("${text(Res.string.edit_habit)}: $title") and hasClickAction()).performClick()
        awaitNode(hasText(text(Res.string.edit_habit)))
    }

    /** Row of a habit in the "Today" view: done and skip are its actions. */
    private fun todayRowMatcher(title: String): SemanticsMatcher =
        hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)

    private fun ComposeUiTest.todayRow(title: String): SemanticsNodeInteraction = awaitNode(todayRowMatcher(title))

    /** Only the tab is clickable by its label. */
    private suspend fun ComposeUiTest.selectTab(label: StringResource) {
        onNode(hasText(text(label)) and hasClickAction()).performClick()
        waitForIdle()
    }

    // ---- Semantics ----

    private suspend fun text(resource: StringResource, vararg args: Any): String = getString(resource, *args)

    /** Text field by its label. */
    private suspend fun ComposeUiTest.field(label: StringResource): SemanticsNodeInteraction =
        awaitNode(hasSetTextAction() and hasText(text(label)))

    /** Button by its text; the topmost one, e.g. of a confirmation over a dialog with the same button. */
    private suspend fun ComposeUiTest.button(label: StringResource): SemanticsNodeInteraction {
        val matcher = hasText(text(label)) and hasClickAction()
        awaitNode(matcher)
        return onAllNodes(matcher).onLast()
    }

    private fun ComposeUiTest.awaitNode(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        try {
            waitUntil(timeoutMillis = TIMEOUT_MS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (error: ComposeTimeoutException) {
            // What is shown instead, for the logs of CI.
            throw AssertionError("No node: ${matcher.description}\n${onAllNodes(isRoot()).printToString(maxDepth = Int.MAX_VALUE)}", error)
        }
        return onAllNodes(matcher).onLast()
    }

    private fun ComposeUiTest.awaitGone(matcher: SemanticsMatcher) {
        waitUntil(timeoutMillis = TIMEOUT_MS) { onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }
    }

    private companion object {
        const val PIN = "2468"

        /** Habits of a new database, see Database.sq. */
        val SAMPLE_HABITS = listOf("Health Care", "Reading", "Water", "Mental Training", "Walking")

        // Generous: an emulator without a GPU renders by the CPU.
        const val TIMEOUT_MS = 15_000L
    }
}
