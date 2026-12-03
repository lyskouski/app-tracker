// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.jetbrains.compose.resources.stringResource
import cafe.adriel.voyager.core.screen.Screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

import com.tercad.zwyka.core.model.CellKey
import com.tercad.zwyka.core.model.CheckIn
import com.tercad.zwyka.core.model.DayState
import com.tercad.zwyka.core.model.Habit
import com.tercad.zwyka.core.model.isBeforeCreation
import com.tercad.zwyka.core.progress.isProgressMark
import com.tercad.zwyka.core.service.DataChanges
import com.tercad.zwyka.components.CalendarTable
import com.tercad.zwyka.components.CheckInDialog
import com.tercad.zwyka.components.DayStateDialog
import com.tercad.zwyka.components.HabitEditorDialog
import com.tercad.zwyka.components.HomeViewTabs
import com.tercad.zwyka.components.TodayHabitList
import com.tercad.zwyka.components.WeeklyHabitList
import com.tercad.zwyka.core.time.currentWeekDates
import com.tercad.zwyka.defines.HomeView
import com.tercad.zwyka.defines.applicationIcon
import com.tercad.zwyka.defines.currentColorScheme
import com.tercad.zwyka.defines.sortedBy
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.tercad.zwyka.core.Services
import com.tercad.zwyka.core.model.HabitDraft
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.add_habit
import com.tercad.zwyka.resources.app_name
import com.tercad.zwyka.resources.calendar
import com.tercad.zwyka.resources.cancel
import com.tercad.zwyka.resources.database_error_unknown
import com.tercad.zwyka.resources.delete
import com.tercad.zwyka.resources.delete_day_state_confirmation
import com.tercad.zwyka.resources.habit_database_unavailable
import com.tercad.zwyka.resources.habits_load_failed
import com.tercad.zwyka.resources.habits_loading
import com.tercad.zwyka.resources.settings
import com.tercad.zwyka.state.AppSettingsStore
import com.tercad.zwyka.widgets.BottomBar
import com.tercad.zwyka.widgets.BottomBarButton
import com.tercad.zwyka.widgets.ErrorMessage
import com.tercad.zwyka.widgets.ScreenShortcuts
import com.tercad.zwyka.widgets.StatusMessage
import com.tercad.zwyka.widgets.altDigitIndex
import com.tercad.zwyka.widgets.isNewItem
import com.tercad.zwyka.widgets.popupShortcuts
import com.tercad.zwyka.widgets.screenTitle

class HomePage(
    private val services: Services?,
    private val initializeDatabase: suspend () -> Unit,
    private val settingsStore: AppSettingsStore,
) : Screen {
    @Composable
    override fun Content() {
        HomePageContent(services, initializeDatabase, settingsStore)
    }
}

