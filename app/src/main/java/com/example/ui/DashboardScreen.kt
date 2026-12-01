package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AgendaItem
import com.example.data.AppCategories
import com.example.data.FinanceTransaction
import com.example.data.Formatters
import com.example.data.TaskPriority
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.Wallet
import com.example.integration.AlarmIntegrationManager
import com.example.integration.AppAppearanceSettings
import com.example.integration.AppThemeMode
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoHeroAmountStyle
import com.example.ui.theme.MonoTimeStyle
import com.example.ui.theme.TerracottaExpense
import com.example.viewmodel.BudgetHealth
import com.example.viewmodel.BudgetProgressItem
import com.example.viewmodel.FinanceDashboardSummary
import com.example.viewmodel.TodayAgendaSummary
import java.util.Calendar

@Composable
fun DashboardScreen(
    userName: String?,
    userPhotoUrl: String?,
    appearance: AppAppearanceSettings,
    hasCalendarPermission: Boolean,
    walletsState: UiState<List<Wallet>>,
    financeSummary: FinanceDashboardSummary,
    todayAgenda: TodayAgendaSummary,
    onOpenProfile: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onToggleHideBalance: () -> Unit,
    onOpenIntegrationCenter: () -> Unit,
    onAddTransaction: (TransactionType) -> Unit,
    onAddWallet: () -> Unit,
    onEditWallet: (Wallet) -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onAddAgenda: () -> Unit,
    onToggleAgenda: (AgendaItem) -> Unit,
    onEditAgenda: (AgendaItem) -> Unit,
    onNavigateToFinance: () -> Unit,
    onNavigateToAgenda: () -> Unit,
    onNavigateToReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstName = userName?.trim()?.substringBefore(" ").takeIf { !it.isNullOrBlank() } ?: "Sahabat"
    val liveCal = rememberLiveClockCalendar()
    val currentHour = liveCal.get(Calendar.HOUR_OF_DAY)
    val liveClockText = Formatters.formatClockFromCalendar(liveCal)
    val ambiance = remember(currentHour) { timeAmbianceForHour(currentHour) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Dynamic Greeting Header + Live Clock + Theme Switcher + Profile Avatar
        item(key = "dashboard_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = ambiance.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${Formatters.formatReadableDate(Formatters.todayDateKey())} • $liveClockText",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${ambiance.greeting}, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick Theme Mode Toggle
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onCycleThemeMode)
                            .testTag("dashboard_theme_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (appearance.themeMode) {
                                    AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                },
                                contentDescription = stringResource(R.string.cd_toggle_theme),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Profile Avatar
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("profile_avatar_button")
                    ) {
                        if (!userPhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = userPhotoUrl,
                                contentDescription = stringResource(R.string.cd_profile),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = firstName.first().uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Time-of-Day Aurora Hero Balance Card
        item(key = "hero_balance") {
            HeroBalanceCard(
                summary = financeSummary,
                ambiance = ambiance,
                hideBalance = appearance.hideBalance,
                onToggleHideBalance = onToggleHideBalance,
                onQuickIncome = { onAddTransaction(TransactionType.INCOME) },
                onQuickExpense = { onAddTransaction(TransactionType.EXPENSE) }
            )
        }

        // Live Calendar & Alarm Connection Status Strip + Next Upcoming Countdown
        item(key = "integration_live_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiveStatusPillCard(
                        icon = Icons.Rounded.CalendarMonth,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Kalender",
                        subtitle = if (hasCalendarPermission) {
                            if (todayAgenda.todayDeviceEventCount > 0) "${todayAgenda.todayDeviceEventCount} acara hari ini"
                            else "Tersambung"
                        } else {
                            "Ketuk hubungkan"
                        },
                        connected = hasCalendarPermission,
                        onClick = if (hasCalendarPermission) onNavigateToAgenda else onOpenIntegrationCenter,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_calendar_status_card")
                    )
                    LiveStatusPillCard(
                        icon = if (todayAgenda.activeAlarmCount > 0) Icons.Rounded.AlarmOn else Icons.Rounded.Alarm,
                        iconTint = AmberTertiary,
                        title = "Alarm",
                        subtitle = if (todayAgenda.activeAlarmCount > 0) {
                            "${todayAgenda.activeAlarmCount} alarm aktif"
                        } else {
                            "Atur pengingat"
                        },
                        connected = todayAgenda.activeAlarmCount > 0,
                        onClick = onOpenIntegrationCenter,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_alarm_status_card")
                    )
                }

                AnimatedVisibility(visible = todayAgenda.nextUpcoming != null) {
                    val upcoming = todayAgenda.nextUpcoming
                    if (upcoming != null) {
                        val countdown = AlarmIntegrationManager.formatCountdown(
                            triggerMillis = upcoming.triggerMillis,
                            nowMillis = liveCal.timeInMillis
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onNavigateToAgenda)
                                .testTag("dashboard_next_upcoming_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (upcoming.isAlarmEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Agenda Berikutnya • ${upcoming.timeLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = upcoming.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = countdown,
                                        style = MonoTimeStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Horizontal Wallets Strip
        item(key = "wallets_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Dompet Saya",
                    actionLabel = "Kelola",
                    onAction = onNavigateToFinance
                )
                when (walletsState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        }
                    }
                    is UiState.Error -> {
                        ErrorBanner(message = walletsState.message)
                    }
                    is UiState.Success -> {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(walletsState.data, key = { it.id }) { wallet ->
                                CompactWalletCard(
                                    wallet = wallet,
                                    hideBalance = appearance.hideBalance,
                                    onClick = { onEditWallet(wallet) }
                                )
                            }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable(onClick = onAddWallet)
                                        .testTag("dashboard_add_wallet_button")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = stringResource(R.string.action_add_wallet),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Dompet",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unified Today's Agenda & Tasks Card
        item(key = "today_agenda_card") {
            TodayAgendaDashboardCard(
                summary = todayAgenda,
                onAddAgenda = onAddAgenda,
                onToggleItem = onToggleAgenda,
                onEditItem = onEditAgenda,
                onSeeAll = onNavigateToAgenda
            )
        }

        // Budget Peek (if user set monthly budgets)
        if (financeSummary.topBudgetProgress.isNotEmpty()) {
            item(key = "budget_peek") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Pantauan Anggaran Bulan Ini",
                        actionLabel = "Laporan",
                        onAction = onNavigateToReports
                    )
                    financeSummary.topBudgetProgress.forEach { progress ->
                        BudgetProgressCompactRow(
                            item = progress,
                            onClick = onNavigateToReports
                        )
                    }
                }
            }
        }

        // Recent Transactions Section
        item(key = "recent_tx_header") {
            SectionHeader(
                title = "Transaksi Terbaru",
                actionLabel = "Lihat Semua",
                onAction = onNavigateToFinance
            )
        }

        if (financeSummary.recentTransactions.isEmpty()) {
            item(key = "empty_tx_card") {
                EmptyStateCard(
                    icon = Icons.Rounded.Wallet,
                    title = "Belum ada transaksi",
                    subtitle = "Mulai catat pemasukan atau pengeluaran harian Anda untuk memantau arus kas.",
                    actionLabel = "Catat Transaksi Pertama",
                    onAction = { onAddTransaction(TransactionType.EXPENSE) },
                    testTag = "empty_transactions_cta"
                )
            }
        } else {
            items(financeSummary.recentTransactions, key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    onClick = { onEditTransaction(tx) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun LiveStatusPillCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    connected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (connected) iconTint.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .pressBounce(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (connected) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HeroBalanceCard(
    summary: FinanceDashboardSummary,
    ambiance: TimeAmbiance,
    hideBalance: Boolean,
    onToggleHideBalance: () -> Unit,
    onQuickIncome: () -> Unit,
    onQuickExpense: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "hero_aurora")
    val orbShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_shift"
    )
    val expenseInteraction = remember { MutableInteractionSource() }
    val incomeInteraction = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = ambiance.heroStart,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_balance_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(ambiance.heroStart, ambiance.heroMid, ambiance.heroEnd)
                    )
                )
                .drawBehind {
                    val topOrbCenter = Offset(
                        x = size.width * (0.82f + 0.12f * orbShift),
                        y = size.height * (0.14f + 0.08f * orbShift)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            center = topOrbCenter,
                            radius = size.width * 0.56f
                        ),
                        radius = size.width * 0.56f,
                        center = topOrbCenter
                    )
                    val bottomOrbCenter = Offset(
                        x = size.width * (0.18f - 0.08f * orbShift),
                        y = size.height * (0.90f - 0.10f * orbShift)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ambiance.glowAccent.copy(alpha = 0.18f), Color.Transparent),
                            center = bottomOrbCenter,
                            radius = size.width * 0.48f
                        ),
                        radius = size.width * 0.48f,
                        center = bottomOrbCenter
                    )
                }
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Total Saldo Gabungan",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = ambiance.periodLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleHideBalance,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("toggle_balance_visibility")
                        ) {
                            Icon(
                                imageVector = if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(R.string.cd_toggle_balance),
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    AnimatedRupiahText(
                        amount = summary.totalBalance,
                        style = MonoHeroAmountStyle,
                        color = Color.White,
                        hidden = hideBalance
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val todayNet = summary.todayIncome - summary.todayExpense
                    Text(
                        text = if (hideBalance) {
                            "Mode privasi aktif • Ketuk ikon mata untuk menampilkan"
                        } else {
                            "Hari ini: Masuk ${Formatters.formatCompactRupiah(summary.todayIncome)} • Keluar ${Formatters.formatCompactRupiah(summary.todayExpense)}" +
                                if (todayNet != 0L) " (${if (todayNet > 0) "+" else ""}${Formatters.formatCompactRupiah(todayNet)})" else ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                // Month Income / Expense pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroMetricPill(
                        label = "Pemasukan Bln Ini",
                        amount = summary.monthIncome,
                        hidden = hideBalance,
                        icon = Icons.Rounded.ArrowDownward,
                        iconBg = Color(0xFF34C49B).copy(alpha = 0.28f),
                        iconTint = Color(0xFFA6F4DC),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = "Pengeluaran Bln Ini",
                        amount = summary.monthExpense,
                        hidden = hideBalance,
                        icon = Icons.Rounded.ArrowUpward,
                        iconBg = Color(0xFFF08D73).copy(alpha = 0.28f),
                        iconTint = Color(0xFFFFD3C6),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Quick actions row with tactile press bounce
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pressBounce(expenseInteraction)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = expenseInteraction,
                                indication = null,
                                onClick = onQuickExpense
                            )
                            .testTag("quick_add_expense_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = TerracottaExpense,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pengeluaran",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldDeep
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pressBounce(incomeInteraction)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = incomeInteraction,
                                indication = null,
                                onClick = onQuickIncome
                            )
                            .testTag("quick_add_income_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = Color(0xFFA6F4DC),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pemasukan",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    amount: Long,
    hidden: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.11f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedRupiahText(
                    amount = amount,
                    style = MonoAmountStyle.copy(fontSize = 14.sp),
                    color = Color.White,
                    compact = true,
                    hidden = hidden
                )
            }
        }
    }
}

@Composable
private fun CompactWalletCard(
    wallet: Wallet,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val accent = Formatters.parseHexColor(wallet.colorHex)
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(158.dp)
            .height(92.dp)
            .pressBounce(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("wallet_card_${wallet.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppCategories.walletIcon(wallet.walletType),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = wallet.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = wallet.walletType.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedRupiahText(
                amount = wallet.balance,
                style = MonoAmountStyle.copy(fontSize = 14.sp),
                color = if (wallet.balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                hidden = hideBalance
            )
        }
    }
}

@Composable
private fun TodayAgendaDashboardCard(
    summary: TodayAgendaSummary,
    onAddAgenda: () -> Unit,
    onToggleItem: (AgendaItem) -> Unit,
    onEditItem: (AgendaItem) -> Unit,
    onSeeAll: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_today_agenda_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Agenda & Tugas Hari Ini",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (summary.totalCount == 0) "Belum ada agenda hari ini"
                            else "${summary.completedCount} dari ${summary.totalCount} selesai",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onSeeAll,
                    modifier = Modifier.testTag("dashboard_see_all_agenda")
                ) {
                    Text("Semua")
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (summary.totalCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                val progress = summary.completedCount.toFloat() / summary.totalCount.toFloat()
                AnimatedLinearProgressBar(
                    progress = progress,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    height = 6.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (summary.previewItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onAddAgenda)
                        .testTag("dashboard_add_first_agenda")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tambahkan jadwal atau tugas hari ini",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                summary.previewItems.forEachIndexed { index, item ->
                    val meta = summary.metaMap[item.id]
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onEditItem(item) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onToggleItem(item) }
                                .testTag("dashboard_toggle_agenda_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (item.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = stringResource(R.string.cd_toggle_task),
                                tint = if (item.completed) MaterialTheme.colorScheme.primary else priorityTint(item.taskPriority),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!item.startTime.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = if (!item.endTime.isNullOrBlank()) "${item.startTime}–${item.endTime}" else item.startTime,
                                            style = MonoTimeStyle,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                PriorityMiniBadge(priority = item.taskPriority)
                                if (meta?.alarmEnabled == true && !item.completed) {
                                    Icon(
                                        imageVector = Icons.Rounded.AlarmOn,
                                        contentDescription = "Alarm aktif",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (meta?.calendarSyncEnabled == true) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Tersinkron Kalender",
                                        tint = AmberTertiary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetProgressCompactRow(
    item: BudgetProgressItem,
    onClick: () -> Unit
) {
    val barColor = when (item.health) {
        BudgetHealth.SAFE -> MaterialTheme.colorScheme.primary
        BudgetHealth.WARNING -> AmberTertiary
        BudgetHealth.OVER -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.budget.category,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${Formatters.formatCompactRupiah(item.spentAmount)} / ${Formatters.formatCompactRupiah(item.budget.limitAmount)}",
                    style = MonoTimeStyle,
                    color = barColor
                )
            }
            AnimatedLinearProgressBar(
                progress = item.progressFraction,
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                height = 6.dp,
                pulseWhenOver = true
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    transaction: FinanceTransaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meta = AppCategories.metaFor(transaction.category, transaction.transactionType)
    val isIncome = transaction.transactionType == TransactionType.INCOME
    val amountColor = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("transaction_item_${transaction.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(meta.color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = meta.icon,
                    contentDescription = null,
                    tint = meta.color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.category,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    if (transaction.note.isNotBlank()) {
                        append(transaction.note)
                        append(" • ")
                    }
                    append(transaction.walletName.ifBlank { "Dompet" })
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (isIncome) "+" else "-") + Formatters.formatRupiah(transaction.amount),
                    style = MonoAmountStyle,
                    color = amountColor,
                    maxLines = 1
                )
                Text(
                    text = transaction.timeLabel,
                    style = MonoTimeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PriorityMiniBadge(priority: TaskPriority) {
    val bg = when (priority) {
        TaskPriority.HIGH -> MaterialTheme.colorScheme.errorContainer
        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer
        TaskPriority.LOW -> MaterialTheme.colorScheme.primaryContainer
    }
    val fg = when (priority) {
        TaskPriority.HIGH -> MaterialTheme.colorScheme.onErrorContainer
        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.onTertiaryContainer
        TaskPriority.LOW -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = priority.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun priorityTint(priority: TaskPriority): Color = when (priority) {
    TaskPriority.HIGH -> MaterialTheme.colorScheme.error
    TaskPriority.MEDIUM -> AmberTertiary
    TaskPriority.LOW -> MaterialTheme.colorScheme.primary
}

@Composable
fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "empty_state_card"
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onAction)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(14.dp)
        )
    }
}
