package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.ThemeMode
import com.example.ui.MainViewModel
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.FreeSlotsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.sheets.ExportSheet
import com.example.ui.sheets.NlpQuickAddSheet
import com.example.ui.sheets.TemplatesSheet
import com.example.ui.theme.SmartCalendarTheme

enum class AppRoute(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Filled.Today, Icons.Outlined.Today),
    CALENDAR("calendar", R.string.nav_calendar, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    FREE_SLOTS("free_slots", R.string.nav_free_slots, Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (uiState.settings.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            SmartCalendarTheme(darkTheme = darkTheme) {
                SmartCalendarRoot(viewModel = viewModel, uiState = uiState)
            }
        }
    }
}

@Composable
private fun SmartCalendarRoot(
    viewModel: MainViewModel,
    uiState: com.example.ui.MainUiState
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoute.HOME.route
    val snackbarHostState = remember { SnackbarHostState() }
    var autoFocusCalendarSearch by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            val result = snackbarHostState.showSnackbar(
                message = msg.text,
                actionLabel = msg.undoLabel,
                withDismissAction = true,
                duration = if (msg.undoOp != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && msg.undoOp != null) {
                viewModel.undo(msg.undoOp)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.openQuickAddFromText("") },
                    shape = RoundedCornerShape(999.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.fab_quick_add)) },
                    modifier = Modifier.testTag("fab_quick_add")
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppRoute.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    autoFocusCalendarSearch = false
                                    navController.navigate(dest.route) {
                                        popUpTo(AppRoute.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppRoute.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    autoFocusCalendarSearch = false
                                    navController.navigate(dest.route) {
                                        popUpTo(AppRoute.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.HOME.route
                    ) {
                        composable(AppRoute.HOME.route) {
                            HomeScreen(
                                uiState = uiState,
                                onSelectDay = viewModel::selectDay,
                                onQuickBarTextChange = viewModel::updateQuickBarText,
                                onSubmitQuickNlp = { text -> viewModel.openQuickAddFromText(text) },
                                onOpenQuickAddPrefilled = viewModel::openQuickAddPrefilled,
                                onEditEvent = viewModel::openEditEvent,
                                onDuplicateEvent = viewModel::duplicateEvent,
                                onDeleteEvent = viewModel::deleteEvent,
                                onToggleTheme = viewModel::toggleQuickTheme,
                                onNavigateToCalendarSearch = {
                                    autoFocusCalendarSearch = true
                                    navController.navigate(AppRoute.CALENDAR.route) {
                                        popUpTo(AppRoute.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onNotify = viewModel::notifyMessage
                            )
                        }

                        composable(AppRoute.CALENDAR.route) {
                            CalendarScreen(
                                uiState = uiState,
                                autoFocusSearch = autoFocusCalendarSearch,
                                onSelectDay = viewModel::selectDay,
                                onShiftMonth = viewModel::shiftCalendarMonth,
                                onOpenExport = { viewModel.openExportSheet(true) },
                                onEditEvent = viewModel::openEditEvent,
                                onDuplicateEvent = viewModel::duplicateEvent,
                                onDeleteEvent = viewModel::deleteEvent,
                                onDeleteEvents = viewModel::deleteEvents
                            )
                        }

                        composable(AppRoute.FREE_SLOTS.route) {
                            FreeSlotsScreen(
                                uiState = uiState,
                                onReserveSlot = viewModel::openQuickAddPrefilled,
                                onUpdateWorkHours = viewModel::setWorkHours
                            )
                        }

                        composable(AppRoute.SETTINGS.route) {
                            SettingsScreen(
                                uiState = uiState,
                                onSetGlobalReminderEnabled = viewModel::setGlobalReminderEnabled,
                                onSetGlobalReminderOffset = viewModel::setGlobalReminderOffset,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetWorkHours = viewModel::setWorkHours,
                                onOpenTemplates = { viewModel.openTemplatesSheet(true) },
                                onOpenExport = { viewModel.openExportSheet(true) },
                                onBackupToUri = viewModel::backupToUri,
                                onRestoreFromUri = viewModel::restoreFromUri
                            )
                        }
                    }
                }
            }
        }

        if (uiState.quickAdd.visible) {
            NlpQuickAddSheet(
                state = uiState.quickAdd,
                templates = uiState.templates,
                onRawTextChange = viewModel::updateQuickAddRawText,
                onApplyTemplate = viewModel::applyTemplate,
                onUpdateFields = viewModel::updateQuickAddFields,
                onSave = viewModel::saveQuickAdd,
                onDismiss = viewModel::closeQuickAdd
            )
        }

        if (uiState.showExportSheet) {
            ExportSheet(
                eventsForRange = viewModel::eventsForExport,
                onExportCsv = viewModel::exportCsvToUri,
                onExportPdf = viewModel::exportPdfToUri,
                onNotify = viewModel::notifyMessage,
                onDismiss = { viewModel.openExportSheet(false) }
            )
        }

        if (uiState.showTemplatesSheet) {
            TemplatesSheet(
                templates = uiState.templates,
                onSaveTemplate = viewModel::saveTemplate,
                onDeleteTemplate = viewModel::deleteTemplate,
                onDismiss = { viewModel.openTemplatesSheet(false) }
            )
        }
    }
}