@Composable
private fun HomePageContent(
    services: Services?,
    initializeDatabase: suspend () -> Unit,
    settingsStore: AppSettingsStore,
) {
    val navigator = LocalNavigator.currentOrThrow
    if (services == null) {
        Box(Modifier.fillMaxSize()) {
            ErrorMessage(stringResource(Res.string.habit_database_unavailable))
        }
        return
    }

    val today = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
    val dates = remember(today) {
        (-66..5).map { dayOffset ->
            today.plus(dayOffset, DateTimeUnit.DAY).toString()
        }
    }
    // The whole current week is shown by the "Weekly" view, whatever the week start is.
    val lastLoadedDate = remember(today) { today.plus(6, DateTimeUnit.DAY).toString() }

    var state by remember(services) {
        mutableStateOf<HomePageState>(HomePageState.Loading)
    }
    var showHabitDialog by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var isHabitSaving by remember { mutableStateOf(false) }
    var habitError by remember { mutableStateOf<String?>(null) }
    var selectedDayState by remember { mutableStateOf<DayState?>(null) }
    var dayStateSaveError by remember { mutableStateOf<String?>(null) }
    var isDayStateSaving by remember { mutableStateOf(false) }
    var deletingDayState by remember { mutableStateOf<DayState?>(null) }
    var isCheckInDue by remember(services, today) { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val unknownDatabaseError = stringResource(Res.string.database_error_unknown)

    // Reloaded on a new day as well: its inactive days have to be stored.
    LaunchedEffect(services, today) {
        state = HomePageState.Loading
        try {
            initializeDatabase()
            services.habits.fillInactiveDays(settingsStore.current.weekStart)
            val habits = services.habits.getAll()
            val dayStates = services.dayStates.getRange(dates.first(), lastLoadedDate)
            val checkIns = services.checkIns.getRange(dates.first(), today.toString())
            state = HomePageState.Loaded(habits, dayStates, checkIns)
            isCheckInDue = settingsStore.current.isCheckInEnabled && checkIns.none { it.date == today.toString() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            state = HomePageState.Failed(error.message)
        }
    }

    // Marks stored by Siri or an intent while the page is shown.
    LaunchedEffect(services, today) {
        DataChanges.events.collect {
            if (state !is HomePageState.Loaded) return@collect
            try {
                val habits = services.habits.getAll()
                val dayStates = services.dayStates.getRange(dates.first(), lastLoadedDate)
                val checkIns = services.checkIns.getRange(dates.first(), today.toString())
                state = HomePageState.Loaded(habits, dayStates, checkIns)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                state = HomePageState.Failed(error.message)
            }
        }
    }

    when (val current = state) {
        HomePageState.Loading -> StatusMessage(stringResource(Res.string.habits_loading))
        is HomePageState.Failed -> ErrorMessage(
            stringResource(
                Res.string.habits_load_failed,
                current.message ?: stringResource(Res.string.database_error_unknown),
            ),
        )
        is HomePageState.Loaded -> {
            val settings = settingsStore.current
            val sortedHabits = current.habits.sortedBy(settings.habitOrderBy, settings.sortDirection)
            val marks = remember(current.dayStates) {
                current.dayStates.associate { CellKey(habitId = it.habitId, date = it.date) to it.mark }
            }

            // Reads the latest state on completion: other changes may be stored meanwhile.
            fun saveMark(updated: DayState) {
                coroutineScope.launch {
                    try {
                        services.dayStates.setMark(updated)
                        val latest = state as? HomePageState.Loaded ?: return@launch
                        state = latest.copy(
                            // Reloaded: `updatedAt` of the habit has changed.
                            habits = services.habits.getAll(),
                            dayStates = latest.dayStates.filterNot {
                                it.habitId == updated.habitId && it.date == updated.date
                            } + updated,
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        state = HomePageState.Failed(error.message)
                    }
                }
            }

            fun addHabit() {
                editingHabit = null
                habitError = null
                showHabitDialog = true
            }

            // Ctrl + N adds a habit, Alt + 1 ... Alt + 0 open today's state of the 1st ... 10th habit (by columns).
            ScreenShortcuts { event ->
                if (event.isNewItem) {
                    addHabit()
                    return@ScreenShortcuts true
                }
                val habit = event.altDigitIndex
                    ?.let { index -> sortedHabits.filterNot { it.isArchived }.getOrNull(index) }
                    ?: return@ScreenShortcuts false
                val date = today.toString()
                dayStateSaveError = null
                selectedDayState = DayState(
                    habitId = habit.id,
                    date = date,
                    mark = marks[CellKey(habitId = habit.id, date = date)]
                        ?.takeIf { isProgressMark(habit, it) }
                        ?: "·",
                )
                true
            }

            Scaffold(
                modifier = Modifier.screenTitle(stringResource(Res.string.app_name)),
                topBar = {
                    HomeViewTabs(
                        selected = settings.homeView,
                        onSelect = { view ->
                            coroutineScope.launch {
                                settingsStore.update(settingsStore.current.copy(homeView = view))
                            }
                        },
                    )
                },
                bottomBar = {
                    BottomBar {
                        BottomBarButton(
                            icon = Icons.Filled.CalendarMonth,
                            text = stringResource(Res.string.calendar),
                            onClick = { navigator.push(CalendarPage(services, settingsStore)) },
                            modifier = Modifier.align(Alignment.CenterStart),
                        )
                        BottomBarButton(
                            icon = Icons.Filled.Settings,
                            text = stringResource(Res.string.settings),
                            onClick = { navigator.push(SettingsPage(settingsStore, services)) },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }
                },
                floatingActionButtonPosition = FabPosition.Center,
                floatingActionButton = {
                    // Scaffold lifts the FAB 16.dp above the bar; shift it so it protrudes 12.dp.
                    FloatingActionButton(
                        onClick = ::addHabit,
                        modifier = Modifier.offset(y = 52.dp),
                        containerColor = currentColorScheme().inversePrimary,
                        contentColor = currentColorScheme().secondary,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(Res.string.add_habit),
                        )
                    }
                },
            ) { contentPadding ->
                when (settings.homeView) {
                    HomeView.TODAY -> TodayHabitList(
                        habits = sortedHabits,
                        marks = marks,
                        today = today.toString(),
                        completenessType = settings.completenessType,
                        onMarkChange = ::saveMark,
                        onDayStateClick = { selectedDayState = it },
                        onHabitClick = {
                            editingHabit = it
                            habitError = null
                            showHabitDialog = true
                        },
                        onHabitLongClick = { habit ->
                            navigator.push(DetailedPage(habit, services, today, settingsStore.current.weekStart))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .padding(top = 4.dp),
                    )
                    HomeView.WEEKLY -> WeeklyHabitList(
                        habits = sortedHabits,
                        marks = marks,
                        weekDates = currentWeekDates(today, settings.weekStart),
                        today = today.toString(),
                        completenessType = settings.completenessType,
                        onDayStateClick = { selectedDayState = it },
                        onDayStateLongClick = { deletingDayState = it },
                        onHabitClick = {
                            editingHabit = it
                            habitError = null
                            showHabitDialog = true
                        },
                        onHabitLongClick = { habit ->
                            navigator.push(DetailedPage(habit, services, today, settingsStore.current.weekStart))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .padding(top = 4.dp),
                    )
                    HomeView.OVERALL -> CalendarTable(
                        habits = sortedHabits,
                        dates = dates,
                        today = today.toString(),
                        weekStart = settingsStore.current.weekStart,
                        dateFormat = settingsStore.current.dateFormat,
                        completenessType = settingsStore.current.completenessType,
                        dayState = current.dayStates,
                        onDayStateClick = { selectedDayState = it },
                        onDayStateLongClick = { deletingDayState = it },
                        onDateClick = { date ->
                            coroutineScope.launch {
                                try {
                                    // Days before the habit creation are not part of it.
                                    val skipped = services.dayStates.skipDay(
                                        date,
                                        current.habits
                                            .filterNot { it.isArchived || it.isBeforeCreation(date, null) }
                                            .map { it.id },
                                    )
                                    if (skipped.isNotEmpty()) {
                                        state = current.copy(
                                            // Reloaded: `updatedAt` of the habits has changed.
                                            habits = services.habits.getAll(),
                                            dayStates = current.dayStates + skipped,
                                        )
                                    }
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    state = HomePageState.Failed(error.message)
                                }
                            }
                        },
                        onProgressClick = {
                            navigator.push(
                                MetricsPage(
                                    current.habits,
                                    current.dayStates,
                                    current.checkIns,
                                    today,
                                    settingsStore.current.weekStart,
                                ),
                            )
                        },
                        onHabitClick = {
                            editingHabit = it
                            habitError = null
                            showHabitDialog = true
                        },
                        onHabitLongClick = { habit ->
                            navigator.push(DetailedPage(habit, services, today, settingsStore.current.weekStart))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .padding(top = 4.dp),
                    )
                }
            }

            if (showHabitDialog) {
                val habitToEdit = editingHabit
                HabitEditorDialog(
                    habit = habitToEdit,
                    isSaving = isHabitSaving,
                    error = habitError,
                    weekStart = settingsStore.current.weekStart,
                    onDismiss = {
                        showHabitDialog = false
                        editingHabit = null
                    },
                    onSave = { title, icon, color, remarks, activeDays, isArchived, targetValue, targetType, isNegative ->
                        isHabitSaving = true
                        habitError = null
                        coroutineScope.launch {
                            try {
                                val habits = services.habits.save(
                                    id = habitToEdit?.id,
                                    draft = HabitDraft(
                                        title, icon, color, remarks, activeDays, isArchived,
                                        targetValue, targetType, isNegative,
                                    ),
                                    weekStart = settingsStore.current.weekStart,
                                )
                                val dayStates = services.dayStates.getRange(dates.first(), lastLoadedDate)
                                state = current.copy(habits = habits, dayStates = dayStates)
                                showHabitDialog = false
                                editingHabit = null
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                habitError = error.message ?: unknownDatabaseError
                            } finally {
                                isHabitSaving = false
                            }
                        }
                    },
                    onDelete = habitToEdit?.let { habit ->
                        {
                            isHabitSaving = true
                            habitError = null
                            coroutineScope.launch {
                                try {
                                    services.habits.delete(habit.id)
                                    state = current.copy(
                                        habits = current.habits.filterNot { it.id == habit.id },
                                        dayStates = current.dayStates.filterNot {
                                            it.habitId == habit.id
                                        },
                                    )
                                    showHabitDialog = false
                                    editingHabit = null
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    habitError = error.message ?: unknownDatabaseError
                                } finally {
                                    isHabitSaving = false
                                }
                            }
                        }
                    },
                )
            }

            selectedDayState?.let { selected ->
                current.habits.firstOrNull { it.id == selected.habitId }?.let { habit ->
                    DayStateDialog(
                        dayState = selected,
                        habit = habit,
                        dateFormat = settingsStore.current.dateFormat,
                        completenessType = settingsStore.current.completenessType,
                        saveError = dayStateSaveError,
                        isSaving = isDayStateSaving,
                        onStatusChange = { mark ->
                            val updated = selected.copy(mark = mark)
                            selectedDayState = updated
                            dayStateSaveError = null
                            isDayStateSaving = true
                            coroutineScope.launch {
                                try {
                                    services.dayStates.setMark(updated)
                                    val updatedDayStates = current.dayStates
                                        .filterNot {
                                            it.habitId == updated.habitId &&
                                                it.date == updated.date
                                        } + updated
                                    state = current.copy(
                                        // Reloaded: `updatedAt` of the habit has changed.
                                        habits = services.habits.getAll(),
                                        dayStates = updatedDayStates,
                                    )
                                    selectedDayState = null
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    dayStateSaveError =
                                        error.message ?: unknownDatabaseError
                                } finally {
                                    isDayStateSaving = false
                                }
                            }
                        },
                        onDismiss = {
                            selectedDayState = null
                            dayStateSaveError = null
                        },
                    )
                }
            }

            if (isCheckInDue && settings.isCheckInEnabled) {
                CheckInDialog(
                    date = today.toString(),
                    onDone = { checkIn ->
                        isCheckInDue = false
                        coroutineScope.launch {
                            try {
                                services.checkIns.save(checkIn)
                                val latest = state as? HomePageState.Loaded ?: return@launch
                                state = latest.copy(
                                    checkIns = latest.checkIns.filterNot { it.date == checkIn.date } + checkIn,
                                )
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                state = HomePageState.Failed(error.message)
                            }
                        }
                    },
                    onStop = {
                        isCheckInDue = false
                        coroutineScope.launch {
                            settingsStore.update(settingsStore.current.copy(isCheckInEnabled = false))
                        }
                    },
                )
            }

            deletingDayState?.let { deleting ->
                fun delete() {
                    deletingDayState = null
                    coroutineScope.launch {
                        try {
                            services.dayStates.deleteMark(deleting.habitId, deleting.date)
                            state = current.copy(
                                // Reloaded: `updatedAt` of the habit has changed.
                                habits = services.habits.getAll(),
                                dayStates = current.dayStates.filterNot {
                                    it.habitId == deleting.habitId &&
                                        it.date == deleting.date
                                },
                            )
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            state = HomePageState.Failed(error.message)
                        }
                    }
                }

                AlertDialog(
                    onDismissRequest = { deletingDayState = null },
                    modifier = Modifier.popupShortcuts(onEnter = ::delete),
                    title = { Text(stringResource(Res.string.delete_day_state_confirmation)) },
                    confirmButton = {
                        TextButton(
                            onClick = ::delete,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = currentColorScheme().error,
                            ),
                        ) {
                            Text(stringResource(Res.string.delete))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { deletingDayState = null }) {
                            Text(stringResource(Res.string.cancel))
                        }
                    },
                )
            }
        }
    }
}

private sealed interface HomePageState {
    data object Loading : HomePageState
    data class Loaded(
        val habits: List<Habit>,
        val dayStates: List<DayState>,
        val checkIns: List<CheckIn> = emptyList(),
    ) : HomePageState
    data class Failed(val message: String?) : HomePageState
}
