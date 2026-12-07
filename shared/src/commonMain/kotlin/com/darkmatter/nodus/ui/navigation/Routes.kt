package com.darkmatter.nodus.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object OnboardingRoute

@Serializable
data object LoginRoute

@Serializable
data object RegisterRoute

@Serializable
data object ForgotPasswordRoute

@Serializable
data class VerifyCodeRoute(val email: String)

@Serializable
data class NewPasswordRoute(val email: String, val code: String)

@Serializable
data object PasswordChangedRoute

@Serializable
data object CatalogRoute

@Serializable
data object SettingsRoute

@Serializable
data object MainRoute

/** Онбординг після входу, крок 1: перевірка дерев і форма генерації (KNU-118). */
@Serializable
data object GuidedOnboardingRoute

/** Онбординг після входу, кроки 2 і 3 на щойно згенерованому дереві. */
@Serializable
data class GuidedTreeRoute(val roadmapId: String)

@Serializable
data object GenerationRoute

@Serializable
data class RoadmapRoute(val roadmapId: String)