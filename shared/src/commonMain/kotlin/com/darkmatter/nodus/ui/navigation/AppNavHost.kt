package com.darkmatter.nodus.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.ui.screens.GenerationScreen
import com.darkmatter.nodus.core.session.SessionManager
import com.darkmatter.nodus.data.repository.GenerationTracker
import com.darkmatter.nodus.data.storage.OnboardingStorage
import com.darkmatter.nodus.ui.onboarding.OnboardingScreen
import com.darkmatter.nodus.ui.onboarding.guided.GuidedGate
import com.darkmatter.nodus.ui.onboarding.guided.GuidedOnboardingScreen
import com.darkmatter.nodus.ui.screens.auth.ForgotPasswordScreen
import com.darkmatter.nodus.ui.screens.auth.LoginScreen
import com.darkmatter.nodus.ui.screens.auth.NewPasswordScreen
import com.darkmatter.nodus.ui.screens.auth.PasswordChangedScreen
import com.darkmatter.nodus.ui.screens.auth.RegisterScreen
import com.darkmatter.nodus.ui.screens.auth.VerifyCodeScreen
import com.darkmatter.nodus.ui.screens.roadmap.RoadmapScreen
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import com.darkmatter.nodus.ui.shell.AppShell
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.SystemBarsAppearance

