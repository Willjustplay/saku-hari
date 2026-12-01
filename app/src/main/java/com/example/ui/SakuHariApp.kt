package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AgendaItem
import com.example.data.AgendaRepository
import com.example.data.BackupImportMode
import com.example.data.BackupPayload
import com.example.data.DataBackupManager
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.LocalDataStore
import com.example.data.MonthlyBudget
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.Wallet
import com.example.integration.AlarmIntegrationManager
import com.example.integration.CalendarIntegrationManager
import com.example.integration.IntegrationPrefsStore
import com.example.viewmodel.AgendaViewModel
import com.example.viewmodel.FinanceViewModel
import kotlinx.coroutines.launch

enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    FINANCE(R.string.nav_finance, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_tab_finance"),
    AGENDA(R.string.nav_agenda, Icons.AutoMirrored.Rounded.EventNote, Icons.AutoMirrored.Outlined.EventNote, "nav_tab_agenda"),
    REPORTS(R.string.nav_reports, Icons.Rounded.PieChart, Icons.Outlined.PieChart, "nav_tab_reports")
}

private sealed interface ActiveSheet {
    data object QuickAddChooser : ActiveSheet
    data object IntegrationCenter : ActiveSheet
    data class TransactionEditor(
        val existing: FinanceTransaction? = null,
        val initialType: TransactionType = TransactionType.EXPENSE
    ) : ActiveSheet
    data class WalletEditor(val existing: Wallet? = null) : ActiveSheet
    data class BudgetEditor(val existing: MonthlyBudget? = null) : ActiveSheet
    data class AgendaEditor(val existing: AgendaItem? = null) : ActiveSheet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SakuHariApp(
    requestedTab: AppTab? = null,
    onRequestedTabConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val localStore = remember(context) { LocalDataStore.getInstance(context) }
    val prefsStore = remember(context) { IntegrationPrefsStore.getInstance(context) }

    val financeViewModel: FinanceViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                FinanceViewModel(FinanceRepository(app.applicationContext))
            }
        }
    )

    val agendaViewModel: AgendaViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                AgendaViewModel(AgendaRepository(app.applicationContext), app.applicationContext)
            }
        }
    )

    val profileName by prefsStore.profileName.collectAsStateWithLifecycle()
    val appearance by prefsStore.appearance.collectAsStateWithLifecycle()
    val localSnapshot by localStore.snapshot.collectAsStateWithLifecycle()
    val integrationSettings by agendaViewModel.integrationSettings.collectAsStateWithLifecycle()
    val upcomingAlarms by agendaViewModel.upcomingAlarms.collectAsStateWithLifecycle()
    val deviceCalendarEvents by agendaViewModel.deviceCalendarEvents.collectAsStateWithLifecycle()
    val isCalendarLoading by agendaViewModel.isCalendarLoading.collectAsStateWithLifecycle()

    val walletsState by financeViewModel.walletsState.collectAsStateWithLifecycle()
    val transactionsState by financeViewModel.transactionsState.collectAsStateWithLifecycle()
    val filterState by financeViewModel.filterState.collectAsStateWithLifecycle()
    val filteredTransactions by financeViewModel.filteredTransactions.collectAsStateWithLifecycle()
    val financeSummary by financeViewModel.dashboardSummary.collectAsStateWithLifecycle()
    val monthlyReport by financeViewModel.monthlyReport.collectAsStateWithLifecycle()
    val selectedMonthKey by financeViewModel.selectedMonthKey.collectAsStateWithLifecycle()
    val financeSaving by financeViewModel.isSaving.collectAsStateWithLifecycle()

    val tasksState by agendaViewModel.tasksState.collectAsStateWithLifecycle()
    val dayAgendaView by agendaViewModel.dayAgendaView.collectAsStateWithLifecycle()
    val todayAgenda by agendaViewModel.todaySummary.collectAsStateWithLifecycle()
    val statusFilter by agendaViewModel.statusFilter.collectAsStateWithLifecycle()
    val priorityFilter by agendaViewModel.priorityFilter.collectAsStateWithLifecycle()
    val agendaSaving by agendaViewModel.isSaving.collectAsStateWithLifecycle()

    var pendingImportPayload by remember { mutableStateOf<BackupPayload?>(null) }

    // Live runtime permission state (refreshed on resume & permission callbacks)
    var hasCalendarRead by remember { mutableStateOf(CalendarIntegrationManager.hasReadCalendarPermission(context)) }
    var hasCalendarWrite by remember { mutableStateOf(CalendarIntegrationManager.hasWriteCalendarPermission(context)) }
    var hasNotifPerm by remember { mutableStateOf(AlarmIntegrationManager.hasNotificationPermission(context)) }
    var canExactAlarm by remember { mutableStateOf(AlarmIntegrationManager.canScheduleExactAlarms(context)) }

    fun refreshPermissionStates() {
        hasCalendarRead = CalendarIntegrationManager.hasReadCalendarPermission(context)
        hasCalendarWrite = CalendarIntegrationManager.hasWriteCalendarPermission(context)
        hasNotifPerm = AlarmIntegrationManager.hasNotificationPermission(context)
        canExactAlarm = AlarmIntegrationManager.canScheduleExactAlarms(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionStates()
                if (CalendarIntegrationManager.hasReadCalendarPermission(context)) {
                    agendaViewModel.refreshDeviceCalendar()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        refreshPermissionStates()
        val grantedRead = results[Manifest.permission.READ_CALENDAR] == true || hasCalendarRead
        val grantedWrite = results[Manifest.permission.WRITE_CALENDAR] == true || hasCalendarWrite
        if (grantedRead || grantedWrite) {
            agendaViewModel.refreshDeviceCalendar()
            agendaViewModel.emitMessage("Kalender perangkat berhasil terhubung")
        } else {
            agendaViewModel.emitMessage("Izin kalender ditolak. Anda tetap bisa pakai tombol Buka Kalender.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissionStates()
        if (granted) {
            agendaViewModel.emitMessage("Izin notifikasi alarm aktif")
        } else {
            agendaViewModel.emitMessage("Aktifkan izin notifikasi agar alarm pengingat muncul")
        }
    }

    // Storage Access Framework (SAF) launchers for Export & Import
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = DataBackupManager.buildBackupJson(localStore.currentSnapshot, prefsStore)
            DataBackupManager.writeTextToUri(context, uri, json)
                .onSuccess {
                    agendaViewModel.emitMessage("Backup berhasil diekspor ke file JSON")
                }
                .onFailure { err ->
                    agendaViewModel.emitMessage(err.localizedMessage ?: "Gagal mengekspor file backup.")
                }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val csv = DataBackupManager.buildTransactionsCsv(localStore.currentSnapshot.transactions)
            DataBackupManager.writeTextToUri(context, uri, csv)
                .onSuccess {
                    agendaViewModel.emitMessage("Riwayat transaksi diekspor ke file CSV")
                }
                .onFailure { err ->
                    agendaViewModel.emitMessage(err.localizedMessage ?: "Gagal mengekspor file CSV.")
                }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            DataBackupManager.readTextFromUri(context, uri)
                .onSuccess { content ->
                    DataBackupManager.parseBackupJson(content)
                        .onSuccess { payload ->
                            pendingImportPayload = payload
                        }
                        .onFailure { err ->
                            agendaViewModel.emitMessage(err.localizedMessage ?: "File backup tidak valid.")
                        }
                }
                .onFailure { err ->
                    agendaViewModel.emitMessage(err.localizedMessage ?: "Gagal membaca file backup.")
                }
        }
    }

    fun launchExportJson() {
        exportJsonLauncher.launch(DataBackupManager.suggestedBackupFileName())
    }

    fun launchExportCsv() {
        if (localStore.currentSnapshot.transactions.isEmpty()) {
            agendaViewModel.emitMessage("Belum ada transaksi untuk diekspor ke CSV.")
            return
        }
        exportCsvLauncher.launch(DataBackupManager.suggestedTransactionsCsvFileName())
    }

    fun launchImportJson() {
        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    fun requestCalendarPermissions() {
        calendarPermissionLauncher.launch(
            arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        )
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(financeViewModel) {
        financeViewModel.uiMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(agendaViewModel) {
        agendaViewModel.uiMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    var currentTab by remember { mutableStateOf(requestedTab ?: AppTab.HOME) }
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
            onRequestedTabConsumed()
        }
    }

    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    val walletsList = (walletsState as? UiState.Success)?.data.orEmpty()
    val pendingAgendaCount = (todayAgenda.totalCount - todayAgenda.completedCount).coerceAtLeast(0)
    val localDataSummaryText =
        "Tersimpan di perangkat: ${localSnapshot.wallets.size} dompet • ${localSnapshot.transactions.size} transaksi • ${localSnapshot.budgets.size} anggaran • ${localSnapshot.tasks.size} agenda."

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    if (tab == AppTab.AGENDA && pendingAgendaCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ) {
                                                    Text(if (pendingAgendaCount > 9) "9+" else pendingAgendaCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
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
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        activeSheet = when (currentTab) {
                            AppTab.HOME -> ActiveSheet.QuickAddChooser
                            AppTab.FINANCE -> ActiveSheet.TransactionEditor()
                            AppTab.AGENDA -> ActiveSheet.AgendaEditor()
                            AppTab.REPORTS -> ActiveSheet.BudgetEditor()
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("main_fab")
                ) {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "fab_morph"
                    ) { tab ->
                        val (fabIcon, fabLabel) = when (tab) {
                            AppTab.HOME -> Icons.Rounded.Add to "Catat"
                            AppTab.FINANCE -> Icons.Rounded.SwapVert to "Transaksi"
                            AppTab.AGENDA -> Icons.Rounded.CalendarMonth to "Agenda"
                            AppTab.REPORTS -> Icons.Rounded.Savings to "Anggaran"
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = fabIcon,
                                contentDescription = stringResource(R.string.cd_quick_add),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = fabLabel,
                                style = MaterialTheme.typography.labelLarge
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
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                val movingForward = targetState.ordinal >= initialState.ordinal
                                (slideInHorizontally(tween(260)) { if (movingForward) it / 8 else -it / 8 } +
                                    fadeIn(tween(240))) togetherWith
                                    (slideOutHorizontally(tween(220)) { if (movingForward) -it / 10 else it / 10 } +
                                        fadeOut(tween(180)))
                            },
                            label = "tab_content_transition"
                        ) { tab ->
                            when (tab) {
                                AppTab.HOME -> DashboardScreen(
                                    userName = profileName,
                                    appearance = appearance,
                                    hasCalendarPermission = hasCalendarRead,
                                    walletsState = walletsState,
                                    financeSummary = financeSummary,
                                    todayAgenda = todayAgenda,
                                    onOpenProfile = { showProfileDialog = true },
                                    onCycleThemeMode = {
                                        val next = prefsStore.cycleThemeMode()
                                        agendaViewModel.emitMessage("Tema: ${next.label}")
                                    },
                                    onToggleHideBalance = { prefsStore.toggleHideBalance() },
                                    onOpenIntegrationCenter = { activeSheet = ActiveSheet.IntegrationCenter },
                                    onAddTransaction = { type ->
                                        activeSheet = ActiveSheet.TransactionEditor(initialType = type)
                                    },
                                    onAddWallet = { activeSheet = ActiveSheet.WalletEditor() },
                                    onEditWallet = { wallet ->
                                        activeSheet = ActiveSheet.WalletEditor(existing = wallet)
                                    },
                                    onEditTransaction = { tx ->
                                        activeSheet = ActiveSheet.TransactionEditor(existing = tx)
                                    },
                                    onAddAgenda = { activeSheet = ActiveSheet.AgendaEditor() },
                                    onToggleAgenda = agendaViewModel::toggleCompleted,
                                    onEditAgenda = { item ->
                                        activeSheet = ActiveSheet.AgendaEditor(existing = item)
                                    },
                                    onNavigateToFinance = { currentTab = AppTab.FINANCE },
                                    onNavigateToAgenda = { currentTab = AppTab.AGENDA },
                                    onNavigateToReports = { currentTab = AppTab.REPORTS }
                                )

                                AppTab.FINANCE -> FinanceScreen(
                                    walletsState = walletsState,
                                    transactionsState = transactionsState,
                                    filteredTransactions = filteredTransactions,
                                    filterState = filterState,
                                    onSearchQueryChange = financeViewModel::updateSearchQuery,
                                    onTypeFilterChange = financeViewModel::updateTypeFilter,
                                    onWalletFilterToggle = financeViewModel::updateWalletFilter,
                                    onCategoryFilterChange = financeViewModel::updateCategoryFilter,
                                    onPeriodFilterChange = financeViewModel::updatePeriodFilter,
                                    onResetFilters = financeViewModel::resetFilters,
                                    onAddWallet = { activeSheet = ActiveSheet.WalletEditor() },
                                    onEditWallet = { wallet ->
                                        activeSheet = ActiveSheet.WalletEditor(existing = wallet)
                                    },
                                    onAddTransaction = { type ->
                                        activeSheet = ActiveSheet.TransactionEditor(initialType = type)
                                    },
                                    onEditTransaction = { tx ->
                                        activeSheet = ActiveSheet.TransactionEditor(existing = tx)
                                    }
                                )

                                AppTab.AGENDA -> AgendaScreen(
                                    tasksState = tasksState,
                                    dayView = dayAgendaView,
                                    statusFilter = statusFilter,
                                    priorityFilter = priorityFilter,
                                    hasCalendarPermission = hasCalendarRead,
                                    showDeviceCalendarEvents = integrationSettings.showDeviceCalendarEvents,
                                    isCalendarLoading = isCalendarLoading,
                                    onSelectDate = agendaViewModel::selectDate,
                                    onShiftCalendarMonth = agendaViewModel::shiftCalendarMonth,
                                    onJumpToday = agendaViewModel::jumpToToday,
                                    onStatusFilterChange = agendaViewModel::updateStatusFilter,
                                    onPriorityFilterToggle = agendaViewModel::updatePriorityFilter,
                                    onAddAgenda = { activeSheet = ActiveSheet.AgendaEditor() },
                                    onToggleCompleted = agendaViewModel::toggleCompleted,
                                    onEditAgenda = { item ->
                                        activeSheet = ActiveSheet.AgendaEditor(existing = item)
                                    },
                                    onQuickToggleAlarm = { item ->
                                        if (!hasNotifPerm) {
                                            requestNotificationPermission()
                                        }
                                        agendaViewModel.quickToggleTaskAlarm(item)
                                    },
                                    onOpenSystemClockForItem = { item, meta ->
                                        val (h, m) = AlarmIntegrationManager.extractAlarmHourMinute(
                                            startTime = item.startTime,
                                            customAlarmTime = meta?.customAlarmTime,
                                            offsetMinutes = meta?.alarmOffsetMinutes ?: 0
                                        )
                                        if (!AlarmIntegrationManager.openSystemClockAlarm(context, h, m, item.title)) {
                                            agendaViewModel.emitMessage("Aplikasi Jam Alarm perangkat tidak ditemukan.")
                                        }
                                    },
                                    onOpenCalendarApp = { dateKey ->
                                        if (!CalendarIntegrationManager.openCalendarAtDate(context, dateKey)) {
                                            agendaViewModel.emitMessage("Aplikasi Kalender perangkat tidak ditemukan.")
                                        }
                                    },
                                    onRequestCalendarPermission = { requestCalendarPermissions() },
                                    onImportDeviceEvent = agendaViewModel::importDeviceCalendarEvent,
                                    onOpenIntegrationCenter = { activeSheet = ActiveSheet.IntegrationCenter }
                                )

                                AppTab.REPORTS -> ReportsScreen(
                                    report = monthlyReport,
                                    onPreviousMonth = { financeViewModel.shiftSelectedMonth(-1) },
                                    onNextMonth = { financeViewModel.shiftSelectedMonth(1) },
                                    onAddBudget = { activeSheet = ActiveSheet.BudgetEditor() },
                                    onEditBudget = { budget ->
                                        activeSheet = ActiveSheet.BudgetEditor(existing = budget)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Bottom Sheets
    when (val sheet = activeSheet) {
        ActiveSheet.QuickAddChooser -> {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = null },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Tambah Baru", style = MaterialTheme.typography.headlineSmall)
                    QuickAddOptionCard(
                        icon = Icons.Rounded.SwapVert,
                        title = "Catat Transaksi Keuangan",
                        subtitle = "Pemasukan atau pengeluaran harian ke dompet",
                        onClick = { activeSheet = ActiveSheet.TransactionEditor() },
                        testTag = "quick_chooser_transaction"
                    )
                    QuickAddOptionCard(
                        icon = Icons.AutoMirrored.Rounded.EventNote,
                        title = "Tambah Tugas atau Jadwal",
                        subtitle = "Atur prioritas, alarm pengingat & sinkron kalender",
                        onClick = { activeSheet = ActiveSheet.AgendaEditor() },
                        testTag = "quick_chooser_agenda"
                    )
                    QuickAddOptionCard(
                        icon = Icons.Rounded.FolderZip,
                        title = "Impor & Ekspor Backup File",
                        subtitle = "Cadangkan JSON, pulihkan data, atau ekspor CSV",
                        onClick = {
                            activeSheet = null
                            showProfileDialog = true
                        },
                        testTag = "quick_chooser_backup"
                    )
                    QuickAddOptionCard(
                        icon = Icons.Rounded.AlarmAdd,
                        title = "Kalender, Alarm & Tema",
                        subtitle = "Hubungkan Kalender HP, alarm harian & warna dinamis",
                        onClick = { activeSheet = ActiveSheet.IntegrationCenter },
                        testTag = "quick_chooser_integrations"
                    )
                }
            }
        }

        ActiveSheet.IntegrationCenter -> {
            IntegrationCenterSheet(
                appearance = appearance,
                integrationSettings = integrationSettings,
                hasCalendarPermission = hasCalendarRead && hasCalendarWrite,
                hasNotificationPermission = hasNotifPerm,
                canScheduleExactAlarm = canExactAlarm,
                deviceCalendarEventCount = deviceCalendarEvents.size,
                upcomingAlarms = upcomingAlarms,
                localDataSummaryText = localDataSummaryText,
                onDismiss = { activeSheet = null },
                onSelectThemeMode = { prefsStore.setThemeMode(it) },
                onToggleDynamicColor = { prefsStore.setUseDynamicColor(it) },
                onToggleHideBalance = { prefsStore.setHideBalance(it) },
                onRequestCalendarPermission = { requestCalendarPermissions() },
                onRequestNotificationPermission = { requestNotificationPermission() },
                onOpenExactAlarmSettings = {
                    if (!AlarmIntegrationManager.openExactAlarmSettings(context)) {
                        agendaViewModel.emitMessage("Pengaturan alarm tepat waktu tidak tersedia di perangkat ini.")
                    }
                },
                onToggleShowDeviceCalendar = agendaViewModel::setShowDeviceCalendarEvents,
                onToggleDefaultSyncCalendar = agendaViewModel::setDefaultSyncToCalendar,
                onOpenCalendarApp = {
                    if (!CalendarIntegrationManager.openCalendarAtDate(context, dayAgendaView.selectedDateKey)) {
                        agendaViewModel.emitMessage("Aplikasi Kalender perangkat tidak ditemukan.")
                    }
                },
                onUpdateDailyFinanceAlarm = { enabled, hour, minute ->
                    if (enabled && !hasNotifPerm) {
                        requestNotificationPermission()
                    }
                    agendaViewModel.updateDailyFinanceAlarm(enabled, hour, minute)
                },
                onOpenSystemClockForDailyFinance = {
                    val ok = AlarmIntegrationManager.openSystemClockAlarm(
                        context = context,
                        hour = integrationSettings.dailyFinanceAlarmHour,
                        minute = integrationSettings.dailyFinanceAlarmMinute,
                        message = "Catat Keuangan Harian SakuHari"
                    )
                    if (!ok) {
                        agendaViewModel.emitMessage("Aplikasi Jam Alarm perangkat tidak ditemukan.")
                    }
                },
                onCancelTaskAlarm = agendaViewModel::cancelAlarmForTask,
                onSendTaskToSystemClock = { alarm ->
                    val parts = alarm.timeLabel.split(":")
                    val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
                    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    if (!AlarmIntegrationManager.openSystemClockAlarm(context, h, m, alarm.title)) {
                        agendaViewModel.emitMessage("Aplikasi Jam Alarm perangkat tidak ditemukan.")
                    }
                },
                onTestAlarmNotification = {
                    if (!hasNotifPerm) {
                        requestNotificationPermission()
                    } else {
                        val sent = AlarmIntegrationManager.triggerTestAlarmNotification(context, loudAlarm = true)
                        agendaViewModel.emitMessage(
                            if (sent) "Notifikasi uji alarm dikirim!" else "Gagal mengirim notifikasi; cek izin."
                        )
                    }
                },
                onExportBackupJson = { launchExportJson() },
                onImportBackupJson = { launchImportJson() },
                onExportTransactionsCsv = { launchExportCsv() }
            )
        }

        is ActiveSheet.TransactionEditor -> {
            TransactionEditorSheet(
                existingTx = sheet.existing,
                initialType = sheet.initialType,
                wallets = walletsList,
                isSaving = financeSaving,
                onDismiss = { activeSheet = null },
                onSave = { type, amount, category, wallet, note, dateKey, timeLabel ->
                    financeViewModel.saveTransaction(
                        existingTx = sheet.existing,
                        type = type,
                        amount = amount,
                        category = category,
                        wallet = wallet,
                        note = note,
                        dateKey = dateKey,
                        timeLabel = timeLabel,
                        onComplete = { activeSheet = null }
                    )
                },
                onDelete = sheet.existing?.let { tx ->
                    {
                        financeViewModel.deleteTransaction(tx) { activeSheet = null }
                    }
                }
            )
        }

        is ActiveSheet.WalletEditor -> {
            WalletEditorSheet(
                existingWallet = sheet.existing,
                canDelete = walletsList.size > 1,
                isSaving = financeSaving,
                onDismiss = { activeSheet = null },
                onSave = { name, type, balance, colorHex ->
                    financeViewModel.saveWallet(
                        existingId = sheet.existing?.id,
                        name = name,
                        type = type,
                        balance = balance,
                        colorHex = colorHex,
                        onComplete = { activeSheet = null }
                    )
                },
                onDelete = sheet.existing?.let { wallet ->
                    {
                        financeViewModel.deleteWallet(wallet.id) { activeSheet = null }
                    }
                }
            )
        }

        is ActiveSheet.BudgetEditor -> {
            BudgetEditorSheet(
                monthKey = selectedMonthKey,
                existingBudget = sheet.existing,
                isSaving = financeSaving,
                onDismiss = { activeSheet = null },
                onSave = { category, limitAmount ->
                    financeViewModel.saveBudget(
                        monthKey = selectedMonthKey,
                        category = category,
                        limitAmount = limitAmount,
                        onComplete = { activeSheet = null }
                    )
                },
                onDelete = sheet.existing?.let { budget ->
                    {
                        financeViewModel.deleteBudget(budget.id) { activeSheet = null }
                    }
                }
            )
        }

        is ActiveSheet.AgendaEditor -> {
            val existingMeta = sheet.existing?.id?.let { dayAgendaView.metaMap[it] }
            AgendaEditorSheet(
                existingItem = sheet.existing,
                existingMeta = existingMeta,
                defaultDateKey = dayAgendaView.selectedDateKey,
                defaultSyncToCalendar = integrationSettings.defaultSyncToCalendar,
                hasCalendarWritePermission = hasCalendarWrite,
                isSaving = agendaSaving,
                onDismiss = { activeSheet = null },
                onRequestCalendarPermission = { requestCalendarPermissions() },
                onRequestNotificationPermission = { requestNotificationPermission() },
                onFeedbackMessage = agendaViewModel::emitMessage,
                onSave = { title, notes, dateKey, startTime, endTime, priority, category,
                           alarmEnabled, alarmOffsetMinutes, customAlarmTime, loudAlarm, syncToCalendar ->
                    agendaViewModel.saveAgendaItem(
                        existingItem = sheet.existing,
                        title = title,
                        notes = notes,
                        dateKey = dateKey,
                        startTime = startTime,
                        endTime = endTime,
                        priority = priority,
                        category = category,
                        alarmEnabled = alarmEnabled,
                        alarmOffsetMinutes = alarmOffsetMinutes,
                        customAlarmTime = customAlarmTime,
                        loudAlarm = loudAlarm,
                        syncToCalendar = syncToCalendar,
                        onComplete = { activeSheet = null }
                    )
                },
                onDelete = sheet.existing?.let { item ->
                    {
                        agendaViewModel.deleteAgendaItem(item.id) { activeSheet = null }
                    }
                }
            )
        }

        null -> Unit
    }

    // Local Profile & File Backup Dialog (replaces Firebase Auth sign-out dialog)
    if (showProfileDialog) {
        var nameInput by remember(showProfileDialog, profileName) { mutableStateOf(profileName) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Profil & Backup Data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(40) },
                        label = { Text("Nama Panggilan") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Smartphone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Mode Offline • $localDataSummaryText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                showProfileDialog = false
                                launchExportJson()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_export_json_button")
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ekspor", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                showProfileDialog = false
                                launchImportJson()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_import_json_button")
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Impor", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showProfileDialog = false
                            launchExportCsv()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_export_csv_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ekspor Transaksi (CSV)")
                    }

                    OutlinedButton(
                        onClick = {
                            showProfileDialog = false
                            activeSheet = ActiveSheet.IntegrationCenter
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kalender, Alarm & Tampilan")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        prefsStore.setProfileName(nameInput)
                        showProfileDialog = false
                        agendaViewModel.emitMessage("Profil disimpan")
                    },
                    modifier = Modifier.testTag("save_profile_name_button")
                ) {
                    Text("Simpan Nama")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    // Import Confirmation & Mode Chooser Dialog
    val payloadToImport = pendingImportPayload
    if (payloadToImport != null) {
        AlertDialog(
            onDismissRequest = { pendingImportPayload = null },
            title = { Text("Konfirmasi Impor File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "File backup SakuHari valid dan siap diimpor:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "• ${payloadToImport.snapshot.wallets.size} Dompet",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "• ${payloadToImport.snapshot.transactions.size} Transaksi",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "• ${payloadToImport.snapshot.budgets.size} Anggaran Bulanan",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "• ${payloadToImport.snapshot.tasks.size} Tugas & Jadwal",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Text(
                        text = "Pilih cara impor: \"Gabungkan\" menambahkan data tanpa menghapus data sekarang, sedangkan \"Timpa Semua\" mengganti seluruh data dengan isi file backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val target = payloadToImport
                                pendingImportPayload = null
                                scope.launch {
                                    val summary = DataBackupManager.applyBackup(
                                        context = context,
                                        payload = target,
                                        mode = BackupImportMode.MERGE,
                                        localStore = localStore,
                                        prefsStore = prefsStore
                                    )
                                    agendaViewModel.emitMessage(
                                        "Data digabungkan (${summary.transactionsCount} transaksi, ${summary.tasksCount} agenda)"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_mode_merge_button")
                        ) {
                            Text("Gabungkan", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                val target = payloadToImport
                                pendingImportPayload = null
                                scope.launch {
                                    val summary = DataBackupManager.applyBackup(
                                        context = context,
                                        payload = target,
                                        mode = BackupImportMode.REPLACE,
                                        localStore = localStore,
                                        prefsStore = prefsStore
                                    )
                                    agendaViewModel.emitMessage(
                                        "Backup dipulihkan (${summary.walletsCount} dompet, ${summary.transactionsCount} transaksi, ${summary.tasksCount} agenda)"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_mode_replace_button")
                        ) {
                            Text("Timpa Semua")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingImportPayload = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun QuickAddOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
