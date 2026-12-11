package com.darkmatter.nodus.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.darkmatter.nodus.data.model.UserDto
import com.darkmatter.nodus.ui.screens.goallab.PillButton
import com.darkmatter.nodus.ui.screens.goallab.goalLabTextStyle
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NebulaBackground
import com.darkmatter.nodus.ui.theme.NodusColors
import com.darkmatter.nodus.ui.theme.khandFontFamily
import com.darkmatter.nodus.ui.theme.outerShadow
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.ic_moon
import nodus.shared.generated.resources.ic_profile
import nodus.shared.generated.resources.ic_sun
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.shadow.Shadow as BoxShadow

// Від цієї ширини три картки стоять в ряд, як у "Desktop User Page L"
private val WideLayout = 900.dp
private val CardShape = RoundedCornerShape(10.dp)
private val CardBorder = Color(0xFFF8F8F8)
private val DropShadow = BoxShadow(radius = 4.dp, color = NodusColors.Shadow, offset = DpOffset(0.dp, 4.dp))

/**
 * Кольори з макетів "Android Main Page Dark-1" і "Light-3" (екран профілю). Десктопного макета
 * в темній темі нема, тож десктоп бере ті самі кольори.
 */
private class ProfilePalette(
    val header: Color,
    val accountFill: Color,
    val statsFill: Color,
    val settingsFill: Color,
    val avatarFill: Color,
    val avatarLine: Color,
    val nickname: Color,
    val email: Color,
    val memberSince: Color,
    val summaryTitle: Color,
    val activeTileFill: Color,
    val activeTileText: Color,
    val completedTileFill: Color,
    val completedTileText: Color,
    val logOutText: Color,
) {
    companion object {
        val Dark = ProfilePalette(
            header = Color(0xFFECECEC),
            accountFill = Color(0xFF0D0059).copy(alpha = 0.6f),
            statsFill = Color(0xFF5545B0).copy(alpha = 0.6f),
            settingsFill = Color(0xFF080322).copy(alpha = 0.6f),
            avatarFill = Color(0xFF0A007A),
            avatarLine = Color(0xFFAF9AE9),
            nickname = Color(0xFFAF9AE9),
            email = Color(0xFF7548F0),
            memberSince = Color(0xFF593AB0),
            summaryTitle = Color(0xFFF8F8F8),
            activeTileFill = Color(0xFF0D0059).copy(alpha = 0.6f),
            activeTileText = Color(0xFF9BAEFF),
            completedTileFill = Color(0xFF9BAEFF).copy(alpha = 0.6f),
            completedTileText = Color(0xFF0D0059),
            logOutText = Color(0xFFADA9DA),
        )

        val Light = ProfilePalette(
            header = Color(0xFFECECEC),
            accountFill = Color(0xFFF6BFFF).copy(alpha = 0.6f),
            statsFill = Color(0xFFDE78D9).copy(alpha = 0.6f),
            settingsFill = Color(0xFFE594E9).copy(alpha = 0.6f),
            avatarFill = Color(0xFFFCE6FF),
            avatarLine = Color(0xFF652C81),
            nickname = Color(0xFFFFE4FF),
            email = Color(0xFF9954AD),
            memberSince = Color(0xFF652C81),
            summaryTitle = Color(0xFFF8F8F8),
            activeTileFill = Color(0xFFE883E0).copy(alpha = 0.6f),
            activeTileText = Color(0xFF652C81),
            completedTileFill = Color(0xFF652C81).copy(alpha = 0.6f),
            completedTileText = Color(0xFFE883E0),
            logOutText = Color(0xFF652C81),
        )
    }
}

private val LogOutFill = SolidColor(Color(0xFFF4F4FF).copy(alpha = 0.2f))

// Радіальний градієнт кнопки з макета (темніший центр), розтягнутий по ширині
private val DeleteFill = Brush.horizontalGradient(
    0f to Color(0xFFC71517).copy(alpha = 0.8f),
    0.5f to Color(0xFF951B1D).copy(alpha = 0.8f),
    1f to Color(0xFFC71517).copy(alpha = 0.8f),
)
private val DeleteText = Color(0xFFF79ABF)

