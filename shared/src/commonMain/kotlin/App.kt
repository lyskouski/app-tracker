// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.annotation.ExperimentalVoyagerApi
import cafe.adriel.voyager.navigator.LocalNavigatorSaver
import cafe.adriel.voyager.navigator.Navigator
import kotlinx.coroutines.CancellationException
import com.tercad.zwyka.defines.LocalAppLocale
import com.tercad.zwyka.state.AppSettingsStore

import com.tercad.zwyka.core.files.FileTransfer
import com.tercad.zwyka.core.files.LocalFileTransfer
import com.tercad.zwyka.core.files.NoFileTransfer
import com.tercad.zwyka.core.notifications.NoReminderScheduler
import com.tercad.zwyka.core.notifications.ReminderScheduler
import com.tercad.zwyka.core.security.Biometrics
import com.tercad.zwyka.core.security.LocalBiometrics
import com.tercad.zwyka.core.security.NoBiometrics
import com.tercad.zwyka.infrastructures.Database
import com.tercad.zwyka.infrastructures.createServices
import com.tercad.zwyka.defines.ColorSchemeDark
import com.tercad.zwyka.defines.ColorSchemeLight
import com.tercad.zwyka.defines.LocalColorScheme
import com.tercad.zwyka.defines.ThemeMode
import com.tercad.zwyka.pages.HomePage
import com.tercad.zwyka.pages.LockScreen
import com.tercad.zwyka.pages.SettingsPage
import com.tercad.zwyka.pages.SyncPage
import com.tercad.zwyka.pages.WelcomePage
import com.tercad.zwyka.state.inMemoryNavigatorSaver
import com.tercad.zwyka.state.rememberInMemory
import com.tercad.zwyka.widgets.ShortcutsHost

@OptIn(ExperimentalVoyagerApi::class)
@Composable
fun App(
    database: Database? = null,
    initializeDatabase: suspend () -> Unit = {},
    reminderScheduler: ReminderScheduler = NoReminderScheduler,
    fileTransfer: FileTransfer = NoFileTransfer,
    biometrics: Biometrics = NoBiometrics,
    prepareLanguage: suspend (tag: String?) -> Unit = {},
) {
    val systemDark = isSystemInDarkTheme()

    val services = remember(database, reminderScheduler) {
        database?.createServices(reminderScheduler)
    }
    val settingsStore = rememberInMemory { AppSettingsStore(services?.settings) }
    val colorScheme = when (settingsStore.current.themeMode) {
        ThemeMode.LIGHT -> ColorSchemeLight
        ThemeMode.DARK -> ColorSchemeDark
        ThemeMode.SYSTEM -> if (systemDark) ColorSchemeDark else ColorSchemeLight
    }
    var settingsLoaded by remember(services) { mutableStateOf(false) }
    var shownLanguage by remember(services) { mutableStateOf<String?>(null) }

    suspend fun showLanguage(tag: String?) {
        try {
            prepareLanguage(tag)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // The language is shown anyway, only symbols of a missing font are not
        }
        shownLanguage = tag
    }

    LaunchedEffect(settingsStore) {
        try {
            initializeDatabase()
            settingsStore.load()
            services?.reminders?.sync()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Defaults are used; the home page reports database failures
        }
        showLanguage(settingsStore.current.language)
        settingsLoaded = true
    }

    if (!settingsLoaded) return

    val language = settingsStore.current.language
    LaunchedEffect(language) {
        if (language != shownLanguage) showLanguage(language)
    }

    CompositionLocalProvider(
        LocalColorScheme provides colorScheme,
        LocalAppLocale provides shownLanguage,
        LocalFileTransfer provides fileTransfer,
        LocalBiometrics provides biometrics,
    ) {
        // Accepted terms replace the welcome page by the home page
        key(shownLanguage, settingsStore.current.isTermsAccepted) {
            MaterialTheme(colorScheme = colorScheme, shapes = AppShapes) {
                // A set PIN code locks the app until it (or biometrics) is confirmed
                if (settingsStore.current.isProtected && !settingsStore.isUnlocked) {
                    LockScreen(settingsStore)
                    return@MaterialTheme
                }
                val screens = remember {
                    if (!settingsStore.current.isTermsAccepted) return@remember listOf(WelcomePage(settingsStore))
                    val home = HomePage(services, initializeDatabase, settingsStore)
                    buildList {
                        add(home)
                        if (settingsStore.reopenSettings) add(SettingsPage(settingsStore, services))
                        if (settingsStore.reopenSync && services != null) add(SyncPage(settingsStore, services))
                    }.also {
                        settingsStore.reopenSettings = false
                        settingsStore.reopenSync = false
                    }
                }
                ShortcutsHost {
                    CompositionLocalProvider(LocalNavigatorSaver provides inMemoryNavigatorSaver()) {
                        Navigator(screens = screens)
                    }
                }
            }
        }
    }
}

// Popups (dialogs) are less rounded than the Material default of 28.dp
private val AppShapes = Shapes(extraLarge = RoundedCornerShape(12.dp))
