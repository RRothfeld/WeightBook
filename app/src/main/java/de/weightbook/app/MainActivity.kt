package de.weightbook.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.data.prefs.LocaleHelper
import de.weightbook.app.ui.MainViewModel
import de.weightbook.app.ui.components.WeightEntryDialog
import de.weightbook.app.ui.screens.DiaryScreen
import de.weightbook.app.ui.screens.OverviewScreen
import de.weightbook.app.ui.screens.SettingsScreen
import de.weightbook.app.ui.theme.WeightBookTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class AppTab(@StringRes val labelRes: Int) {
    OVERVIEW(R.string.tab_overview),
    DIARY(R.string.tab_diary),
    SETTINGS(R.string.tab_settings)
}

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as WeightBookApp).weightRepository)
    }

    private var pendingOpenAddDialog by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            WeightBookTheme(themeMode = state.settings.themeMode) {
                WeightBookRoot(
                    viewModel = viewModel,
                    openAddDialogSignal = pendingOpenAddDialog,
                    onConsumeOpenAddDialogSignal = { pendingOpenAddDialog = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val profileId = intent?.getLongExtra(EXTRA_PROFILE_ID, -1L) ?: -1L
        if (profileId > 0L) {
            viewModel.selectProfile(profileId)
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_ADD_DIALOG, false) == true) {
            pendingOpenAddDialog = true
        }
    }

    companion object {
        const val EXTRA_PROFILE_ID = "extra_profile_id"
        const val EXTRA_OPEN_ADD_DIALOG = "extra_open_add_dialog"
    }
}

@Composable
private fun WeightBookRoot(
    viewModel: MainViewModel,
    openAddDialogSignal: Boolean,
    onConsumeOpenAddDialogSignal: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(AppTab.OVERVIEW) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<WeightEntryEntity?>(null) }

    val locale = remember(state.settings.appLanguage) {
        LocaleHelper.resolveLocale(state.settings.appLanguage)
    }

    LaunchedEffect(openAddDialogSignal) {
        if (openAddDialogSignal) {
            currentTab = AppTab.OVERVIEW
            showAddDialog = true
            onConsumeOpenAddDialogSignal()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setReminderEnabled(true)
        } else {
            viewModel.showMessage(R.string.msg_notification_denied)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val csv = viewModel.generateCsvExport()
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                viewModel.showMessage(
                    if (ok) R.string.msg_csv_exported else R.string.msg_csv_export_failed
                )
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        }
                    }.getOrNull()
                }
                if (content != null) {
                    viewModel.importCsv(content)
                } else {
                    viewModel.showMessage(R.string.msg_csv_read_failed)
                }
            }
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        val text = if (msg.formatArgs.isEmpty()) {
            context.getString(msg.resId)
        } else {
            context.getString(msg.resId, *msg.formatArgs.toTypedArray())
        }
        snackbarHostState.showSnackbar(text)
        viewModel.clearMessage()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = currentTab == AppTab.OVERVIEW,
                    onClick = { currentTab = AppTab.OVERVIEW },
                    icon = { Icon(Icons.Rounded.ShowChart, contentDescription = null) },
                    label = { Text(stringResource(AppTab.OVERVIEW.labelRes)) }
                )
                NavigationBarItem(
                    selected = currentTab == AppTab.DIARY,
                    onClick = { currentTab = AppTab.DIARY },
                    icon = { Icon(Icons.Rounded.FormatListBulleted, contentDescription = null) },
                    label = { Text(stringResource(AppTab.DIARY.labelRes)) }
                )
                NavigationBarItem(
                    selected = currentTab == AppTab.SETTINGS,
                    onClick = { currentTab = AppTab.SETTINGS },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text(stringResource(AppTab.SETTINGS.labelRes)) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.OVERVIEW -> OverviewScreen(
                    state = state,
                    locale = locale,
                    onSelectProfile = viewModel::selectProfile,
                    onSelectRange = viewModel::setChartRange,
                    onSelectChartMode = viewModel::setChartMode,
                    onSelectAverageBucket = viewModel::setAverageBucket,
                    onToggleXAxisScale = viewModel::toggleChartXAxisScale,
                    onToggleBmiZone = viewModel::toggleShowBmiZone,
                    onOpenAddDialog = { showAddDialog = true }
                )

                AppTab.DIARY -> DiaryScreen(
                    state = state,
                    locale = locale,
                    onSelectProfile = viewModel::selectProfile,
                    onAddEntry = { showAddDialog = true },
                    onEditEntry = { editingEntry = it }
                )

                AppTab.SETTINGS -> SettingsScreen(
                    state = state,
                    locale = locale,
                    onSelectProfile = viewModel::selectProfile,
                    onAddProfile = viewModel::addProfile,
                    onUpdateProfile = viewModel::updateProfile,
                    onDeleteProfile = viewModel::deleteProfile,
                    onSelectUnit = viewModel::setWeightUnit,
                    onToggleReminder = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.setReminderEnabled(true)
                            } else {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            viewModel.setReminderEnabled(enabled)
                        }
                    },
                    onChangeReminderTime = viewModel::setReminderTime,
                    onToggleReminderSkipLogged = viewModel::setReminderSkipIfLoggedToday,
                    onExportCsv = {
                        exportCsvLauncher.launch("weightbook_backup_${LocalDate.now()}.csv")
                    },
                    onImportCsv = {
                        importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    },
                    onSelectTheme = viewModel::setThemeMode,
                    onSelectLanguage = { lang ->
                        viewModel.setAppLanguage(lang)
                        LocaleHelper.applyAppLanguage(lang)
                    }
                )
            }
        }
    }

    if (showAddDialog) {
        WeightEntryDialog(
            initialEntry = null,
            defaultWeightKg = state.latestEntry?.weightKg ?: 75.0,
            weightUnit = state.settings.weightUnit,
            locale = locale,
            onDismiss = { showAddDialog = false },
            onSave = { weightKg, ts ->
                viewModel.addEntry(weightKg, ts)
                showAddDialog = false
            }
        )
    }

    editingEntry?.let { entry ->
        WeightEntryDialog(
            initialEntry = entry,
            defaultWeightKg = entry.weightKg,
            weightUnit = state.settings.weightUnit,
            locale = locale,
            onDismiss = { editingEntry = null },
            onSave = { weightKg, ts ->
                viewModel.updateEntry(entry.copy(weightKg = weightKg, timestampEpochMs = ts))
                editingEntry = null
            },
            onDelete = {
                viewModel.deleteEntry(entry)
                editingEntry = null
            }
        )
    }
}