@Composable
fun AppNavHost(
    sessionManager: SessionManager = AppContainer.sessionManager,
    onboardingStorage: OnboardingStorage = AppContainer.onboardingStorage,
    generationTracker: GenerationTracker = AppContainer.generationTracker,
) {
    val navController = rememberNavController()

    // Обчислюється один раз: зміна стартового екрана під час роботи перебудувала б весь граф
    val startDestination = remember {
        resolveStartDestination(
            onboardingCompleted = onboardingStorage.isCompleted(),
            isLoggedIn = sessionManager.isLoggedIn.value,
            guidedCompleted = onboardingStorage.isGuidedCompleted(),
        )
    }

    // Вихід з акаунта або 401 на будь-якому екрані: сесія завершилась, ведемо на вхід.
    // Онбординг після входу скидаємо: наступний акаунт на цьому пристрої може бути без дерев
    LaunchedEffect(navController) {
        sessionManager.isLoggedIn
            .drop(1)
            .filter { isLoggedIn -> !isLoggedIn }
            .collect {
                onboardingStorage.resetGuided()
                navController.navigateToLogin()
            }
    }

    // Іконки статус-бара під фон поточного екрана: застосунок і дерево йдуть за темою,
    // вхід та обидва онбординги завжди на темній "туманності"
    val destination = navController.currentBackStackEntryAsState().value?.destination
    val followsTheme = listOf(MainRoute::class, RoadmapRoute::class, GenerationRoute::class).any { destination?.hasRoute(it) == true }
    SystemBarsAppearance(dark = !followsTheme || LocalThemeState.current.isDark)

    // Онбординг після входу пройдено, пропущено чи не потрібен (дерева вже є): більше не показуємо
    val finishGuided: () -> Unit = {
        onboardingStorage.setGuidedCompleted()
        navController.navigate(MainRoute) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }
    val afterSignIn: () -> Unit = {
        navController.navigateToMain(guided = !onboardingStorage.isGuidedCompleted())
    }

    // Один раз за запуск, якщо користувач уже увійшов: чи не триває збережена генерація (п. 5 контракту).
    // Якщо так, відкриваємо екран генерації: він підхопить її сам.
    LaunchedEffect(Unit) {
        if (startDestination == MainRoute && generationTracker.checkSavedGeneration()) {
            navController.navigate(GenerationRoute)
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable<OnboardingRoute> {
            OnboardingScreen(
                onFinished = {
                    // Спершу зберігаємо прапорець, потім переходимо далі
                    onboardingStorage.setCompleted()
                    val next = resolveStartDestination(
                        onboardingCompleted = true,
                        isLoggedIn = sessionManager.isLoggedIn.value,
                        guidedCompleted = onboardingStorage.isGuidedCompleted(),
                    )
                    navController.navigate(next) {
                        // Прибираємо онбординг зі стеку, щоб "назад" не повертало на слайди
                        popUpTo<OnboardingRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<LoginRoute> {
            LoginScreen(
                onLoggedIn = afterSignIn,
                onOpenRegister = { navController.navigate(RegisterRoute) },
                onForgotPassword = { navController.navigate(ForgotPasswordRoute) },
            )
        }
        composable<MainRoute> {
            AppShell(
                onOpenRoadmap = { roadmapId -> navController.navigate(RoadmapRoute(roadmapId)) },
                onNewGoal = { navController.navigate(GenerationRoute) },
            )
        }

        composable<GenerationRoute> {
            GenerationScreen(
                onBack = { navController.popBackStack() },
                onRoadmapReady = { roadmapId ->
                    // Дерево готове: відкриваємо його і прибираємо форму зі стеку,
                    // щоб "Назад" з дерева вів у список цілей, а не в стару форму.
                    navController.navigate(RoadmapRoute(roadmapId)) {
                        popUpTo<GenerationRoute> { inclusive = true }
                    }
                },
            )
        }

        // Онбординг після входу: крок 1 це форма генерації з KNU-40, її SKIP пропускає онбординг
        composable<GuidedOnboardingRoute> {
            GuidedGate(
                onHasTrees = finishGuided,
                // Без мережі не знаємо, чи є дерева: пускаємо в застосунок і перевіримо наступного разу
                onUnavailable = {
                    navController.navigate(MainRoute) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
            ) {
                GenerationScreen(
                    onBack = finishGuided,
                    guided = true,
                    onRoadmapReady = { roadmapId ->
                        navController.navigate(GuidedTreeRoute(roadmapId)) {
                            popUpTo<GuidedOnboardingRoute> { inclusive = true }
                        }
                    },
                )
            }
        }

        composable<GuidedTreeRoute> { entry ->
            GuidedOnboardingScreen(
                roadmapId = entry.toRoute<GuidedTreeRoute>().roadmapId,
                onFinished = finishGuided,
            )
        }

        composable<RoadmapRoute> { entry ->
            RoadmapScreen(
                roadmapId = entry.toRoute<RoadmapRoute>().roadmapId,
                onBack = { navController.popBackStack() },
            )
        }


        composable<RegisterRoute> {
            RegisterScreen(
                onRegistered = afterSignIn,
                onOpenLogin = { navController.popBackStack() },
            )
        }

        composable<ForgotPasswordRoute> {
            ForgotPasswordScreen(
                onCodeSent = { email -> navController.navigate(VerifyCodeRoute(email)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable<VerifyCodeRoute> { entry ->
            val route = entry.toRoute<VerifyCodeRoute>()
            VerifyCodeScreen(
                email = route.email,
                onCodeVerified = { code -> navController.navigate(NewPasswordRoute(route.email, code)) },
                // "Change Email" повертає на введення email
                onChangeEmail = { navController.popBackStack() },
            )
        }

        composable<NewPasswordRoute> { entry ->
            val route = entry.toRoute<NewPasswordRoute>()
            NewPasswordScreen(
                email = route.email,
                code = route.code,
                onPasswordReset = {
                    // Після зміни пароля назад до коду чи нового пароля вже не повертаємось
                    navController.navigate(PasswordChangedRoute) {
                        popUpTo<ForgotPasswordRoute> { inclusive = true }
                    }
                },
                // Код уже перевірено, тож повертаємось одразу на вхід, а не до введення коду
                onBack = { navController.popBackStack<LoginRoute>(inclusive = false) },
            )
        }

        composable<PasswordChangedRoute> {
            PasswordChangedScreen(
                // Повертаємось на вже наявний у стеку екран входу
                onSignIn = { navController.popBackStack<LoginRoute>(inclusive = false) },
            )
        }
    }
}

/**
 * Стартовий екран без мережевих запитів, щоб застосунок запускався офлайн:
 * спершу онбординг (лише при першому запуску), потім вхід або одразу каталог, якщо є сесія.
 * Якщо сесія є, але онбординг після входу на цьому пристрої ще не пройдено, спершу він
 * (сам перевірить, чи в акаунті вже є дерева).
 */
private fun resolveStartDestination(onboardingCompleted: Boolean, isLoggedIn: Boolean, guidedCompleted: Boolean): Any = when {
    !onboardingCompleted -> OnboardingRoute
    isLoggedIn && !guidedCompleted -> GuidedOnboardingRoute
    isLoggedIn -> MainRoute
    else -> LoginRoute
}

/** Очищає весь стек: після виходу "назад" не має повертати на захищені екрани. */
private fun NavHostController.navigateToLogin() {
    navigate(LoginRoute) {
        popUpTo(graph.id) { inclusive = true }
    }
}

/**
 * Після входу чи реєстрації auth-екрани прибираються зі стеку, щоб "назад" не повертало на них.
 * [guided]: спершу онбординг після входу (KNU-118), а не головний екран.
 */
private fun NavHostController.navigateToMain(guided: Boolean) {
    navigate(if (guided) GuidedOnboardingRoute else MainRoute) {
        popUpTo<LoginRoute> { inclusive = true }
    }
}