/**
 * "Profile & Settings": картка акаунта, лічильники дерев, вихід і видалення акаунта.
 * Push Notifications, Streak Reminder і Achievements з макета поза обсягом (Icebox, бекенда нема).
 * [showThemeSwitch]: перемикач теми в налаштуваннях (на телефоні, де нема бічного меню з ним).
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
    showThemeSwitch: Boolean = false,
) {
    val state by viewModel.uiState.collectAsState()
    val palette = if (LocalThemeState.current.isDark) ProfilePalette.Dark else ProfilePalette.Light
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.refreshStats() }

    val actionError = (state as? ProfileUiState.Content)?.actionError
    LaunchedEffect(actionError) {
        if (actionError != null) {
            snackbarHostState.showSnackbar(actionError)
            viewModel.onActionErrorShown()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayout
        if (LocalThemeState.current.isDark) NebulaBackground()
        when (val s = state) {
            is ProfileUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            is ProfileUiState.Error -> Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(s.message, style = goalLabTextStyle(palette.header, 16.sp, FontWeight.Medium), textAlign = TextAlign.Center)
                PillButton(
                    text = "Retry",
                    fill = LogOutFill,
                    textColor = palette.header,
                    enabled = true,
                    onClick = viewModel::retry,
                    height = 36.dp,
                    fontSize = 18.sp,
                )
            }
            is ProfileUiState.Content -> ProfileContent(
                state = s,
                palette = palette,
                wide = wide,
                showThemeSwitch = showThemeSwitch,
                onLogOut = viewModel::logout,
                onDelete = { confirmDelete = true },
            )
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete account?") },
            text = { Text("Your account and all your trees will be deleted. This can't be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.deleteAccount()
                    },
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ProfileContent(
    state: ProfileUiState.Content,
    palette: ProfilePalette,
    wide: Boolean,
    showThemeSwitch: Boolean,
    onLogOut: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (wide) 48.dp else 24.dp),
    ) {
        Text(
            text = "PROFILE & SETTINGS",
            style = goalLabTextStyle(palette.header, if (wide) 48.sp else 36.sp),
            textAlign = TextAlign.Center,
        )
        val account: @Composable (Modifier) -> Unit = { m ->
            Section("Account Card", palette, m) { AccountCard(state.user, palette, wide) }
        }
        val stats: @Composable (Modifier) -> Unit = { m ->
            Section("Quick Progress & Stats", palette, m) { StatsCard(state.stats, palette) }
        }
        val settings: @Composable (Modifier) -> Unit = { m ->
            Section("App & Account Settings", palette, m) {
                SettingsCard(palette, showThemeSwitch, deleting = state.deleting, onLogOut = onLogOut, onDelete = onDelete)
            }
        }
        if (wide) {
            Row(
                modifier = Modifier.widthIn(max = 1100.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                account(Modifier.weight(1.2f))
                stats(Modifier.weight(1f))
                settings(Modifier.weight(1f))
            }
        } else {
            val column = Modifier.fillMaxWidth().widthIn(max = 360.dp)
            account(column)
            stats(column)
            settings(column)
        }
    }
}

/** Підпис над карткою ("Account Card") і сама картка. */
@Composable
private fun Section(
    label: String,
    palette: ProfilePalette,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = goalLabTextStyle(palette.header, 16.sp, FontWeight.Medium), modifier = Modifier.padding(bottom = 12.dp))
        content()
    }
}

