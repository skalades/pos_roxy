package id.biz.skalades.roxy.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.data.model.NavItemDto
import id.biz.skalades.roxy.data.model.UserDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import id.biz.skalades.roxy.feature.attendance.AttendanceScreen
import id.biz.skalades.roxy.feature.auth.LoginScreen
import id.biz.skalades.roxy.feature.catalog.CategoriesScreen
import id.biz.skalades.roxy.feature.catalog.ProductsScreen
import id.biz.skalades.roxy.feature.catalog.ServicesScreen
import id.biz.skalades.roxy.feature.commissions.CommissionsScreen
import id.biz.skalades.roxy.feature.dashboard.DashboardScreen
import id.biz.skalades.roxy.feature.expenses.ExpensesScreen
import id.biz.skalades.roxy.feature.management.BranchesScreen
import id.biz.skalades.roxy.feature.management.UsersScreen
import id.biz.skalades.roxy.feature.payroll.PayrollScreen
import id.biz.skalades.roxy.feature.pos.PosScreen
import id.biz.skalades.roxy.feature.profile.ProfileScreen
import id.biz.skalades.roxy.feature.ranking.RankingScreen
import id.biz.skalades.roxy.feature.reports.FinanceReportScreen
import id.biz.skalades.roxy.feature.reports.ShiftReportsScreen
import id.biz.skalades.roxy.feature.settings.SettingsScreen
import id.biz.skalades.roxy.feature.shifts.ShiftsScreen
import id.biz.skalades.roxy.feature.system.BackupScreen
import id.biz.skalades.roxy.feature.system.DataCleanupScreen
import id.biz.skalades.roxy.feature.system.FeatureAccessScreen
import id.biz.skalades.roxy.feature.transactions.TransactionsScreen
import kotlinx.coroutines.launch

