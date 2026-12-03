// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import com.tercad.zwyka.components.PinConfirmDialog
import com.tercad.zwyka.components.PinSetupDialog
import com.tercad.zwyka.core.security.LocalBiometrics
import com.tercad.zwyka.core.security.hashPin
import com.tercad.zwyka.core.security.verifyPin
import com.tercad.zwyka.resources.biometrics_prompt
import com.tercad.zwyka.resources.biometrics_use
import com.tercad.zwyka.resources.cancel
import com.tercad.zwyka.resources.check_in_enabled
import com.tercad.zwyka.resources.pin_disable
import com.tercad.zwyka.resources.pin_disable_confirm
import com.tercad.zwyka.resources.pin_set
import com.tercad.zwyka.resources.protection
import com.tercad.zwyka.resources.protection_note
import com.tercad.zwyka.widgets.SwitchRow
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.tercad.zwyka.components.LanguageField
import com.tercad.zwyka.defines.completenessTypeOptions
import com.tercad.zwyka.defines.currentColorScheme
import com.tercad.zwyka.defines.dateFormatOptions
import com.tercad.zwyka.defines.habitOrderByOptions
import com.tercad.zwyka.defines.sortDirectionOptions
import com.tercad.zwyka.defines.themeModeOptions
import com.tercad.zwyka.defines.weekStartOptions
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.completeness_type
import com.tercad.zwyka.resources.date_format
import com.tercad.zwyka.resources.habit_order_by
import com.tercad.zwyka.resources.info
import com.tercad.zwyka.resources.months_short
import com.tercad.zwyka.resources.settings
import com.tercad.zwyka.resources.sort_direction
import com.tercad.zwyka.resources.sync
import com.tercad.zwyka.resources.start_of_week
import com.tercad.zwyka.resources.theme_mode
import com.tercad.zwyka.state.AppSettingsStore
import com.tercad.zwyka.core.Services
import com.tercad.zwyka.widgets.BottomBar
import com.tercad.zwyka.widgets.BottomBarBackButton
import com.tercad.zwyka.widgets.BottomBarButton
import com.tercad.zwyka.widgets.DropdownField
import com.tercad.zwyka.widgets.Heading
import com.tercad.zwyka.widgets.screenTitle
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

