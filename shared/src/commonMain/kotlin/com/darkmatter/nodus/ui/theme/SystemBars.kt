package com.darkmatter.nodus.ui.theme

import androidx.compose.runtime.Composable

/**
 * Колір іконок системних панелей (годинник, мережа, навігація) під тему застосунку: світлі на темній темі,
 * темні на світлій. Потрібно лише на Android; на десктопі й iOS нічого не робить.
 */
@Composable
internal expect fun SystemBarsAppearance(dark: Boolean)