/** Напівпрозора картка з тонкою світлою рамкою і тінню, як прямокутники 52/75/78 у макеті. */
@Composable
private fun ProfileCard(
    fill: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .outerShadow(CardShape, DropShadow)
            .background(fill, CardShape)
            .border(0.5.dp, CardBorder, CardShape)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun AccountCard(user: UserDto, palette: ProfilePalette, wide: Boolean) {
    ProfileCard(palette.accountFill) {
        Avatar(avatarUrl = user.avatarUrl, size = if (wide) 120.dp else 76.dp, palette = palette)
        Text(
            text = user.nickname,
            style = goalLabTextStyle(palette.nickname, 32.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = user.email,
            style = goalLabTextStyle(palette.email, 18.sp, FontWeight.Medium).copy(textDecoration = TextDecoration.Underline),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        memberSinceLabel(user.createdAt)?.let {
            Text(
                text = it,
                style = goalLabTextStyle(palette.memberSince, 16.sp, FontWeight.Medium),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * Кругла аватарка: фото з avatarUrl (у Google-акаунтів воно є) через Coil, а поки воно вантажиться,
 * не завантажилось чи його нема, видно контур людини з макета.
 */
@Composable
private fun Avatar(avatarUrl: String?, size: Dp, palette: ProfilePalette) {
    Box(
        modifier = Modifier
            .size(size)
            .outerShadow(CircleShape, DropShadow)
            .background(palette.avatarFill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_profile),
            contentDescription = null,
            tint = palette.avatarLine,
            modifier = Modifier.size(size * 0.55f),
        )
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().clip(CircleShape),
            )
        }
        Box(Modifier.matchParentSize().border(2.dp, palette.avatarLine, CircleShape))
    }
}

@Composable
private fun StatsCard(stats: RoadmapStats?, palette: ProfilePalette) {
    ProfileCard(palette.statsFill) {
        Text("Dashboard Summary", style = goalLabTextStyle(palette.summaryTitle, 24.sp), textAlign = TextAlign.Center)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatTile(stats?.active, "Active\nRoadmaps", palette.activeTileFill, palette.activeTileText, Modifier.weight(1f))
            StatTile(stats?.completed, "Completed\nRoadmaps", palette.completedTileFill, palette.completedTileText, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(value: Int?, label: String, fill: Color, textColor: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .heightIn(min = 120.dp)
            .outerShadow(CardShape, DropShadow)
            .background(fill, CardShape)
            .border(0.5.dp, CardBorder, CardShape)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value?.toString() ?: "–",
            style = goalLabTextStyle(textColor, 48.sp).copy(fontFamily = khandFontFamily(), lineHeight = 48.sp),
        )
        Text(label, style = goalLabTextStyle(textColor, 16.sp, FontWeight.Medium).copy(shadow = null), textAlign = TextAlign.Center)
    }
}

@Composable
private fun SettingsCard(
    palette: ProfilePalette,
    showThemeSwitch: Boolean,
    deleting: Boolean,
    onLogOut: () -> Unit,
    onDelete: () -> Unit,
) {
    ProfileCard(palette.settingsFill) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (showThemeSwitch) ThemeSwitchRow(palette)
            SettingsButton("LOG OUT", LogOutFill, palette.logOutText, enabled = !deleting, onClick = onLogOut)
            SettingsButton("DELETE ACCOUNT", DeleteFill, DeleteText, enabled = !deleting, onClick = onDelete)
        }
    }
}

/** Рядок "Dark mode" з перемикачем: тапнути можна по всьому рядку, як у системних налаштуваннях. */
@Composable
private fun ThemeSwitchRow(palette: ProfilePalette) {
    val theme = LocalThemeState.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .toggleable(value = theme.isDark, role = Role.Switch, onValueChange = { theme.toggle() })
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter = painterResource(if (theme.isDark) Res.drawable.ic_moon else Res.drawable.ic_sun),
            contentDescription = null,
            tint = palette.logOutText,
            modifier = Modifier.size(26.dp),
        )
        Text("Dark mode", style = goalLabTextStyle(palette.logOutText, 20.sp), modifier = Modifier.weight(1f))
        // onCheckedChange = null: перемикач лише показує стан, тап обробляє весь рядок
        Switch(
            checked = theme.isDark,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFFF4EAF9),
                checkedTrackColor = Color(0xFF8651AC),
                checkedBorderColor = Color(0xFFF4EAF9).copy(alpha = 0.6f),
                uncheckedThumbColor = Color(0xFF652C81),
                uncheckedTrackColor = Color(0xFFFCE6FF),
                uncheckedBorderColor = Color(0xFF652C81),
            ),
        )
    }
}

@Composable
private fun SettingsButton(text: String, fill: Brush, textColor: Color, enabled: Boolean, onClick: () -> Unit) {
    PillButton(
        text = text,
        fill = fill,
        textColor = textColor,
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        height = 36.dp,
        fontSize = 20.sp,
    )
}
