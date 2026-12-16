/*
 * Copyright 2019-2026, Tomasz Żebrowski
 *
 * <p>Licensed to the Apache Software Foundation (ASF) under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional information regarding
 * copyright ownership. The ASF licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the License. You may obtain a
 * copy of the License at
 *
 * <p>http://www.apache.org/licenses/LICENSE-2.0
 *
 * <p>Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either
 * express or implied. See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.obd.graphs.activity

import android.graphics.Typeface
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import androidx.core.os.bundleOf
import androidx.core.view.GravityCompat
import androidx.navigation.ui.NavigationUI
import org.obd.graphs.R
import org.obd.graphs.bl.datalogger.DataLoggerRepository
import org.obd.graphs.getContext
import org.obd.graphs.preferences.PREFERENCE_SCREEN_KEY
import org.obd.graphs.preferences.PREFERENCE_SCREEN_OPEN_DIALOG
import org.obd.graphs.preferences.Prefs
import org.obd.graphs.preferences.isEnabled
import org.obd.graphs.preferences.updateInt
import org.obd.graphs.renderer.api.ScreenExtensions
import org.obd.graphs.ui.common.COLOR_CARDINAL
import org.obd.graphs.ui.common.COLOR_PHILIPPINE_GREEN
import org.obd.graphs.ui.extension.PREF_SCREEN_EXTENSION_LAST
import org.obd.graphs.ui.extension.drawerMenuItemId
import org.obd.graphs.ui.extension.settingsMenuItemId
import org.obd.graphs.ui.extension.viewsMenuItemId

private fun phoneExtensions() = ScreenExtensions.all().filter { it.phone() }

internal const val NAVIGATION_BUTTONS_VISIBILITY_CHANGED = "navigation.buttons.changes.event"
internal const val PREF_NAVIGATION_LAST_VISITED_SCREEN = "pref.navigation.last_visited.screen"
internal const val PREF_NAVIGATION_LAST_VISITED_SCREEN_ENABLED =
    "pref.views.navigation.navigate_last_visited_view"

// openDialog: also open the screen's main dialog (PreferencesFragment.openScreenDialogFor), e.g. from a notification.
fun navigateToPreferencesScreen(
    navigateToPrefKey: String,
    openDialog: Boolean = false
) {
    (getContext() as MainActivity).navController {
        it.navigate(
            R.id.nav_preferences,
            bundleOf(PREFERENCE_SCREEN_KEY to navigateToPrefKey, PREFERENCE_SCREEN_OPEN_DIALOG to openDialog)
        )
    }
}

fun navigateToScreen(id: Int) {
    try {
        (getContext() as MainActivity).navController {
            it.navigate(id, null)
        }
        Prefs.updateInt(PREF_NAVIGATION_LAST_VISITED_SCREEN, id)
    } catch (e: IllegalArgumentException) {
        Log.e(LOG_TAG, "Most probably the $id is not the navigation id.", e)
    }
}

internal fun MainActivity.setupBottomBarNavigation() {
    bottomAppBar {
        it.setOnMenuItemClickListener { item ->
            NavigationRouter.navigate(this, item.itemId)
            true
        }
    }
}

internal fun MainActivity.setupNavigationViewNavigation() {
    leftAppBar { navigationView ->
        navigationView.setNavigationItemSelectedListener { item ->
            if (NavigationRouter.navigate(this, item.itemId)) {
                drawerLayout.closeDrawer(GravityCompat.START)
            } else {
                Log.e(LOG_TAG, "Unknown Navigation menu item ${item.itemId}")
            }
            true
        }
    }
}

internal fun MainActivity.setupNavigationBar() {
    val navPreferences = NavigationRouter.getPreferences()
    leftAppBar { leftNav ->
        leftNav.menu.run {
            findItem(R.id.left_nav_trip_info)?.isVisible =
                navPreferences.tripInfoViewEnabled

            findItem(R.id.left_nav_drag_racing)?.isVisible =
                navPreferences.dragRacingViewEnabled

            findItem(R.id.left_nav_performance)?.isVisible =
                navPreferences.performanceViewEnabled

            phoneExtensions().forEach { ext ->
                val id = ext.identity.id()
                if (findItem(drawerMenuItemId(id)) == null) {
                    val title = ext.title(this@setupNavigationBar)
                    val subMenu = addSubMenu(title)
                    subMenu
                        .add(Menu.NONE, drawerMenuItemId(id), Menu.NONE, title)
                        .setIcon(ext.icon)
                        .isCheckable = true
                    if (ext.preferences() != null) {
                        subMenu
                            .add(Menu.NONE, settingsMenuItemId(id), Menu.NONE, R.string.pref_settings)
                            .isCheckable = true
                    }
                }
            }
        }
    }

    navController { navController ->
        bottomAppBar {
            it.setOnApplyWindowInsetsListener(null)
            it.menu.run {
                findItem(R.id.navigation_giulia).isVisible =
                    navPreferences.giuliaViewEnabled

                findItem(R.id.navigation_gauge).isVisible =
                    navPreferences.gaugeViewEnabled

                findItem(R.id.navigation_dashboard).isVisible =
                    navPreferences.dashViewEnabled

                findItem(R.id.navigation_graph).isVisible =
                    navPreferences.graphViewEnabled

                findItem(R.id.ctx_menu_drag_racing_view)?.isVisible =
                    navPreferences.dragRacingViewEnabled

                findItem(R.id.ctx_menu_performance_view)?.isVisible =
                    navPreferences.performanceViewEnabled

                findItem(R.id.ctx_menu_trip_info_view)?.isVisible =
                    navPreferences.tripInfoViewEnabled

                findItem(R.id.ctx_menu_views)?.subMenu?.let { views ->
                    phoneExtensions().forEach { ext ->
                        val id = ext.identity.id()
                        if (views.findItem(viewsMenuItemId(id)) == null) {
                            views
                                .add(Menu.NONE, viewsMenuItemId(id), Menu.NONE, ext.title(this@setupNavigationBar))
                                .setIcon(ext.icon)
                                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM or MenuItem.SHOW_AS_ACTION_WITH_TEXT)
                        }
                    }
                }

                findItem(R.id.ctx_menu_views)?.isVisible =
                    navPreferences.tripInfoViewEnabled ||
                    navPreferences.performanceViewEnabled ||
                    navPreferences.dragRacingViewEnabled ||
                    phoneExtensions().isNotEmpty()
            }
        }

        val context = this

        NavigationUI.setupWithNavController(
            findViewById(R.id.bottom_app_bar),
            navController,
            appBarConfiguration
        )
        navController.addOnDestinationChangedListener { _, destination, _ ->

            bottomAppBar {
                it.menu.run {
                    listOf(
                        R.id.ctx_menu_view_configuration,
                        R.id.ctx_menu_pids_to_display
                    ).forEach { id ->
                        findItem(id)?.let { item ->
                            item.title =
                                SpannableString(item.title.toString()).apply {
                                    setSpan(ForegroundColorSpan(COLOR_PHILIPPINE_GREEN), 0, length, 0)
                                    setSpan(StyleSpan(Typeface.BOLD), 0, length, 0)
                                }
                        }
                    }

                    findItem(R.id.ctx_menu_dtc).isVisible = DataLoggerRepository.isDTCEnabled()
                    findItem(R.id.ctx_menu_android_auto)?.let {
                        if (NavigationRouter.isAndroidAutoEnabled(context)) {
                            it.title =
                                SpannableString(it.title.toString()).apply {
                                    setSpan(ForegroundColorSpan(COLOR_PHILIPPINE_GREEN), 0, length, 0)
                                }
                            it.isVisible = true
                        } else {
                            it.isVisible = false
                        }
                    }

                    findItem(R.id.ctx_menu_views).let {
                        it.title =
                            SpannableString(it.title.toString()).apply {
                                setSpan(ForegroundColorSpan(COLOR_CARDINAL), 0, length, 0)
                            }
                    }

                    when (destination.label.toString()) {
                        resources.getString(R.string.navigation_title_graph) -> {
                            findItem(R.id.ctx_menu_view_custom_action_1).isVisible = true
                            findItem(R.id.ctx_menu_view_custom_action_1).title =
                                resources.getString(R.string.pref_graph_trips_selected)

                            findItem(R.id.ctx_menu_submenu_filters).isVisible = true

                            val spanString =
                                SpannableString(
                                    "${resources.getString(R.string.pref_graph_view_filters)} (${NavigationRouter.getGraphFilterSource()})"
                                )
                            spanString.setSpan(
                                ForegroundColorSpan(COLOR_PHILIPPINE_GREEN),
                                0,
                                spanString.length,
                                0
                            )
                            findItem(R.id.ctx_menu_submenu_filters).title = spanString
                        }

                        resources.getString(R.string.navigation_title_giulia) -> {
                            findItem(R.id.ctx_menu_view_custom_action_1).title =
                                resources.getString(R.string.pref_giulia_apply_graph_filter)
                            findItem(R.id.ctx_menu_view_custom_action_1).isVisible = true
                        }

                        else -> {
                            findItem(R.id.ctx_menu_view_custom_action_1).isVisible = false
                            findItem(R.id.ctx_menu_submenu_filters).isVisible = false
                        }
                    }
                }
            }
        }
    }
}

internal fun navigateToLastVisitedScreen() {
    val lastVisitedScreen = Prefs.getInt(PREF_NAVIGATION_LAST_VISITED_SCREEN, -1)
    if (lastVisitedScreen != -1 && Prefs.isEnabled(PREF_NAVIGATION_LAST_VISITED_SCREEN_ENABLED)) {
        Log.i(LOG_TAG, "Loading last visited view: $lastVisitedScreen")
        if (lastVisitedScreen == R.id.nav_extension) {
            // The extension may be missing from this build: then stay on the start screen.
            val extensionId = Prefs.getInt(PREF_SCREEN_EXTENSION_LAST, -1)
            if (ScreenExtensions.find(extensionId) != null) {
                NavigationRouter.navigateToExtension(extensionId)
            }
        } else {
            navigateToScreen(lastVisitedScreen)
        }
    }
}
