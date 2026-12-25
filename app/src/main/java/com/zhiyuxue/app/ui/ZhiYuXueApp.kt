package com.zhiyuxue.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zhiyuxue.app.AppContainer
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.doc.DocScreen
import com.zhiyuxue.app.ui.doc.DocViewModel
import com.zhiyuxue.app.ui.home.HomeScreen
import com.zhiyuxue.app.ui.home.HomeViewModel
import com.zhiyuxue.app.ui.jw.JwLoginScreen
import com.zhiyuxue.app.ui.jw.JwScheduleViewModel
import com.zhiyuxue.app.ui.kb.KbScreen
import com.zhiyuxue.app.ui.kb.KbViewModel
import com.zhiyuxue.app.ui.mail.MailScreen
import com.zhiyuxue.app.ui.mail.MailViewModel
import com.zhiyuxue.app.ui.mine.MeScreen
import com.zhiyuxue.app.ui.mine.MeViewModel
import com.zhiyuxue.app.ui.navigation.BottomDest
import com.zhiyuxue.app.ui.navigation.Routes
import com.zhiyuxue.app.ui.plan.PlanScreen
import com.zhiyuxue.app.ui.schedule.ScheduleViewModel
import com.zhiyuxue.app.ui.search.SearchScreen
import com.zhiyuxue.app.ui.search.SearchViewModel
import com.zhiyuxue.app.ui.theme.SiteColors
import com.zhiyuxue.app.ui.timer.FocusStatsScreen
import com.zhiyuxue.app.ui.timer.FocusStatsViewModel
import com.zhiyuxue.app.ui.timer.TimerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun ZhiYuXueApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = BottomDest.entries.any { it.route == currentRoute }
    val app = LocalContext.current.applicationContext as Application
    val activity = LocalContext.current as ComponentActivity
    val jwVm: JwScheduleViewModel = viewModel(
        viewModelStoreOwner = activity,
        factory = JwScheduleViewModel.factory(
            container.jwScheduleRepository,
            container.authRepository
        )
    )
    // Activity-scoped: bottom-tab switches used to destroy Plan's NavBackStackEntry
    // and wipe the in-memory countdown (timer appeared "reset").
    val timerVm: TimerViewModel = viewModel(
        viewModelStoreOwner = activity,
        factory = TimerViewModel.factory(
            app,
            container.timerRepository,
            container.authRepository
        )
    )
    val loggedIn by container.authRepository.loggedIn.collectAsStateWithLifecycle(
        initialValue = container.authRepository.isLoggedInNow()
    )
    LifecycleResumeEffect(timerVm) {
        timerVm.syncFromRuntime()
        timerVm.syncSessions()
        onPauseOrDispose { }
    }
    var mailUnread by remember { mutableIntStateOf(0) }
    LaunchedEffect(loggedIn) {
        if (!loggedIn) {
            mailUnread = 0
            return@LaunchedEffect
        }
        while (isActive) {
            container.mailRepository.unread()
                .onSuccess { mailUnread = it.coerceAtLeast(0) }
                .onFailure { /* keep last */ }
            delay(45_000)
        }
    }
    // Refresh badge when leaving mail tab
    LaunchedEffect(currentRoute, loggedIn) {
        if (loggedIn && currentRoute != BottomDest.Mail.route) {
            container.mailRepository.unread()
                .onSuccess { mailUnread = it.coerceAtLeast(0) }
        }
    }

    Scaffold(
        containerColor = SiteColors.canvas,
        // With bottom bar: top/sides only (gesture inset is on the bar). Without: full safeDrawing.
        contentWindowInsets = if (showBottomBar) {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
        } else {
            WindowInsets.safeDrawing
        },
        bottomBar = {
            if (showBottomBar) {
                InstantBottomBar(
                    currentRoute = currentRoute,
                    mailUnread = mailUnread,
                    onSelect = { dest ->
                        if (currentRoute == dest.route) return@InstantBottomBar
                        navController.navigate(dest.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = false
                            }
                            launchSingleTop = true
                            restoreState = false
                        }
                    }
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = BottomDest.Home.route,
            modifier = Modifier.padding(padding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) {
            composable(BottomDest.Home.route) {
                val vm: HomeViewModel = viewModel(
                    factory = HomeViewModel.factory(container.homeRepository, container.authRepository)
                )
                HomeScreen(
                    viewModel = vm,
                    onOpenKb = { kb -> navController.navigate(Routes.kb(kb)) },
                    onOpenSearch = { navController.navigate(Routes.SEARCH) }
                )
            }
            composable(Routes.SEARCH) {
                val vm: SearchViewModel = viewModel(
                    factory = SearchViewModel.factory(
                        container.homeRepository,
                        container.authRepository
                    )
                )
                SearchScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenDoc = { kb, doc -> navController.navigate(Routes.doc(kb, doc)) }
                )
            }
            composable(BottomDest.Plan.route) {
                val scheduleVm: ScheduleViewModel =
                    viewModel(
                        factory = ScheduleViewModel.factory(
                            container.scheduleRepository,
                            container.authRepository
                        )
                    )
                PlanScreen(
                    scheduleVm = scheduleVm,
                    timerVm = timerVm,
                    jwVm = jwVm,
                    onNeedJwLogin = { navController.navigate(Routes.JW_LOGIN) },
                    onOpenFocusStats = { navController.navigate(Routes.FOCUS_STATS) }
                )
            }
            composable(Routes.FOCUS_STATS) {
                val focusVm: FocusStatsViewModel = viewModel(
                    factory = FocusStatsViewModel.factory(container.timerRepository)
                )
                FocusStatsScreen(
                    viewModel = focusVm,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.JW_LOGIN) {
                JwLoginScreen(
                    onBack = { navController.popBackStack() },
                    onSessionCaptured = { base, cookie ->
                        jwVm.onSessionCaptured(base, cookie)
                        navController.popBackStack()
                    }
                )
            }
            composable(BottomDest.Mail.route) {
                val vm: MailViewModel = viewModel(
                    factory = MailViewModel.factory(app, container.mailRepository, container.authRepository)
                )
                MailScreen(
                    viewModel = vm,
                    onNeedLogin = {
                        navController.navigate(BottomDest.Me.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                            launchSingleTop = true
                            restoreState = false
                        }
                    }
                )
            }
            composable(BottomDest.Me.route) {
                val vm: MeViewModel = viewModel(
                    factory = MeViewModel.factory(container.authRepository, container.statsRepository)
                )
                MeScreen(vm)
            }
            composable(
                route = Routes.KB,
                arguments = listOf(navArgument("kb") { type = NavType.StringType })
            ) { entry ->
                val kb = entry.arguments?.getString("kb").orEmpty()
                val vm: KbViewModel = viewModel(
                    key = "kb-$kb",
                    factory = KbViewModel.factory(kb, container.homeRepository, container.authRepository)
                )
                KbScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenDoc = { doc, _ -> navController.navigate(Routes.doc(kb, doc)) }
                )
            }
            composable(
                route = Routes.DOC,
                arguments = listOf(
                    navArgument("kb") { type = NavType.StringType },
                    navArgument("doc") { type = NavType.StringType }
                )
            ) { entry ->
                val kb = entry.arguments?.getString("kb").orEmpty()
                val doc = entry.arguments?.getString("doc").orEmpty()
                val vm: DocViewModel = viewModel(
                    key = "doc-$kb-$doc",
                    factory = DocViewModel.factory(kb, doc, container.homeRepository, container.authRepository)
                )
                DocScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun InstantBottomBar(
    currentRoute: String?,
    mailUnread: Int,
    onSelect: (BottomDest) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SiteColors.surface)
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SiteColors.line)
        ) {}
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomDest.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                Column(
                    Modifier
                        .weight(1f)
                        .siteClickable { onSelect(dest) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box {
                        Icon(
                            dest.icon,
                            contentDescription = dest.label,
                            tint = if (selected) SiteColors.accent else SiteColors.muted,
                            modifier = Modifier.size(22.dp)
                        )
                        if (dest == BottomDest.Mail && mailUnread > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-2).dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(SiteColors.danger)
                            )
                        }
                    }
                    Text(
                        dest.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) SiteColors.accent else SiteColors.muted
                    )
                }
            }
        }
    }
}