@Composable
fun RoxyAppRoot(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(repo.sessionStore.getUser()) }
    var navigation by remember { mutableStateOf(repo.sessionStore.getNavigation()) }
    var activeRoute by remember { mutableStateOf("dashboard") }
    var showMenuDialog by remember { mutableStateOf(false) }

    // Global 401 session expiry listener
    LaunchedEffect(Unit) {
        repo.sessionExpired.collect {
            repo.sessionStore.clearSession()
            currentUser = null
            navigation = emptyList()
            activeRoute = "dashboard"
            showMenuDialog = false
        }
    }

    // Handle Android system Back button gracefully
    BackHandler(enabled = !showSplash && currentUser != null && (showMenuDialog || activeRoute != "dashboard")) {
        if (showMenuDialog) {
            showMenuDialog = false
        } else {
            activeRoute = "dashboard"
        }
    }

    // Validate stored session in parallel with splash animation
    LaunchedEffect(Unit) {
        if (!repo.sessionStore.token.isNullOrBlank()) {
            when (val res = repo.me()) {
                is ApiResult.Success -> {
                    currentUser = res.data.user
                    navigation = res.data.navigation
                    repo.sessionStore.saveUser(res.data.user)
                    repo.sessionStore.saveNavigation(res.data.navigation)
                    repo.sessionStore.saveAppSettings(res.data.appSettings)
                }
                is ApiResult.Error -> {
                    if (res.code == 401) {
                        repo.sessionStore.clearSession()
                        currentUser = null
                    }
                }
            }
        } else {
            currentUser = null
        }
    }

    val appStage = when {
        showSplash -> "splash"
        currentUser == null -> "login"
        else -> "app"
    }

    AnimatedContent(
        targetState = appStage,
        transitionSpec = {
            (fadeIn(tween(340)) + slideInVertically(tween(340)) { it / 24 }) togetherWith
                (fadeOut(tween(240)))
        },
        label = "appStage"
    ) { stage ->
        when (stage) {
            "splash" -> SplashScreen(
                appName = repo.sessionStore.getAppSettings()?.appName ?: "Roxy POS",
                onFinished = { showSplash = false }
            )

            "login" -> LoginScreen(
                repo = repo,
                onLoginSuccess = { login ->
                    currentUser = login.user
                    navigation = login.navigation
                    activeRoute = "dashboard"
                }
            )

            else -> {
                val user = currentUser ?: return@AnimatedContent

                // Role-based primary bottom nav items (up to 3 + Home + Menu = 5 tabs)
                val preferredOrder = when (user.role) {
                    "cashier" -> listOf("pos", "shifts", "transactions")
                    "barber", "nail_technician" -> listOf("commissions", "attendance", "profile")
                    else -> listOf("finance_reports", "transactions", "products")
                }
                val primaryTabs = buildList {
                    add(NavItemDto(key = "dashboard", shortTitle = "Home", title = "Dashboard", icon = "Home", color = "teal"))
                    preferredOrder.forEach { key ->
                        navigation.firstOrNull { it.key == key }?.let { if (size < 4) add(it) }
                    }
                    if (size < 4) {
                        navigation.forEach { item ->
                            if (size < 4 && none { it.key == item.key }) add(item)
                        }
                    }
                }

                Scaffold(
                    containerColor = RoxyColors.Canvas,
                    bottomBar = {
                        NavigationBar(
                            containerColor = RoxyColors.Surface,
                            tonalElevation = 0.dp
                        ) {
                            primaryTabs.forEach { item ->
                                val selected = activeRoute == item.key
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.12f else 1f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                    label = "navIcon_${item.key}"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (activeRoute != item.key) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            activeRoute = item.key
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            RoxyIcons.fromName(item.icon),
                                            contentDescription = item.title,
                                            modifier = Modifier.scale(iconScale)
                                        )
                                    },
                                    label = { Text(item.shortTitle.ifBlank { item.title }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = RoxyColors.Primary,
                                        selectedTextColor = RoxyColors.Primary,
                                        indicatorColor = RoxyColors.PrimarySoft,
                                        unselectedIconColor = RoxyColors.TextMuted,
                                        unselectedTextColor = RoxyColors.TextMuted
                                    )
                                )
                            }
                            NavigationBarItem(
                                selected = showMenuDialog,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showMenuDialog = true
                                },
                                icon = { Icon(Icons.Rounded.Apps, contentDescription = "Menu") },
                                label = { Text("Menu") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RoxyColors.Primary,
                                    selectedTextColor = RoxyColors.Primary,
                                    indicatorColor = RoxyColors.PrimarySoft,
                                    unselectedIconColor = RoxyColors.TextMuted,
                                    unselectedTextColor = RoxyColors.TextMuted
                                )
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = activeRoute,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 40 }) togetherWith
                                    (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 60 })
                            },
                            label = "routeTransition"
                        ) { route ->
                            when (route) {
                                "dashboard" -> DashboardScreen(
                                    repo = repo,
                                    user = user,
                                    onNavigate = { activeRoute = it },
                                    onNavUpdated = { navigation = it }
                                )
                                "pos" -> PosScreen(repo = repo, onGoToShift = { activeRoute = "shifts" })
                                "shifts" -> ShiftsScreen(repo = repo, onOpenPos = { activeRoute = "pos" })
                                "transactions" -> TransactionsScreen(repo = repo, user = user)
                                "commissions" -> CommissionsScreen(repo = repo)
                                "attendance" -> AttendanceScreen(repo = repo)
                                "expenses" -> ExpensesScreen(repo = repo)
                                "categories" -> CategoriesScreen(repo = repo)
                                "services" -> ServicesScreen(repo = repo)
                                "products" -> ProductsScreen(repo = repo)
                                "branches" -> BranchesScreen(repo = repo)
                                "users" -> UsersScreen(repo = repo)
                                "payroll" -> PayrollScreen(repo = repo)
                                "ranking" -> RankingScreen(repo = repo)
                                "finance_reports" -> FinanceReportScreen(repo = repo)
                                "shift_reports" -> ShiftReportsScreen(repo = repo, user = user)
                                "settings" -> SettingsScreen(repo = repo)
                                "feature_access" -> FeatureAccessScreen(repo = repo)
                                "data_cleanup" -> DataCleanupScreen(repo = repo)
                                "backup" -> BackupScreen(repo = repo)
                                "profile" -> ProfileScreen(
                                    repo = repo,
                                    user = user,
                                    onUserUpdated = { currentUser = it },
                                    onLogout = { currentUser = null; activeRoute = "dashboard" }
                                )
                                else -> DashboardScreen(repo, user, { activeRoute = it }, { navigation = it })
                            }
                        }
                    }
                }

                if (showMenuDialog) {
                    val groups = mapOf(
                        "operations" to "Operasional",
                        "management" to "Manajemen",
                        "reports" to "Laporan & Analisa",
                        "system" to "Sistem"
                    )
                    val grouped = navigation.groupBy { it.group }
                    RoxyCenteredDialog(title = "Semua Menu", onDismiss = { showMenuDialog = false }) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 460.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            groups.forEach { (gKey, gLabel) ->
                                val itemsInGroup = grouped[gKey].orEmpty()
                                if (itemsInGroup.isNotEmpty()) {
                                    item(key = "grp_$gKey") {
                                        Text(gLabel.uppercase(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                                    }
                                    item(key = "grid_$gKey") {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            itemsInGroup.chunked(2).forEach { pair ->
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    pair.forEach { navItem ->
                                                        val (fg, bg) = semanticColorPair(navItem.color)
                                                        Surface(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .clickable {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    activeRoute = navItem.key
                                                                    showMenuDialog = false
                                                                },
                                                            color = if (activeRoute == navItem.key) RoxyColors.PrimarySoft else RoxyColors.Canvas,
                                                            shape = RoundedCornerShape(12.dp)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(10.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(bg),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Icon(RoxyIcons.fromName(navItem.icon), null, tint = fg, modifier = Modifier.size(18.dp))
                                                                }
                                                                Text(
                                                                    navItem.shortTitle.ifBlank { navItem.title },
                                                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 6.dp))
                                RoxyPrimaryButton(
                                    text = "Logout",
                                    icon = Icons.AutoMirrored.Rounded.Logout,
                                    containerColor = RoxyColors.DangerSolid,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        showMenuDialog = false
                                        scope.launch {
                                            runCatching { repo.logout() }
                                            repo.sessionStore.clearSession()
                                            currentUser = null
                                            activeRoute = "dashboard"
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