@Composable
private fun ProtectionSection(settingsStore: AppSettingsStore) {
    val scope = rememberCoroutineScope()
    val biometrics = LocalBiometrics.current
    val isBiometricsAvailable = remember(biometrics) { biometrics.isAvailable() }
    val settings = settingsStore.current
    var isSettingPin by remember { mutableStateOf(false) }
    var isDisabling by remember { mutableStateOf(false) }
    val promptTitle = stringResource(Res.string.biometrics_prompt)
    val cancel = stringResource(Res.string.cancel)

    Heading(
        text = stringResource(Res.string.protection),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(stringResource(Res.string.protection_note), color = currentColorScheme().onSurface)

    val pinHash = settings.pinHash
    if (pinHash == null) {
        OutlinedButton(onClick = { isSettingPin = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Lock, contentDescription = null)
            Text(stringResource(Res.string.pin_set), modifier = Modifier.padding(start = 8.dp))
        }
    } else {
        if (isBiometricsAvailable) {
            SwitchRow(
                checked = settings.isBiometricsEnabled,
                onCheckedChange = { enable ->
                    scope.launch {
                        try {
                            if (enable && !biometrics.authenticate(promptTitle, cancel)) return@launch
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            return@launch
                        }
                        settingsStore.update(settingsStore.current.copy(isBiometricsEnabled = enable))
                    }
                },
                label = stringResource(Res.string.biometrics_use),
            )
        }
        OutlinedButton(onClick = { isDisabling = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.LockOpen, contentDescription = null)
            Text(stringResource(Res.string.pin_disable), modifier = Modifier.padding(start = 8.dp))
        }
    }

    if (isSettingPin) {
        PinSetupDialog(
            onDismiss = { isSettingPin = false },
            onSave = { pin ->
                isSettingPin = false
                settingsStore.isUnlocked = true
                scope.launch {
                    settingsStore.update(settingsStore.current.copy(pinHash = hashPin(pin), isBiometricsEnabled = false))
                }
            },
        )
    }
    if (isDisabling && pinHash != null) {
        PinConfirmDialog(
            title = stringResource(Res.string.pin_disable),
            confirmText = stringResource(Res.string.pin_disable_confirm),
            verify = { verifyPin(it, pinHash) },
            onDismiss = { isDisabling = false },
            onConfirmed = {
                isDisabling = false
                scope.launch {
                    settingsStore.update(settingsStore.current.copy(pinHash = null, isBiometricsEnabled = false))
                }
            },
        )
    }
}

class SettingsPage(
    private val settingsStore: AppSettingsStore,
    private val services: Services? = null,
) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val settings = settingsStore.current

        Scaffold(
            modifier = Modifier.screenTitle(stringResource(Res.string.settings)),
            containerColor = currentColorScheme().surface,
            bottomBar = {
                BottomBar {
                    BottomBarBackButton(
                        onClick = { navigator.pop() },
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                    services?.let {
                        BottomBarButton(
                            icon = Icons.Filled.Sync,
                            text = stringResource(Res.string.sync),
                            onClick = { navigator.push(SyncPage(settingsStore, it)) },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }
                }
            },
            floatingActionButtonPosition = FabPosition.Center,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { navigator.push(InfoPage(settingsStore)) },
                    modifier = Modifier.offset(y = 52.dp),
                    containerColor = currentColorScheme().inversePrimary,
                    contentColor = currentColorScheme().secondary,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = stringResource(Res.string.info),
                    )
                }
            },
        ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Heading(stringResource(Res.string.settings))

            LanguageField(settingsStore, onBeforeChange = { settingsStore.reopenSettings = true })

            DropdownField(
                label = stringResource(Res.string.theme_mode),
                options = themeModeOptions.map { stringResource(it.label) },
                selectedIndex = themeModeOptions.indexOf(settings.themeMode),
                onSelect = { index ->
                    scope.launch {
                        settingsStore.update(settings.copy(themeMode = themeModeOptions[index]))
                    }
                },
            )

            DropdownField(
                label = stringResource(Res.string.start_of_week),
                options = weekStartOptions.map { stringResource(it.label) },
                selectedIndex = weekStartOptions.indexOf(settings.weekStart),
                onSelect = { index ->
                    scope.launch {
                        settingsStore.update(settings.copy(weekStart = weekStartOptions[index]))
                    }
                },
            )

            val today = remember {
                Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
            }
            val monthNames = stringArrayResource(Res.array.months_short)
            DropdownField(
                label = stringResource(Res.string.date_format),
                options = dateFormatOptions.map { it.format(today, monthNames) },
                selectedIndex = dateFormatOptions.indexOf(settings.dateFormat),
                onSelect = { index ->
                    scope.launch {
                        settingsStore.update(settings.copy(dateFormat = dateFormatOptions[index]))
                    }
                },
            )

            DropdownField(
                label = stringResource(Res.string.habit_order_by),
                options = habitOrderByOptions.map { stringResource(it.label) },
                selectedIndex = habitOrderByOptions.indexOf(settings.habitOrderBy),
                onSelect = { index ->
                    scope.launch {
                        settingsStore.update(settings.copy(habitOrderBy = habitOrderByOptions[index]))
                    }
                },
            )

            DropdownField(
                label = stringResource(Res.string.sort_direction),
                options = sortDirectionOptions.map { stringResource(it.label) },
                selectedIndex = sortDirectionOptions.indexOf(settings.sortDirection),
                onSelect = { index ->
                    scope.launch {
                        settingsStore.update(settings.copy(sortDirection = sortDirectionOptions[index]))
                    }
                },
            )

            DropdownField(
                label = stringResource(Res.string.completeness_type),
                options = completenessTypeOptions.map { stringResource(it.label) },
                selectedIndex = completenessTypeOptions.indexOf(settings.completenessType),
                onSelect = { index ->
                    scope.launch {
                        settingsStore.update(settings.copy(completenessType = completenessTypeOptions[index]))
                    }
                },
            )

            SwitchRow(
                checked = settings.isCheckInEnabled,
                onCheckedChange = { enable ->
                    scope.launch { settingsStore.update(settingsStore.current.copy(isCheckInEnabled = enable)) }
                },
                label = stringResource(Res.string.check_in_enabled),
            )

            ProtectionSection(settingsStore)
        }
        }
    }
}

