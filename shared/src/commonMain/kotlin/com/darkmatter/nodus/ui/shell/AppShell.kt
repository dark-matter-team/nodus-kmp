
package com.darkmatter.nodus.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.ui.screens.catalog.CatalogScreen
import com.darkmatter.nodus.ui.screens.goallab.GoalLabScreen
import com.darkmatter.nodus.ui.screens.profile.ProfileScreen
import com.darkmatter.nodus.ui.screens.profile.ProfileViewModel
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NebulaBackground
import com.darkmatter.nodus.ui.theme.khandFontFamily
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.ic_focus
import nodus.shared.generated.resources.ic_moon
import nodus.shared.generated.resources.ic_sun
import org.jetbrains.compose.resources.painterResource

// Від цієї ширини вікна показуємо бічне меню (десктоп), менше: нижню панель (телефон)
private val DesktopBreakpoint = 600.dp

// Пігулка під іконкою активної вкладки в нижній панелі
private val NavIndicatorShape = RoundedCornerShape(16.dp)

// Набір кольорів оболонки для однієї теми. Значення позначені "≈" оцінені зі скриншотів: звірити з Figma
private class ShellPalette(
    val sidebar: Color,
    val bottomBar: Color,
    val activeStart: Color,
    val activeEnd: Color,
    val inactiveFill: Color,
    val activeText: Color,
    val inactiveText: Color,
    val avatarFill: Color,
    val avatarBorder: Color,
)

private val DarkPalette = ShellPalette(
    sidebar = Color(0xFF7A70C7).copy(alpha = 0.20f),
    bottomBar = Color(0xFF7A70C7).copy(alpha = 0.20f),
    activeStart = Color(0xFF7B5BB8),   // ≈
    activeEnd = Color(0xFF3A1D55),     // ≈
    inactiveFill = Color(0xFF1B0C7A),  // ≈
    activeText = Color(0xFFE6DFFA),    // ≈
    inactiveText = Color(0xFF7F77C9),  // ≈
    avatarFill = Color(0xFF10086E),    // ≈
    avatarBorder = Color(0xFF7B6FD0),  // ≈
)

private val LightPalette = ShellPalette(
    sidebar = Color(0xFFB051D3).copy(alpha = 0.60f),     // ≈ (як нижня панель)
    bottomBar = Color(0xFFB051D3).copy(alpha = 0.60f),   // з Figma: B051D3, 60%
    activeStart = Color(0xFF8A4CB8),   // ≈
    activeEnd = Color(0xFF5E2D8A),     // ≈
    inactiveFill = Color(0xFFBF6EE3),  // ≈
    activeText = Color(0xFFF3E8FB),    // ≈
    inactiveText = Color(0xFFDDB6F2),  // ≈
    avatarFill = Color(0xFFF3E1FA),    // ≈
    avatarBorder = Color(0xFF5B2A86),  // ≈
)

@Composable
fun AppShell(
    onOpenRoadmap: (roadmapId: String) -> Unit,
    onNewGoal: (() -> Unit)?,
    viewModel: ShellViewModel = viewModel { ShellViewModel() },
    // Профіль живе на рівні оболонки: при перемиканні вкладок він не завантажується наново
    profileViewModel: ProfileViewModel = viewModel { ProfileViewModel() },
) {
    val username by viewModel.username.collectAsState()
    // rememberSaveable: вибрана вкладка переживає поворот екрана й перезапуск процесу на Android
    var selectedTab by rememberSaveable { mutableStateOf(ShellTab.GoalLab) }
    // Тему беремо з CompositionLocal, який надає App(): AppNavHost про тему нічого не знає
    val themeState = LocalThemeState.current
    val isDarkTheme = themeState.isDark
    val palette = if (isDarkTheme) DarkPalette else LightPalette

    // Surface дає фон із теми й правильний колір тексту
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (maxWidth >= DesktopBreakpoint) {
                Row(modifier = Modifier.fillMaxSize()) {
                    SideMenu(
                        selected = selectedTab,
                        onSelect = { selectedTab = it },
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = themeState.toggle,
                        username = username,
                        palette = palette,
                    )
                    TabContent(
                        tab = selectedTab,
                        onOpenRoadmap = onOpenRoadmap,
                        onNewGoal = onNewGoal,
                        profileViewModel = profileViewModel,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                // statusBarsPadding: вміст опускається під системний рядок із годинником (на десктопі = 0)
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                    TabContent(
                        tab = selectedTab,
                        onOpenRoadmap = onOpenRoadmap,
                        onNewGoal = onNewGoal,
                        profileViewModel = profileViewModel,
                        // На телефоні бічного меню з перемикачем теми нема: перемикач у профілі
                        themeSwitchInProfile = true,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    BottomBar(selected = selectedTab, onSelect = { selectedTab = it }, palette = palette)
                }
            }
        }
    }
}

/**
 * Вкладка Focus ще в розробці: замість службового тексту зрозумілий порожній стан, як радять гайдлайни
 * (що це буде й що робити зараз), у фоні й кольорах решти вкладок.
 */
@Composable
private fun FocusComingSoon() {
    val dark = LocalThemeState.current.isDark
    val title = if (dark) Color(0xFFE6DFFA) else Color(0xFF652C81)
    val text = if (dark) Color(0xFFADA9DA) else Color(0xFF822CAD)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (dark) NebulaBackground()
        Column(
            modifier = Modifier.padding(32.dp).widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_focus), contentDescription = null, tint = title, modifier = Modifier.size(64.dp))
            Text("Focus mode is coming soon", color = title, fontFamily = khandFontFamily(), fontSize = 26.sp, textAlign = TextAlign.Center)
            Text(
                text = "A timer for working on one step of your tree at a time. For now, open a tree in Goal Lab and tick off its checklist.",
                color = text,
                fontFamily = khandFontFamily(),
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TabContent(
    tab: ShellTab,
    onOpenRoadmap: (String) -> Unit,
    onNewGoal: (() -> Unit)?,
    profileViewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
    themeSwitchInProfile: Boolean = false,
) {
    Box(modifier = modifier) {
        when (tab) {
            ShellTab.GoalLab -> GoalLabScreen(onOpenRoadmap = onOpenRoadmap, onNewGoal = onNewGoal)
            ShellTab.StarMap -> CatalogScreen(onOpenRoadmap = onOpenRoadmap)
            ShellTab.Focus -> FocusComingSoon()
            ShellTab.Profile -> ProfileScreen(viewModel = profileViewModel, showThemeSwitch = themeSwitchInProfile)
        }
    }
}

@Composable
private fun SideMenu(
    selected: ShellTab,
    onSelect: (ShellTab) -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    username: String,
    palette: ShellPalette,
) {
    val khand = khandFontFamily()
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(280.dp)
            .background(palette.sidebar)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Аватар і ім'я: клік відкриває Profile (окремого пункту для нього в меню нема)
        Column(
            modifier = Modifier.clickable { onSelect(ShellTab.Profile) }.padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(palette.avatarFill)
                    .border(2.dp, palette.avatarBorder, CircleShape),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = username,
                color = if (selected == ShellTab.Profile) palette.activeText else palette.inactiveText,
                fontFamily = khand,
                fontSize = 22.sp,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Лише три вкладки: Profile відкривається через аватар
        Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
            ShellTab.entries.filter { it != ShellTab.Profile }.forEach { tab ->
                SideMenuItem(
                    tab = tab,
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    palette = palette,
                )
            }
        }

        // weight(1f) забирає весь вільний простір і штовхає перемикач униз
        Spacer(modifier = Modifier.weight(1f))

        TextButton(onClick = onToggleTheme) {
            Icon(
                painter = painterResource(if (isDarkTheme) Res.drawable.ic_sun else Res.drawable.ic_moon),
                contentDescription = null,
                tint = palette.activeText,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isDarkTheme) "LIGHT MODE" else "DARK MODE",
                color = palette.activeText,
                fontFamily = khand,
                fontSize = 18.sp,
            )
        }
    }
}

@Composable
private fun SideMenuItem(
    tab: ShellTab,
    selected: Boolean,
    onClick: () -> Unit,
    palette: ShellPalette,
) {
    val shape = RoundedCornerShape(10.dp)
    val khand = khandFontFamily()
    val contentColor = if (selected) palette.activeText else palette.inactiveText
    // Активний пункт: градієнт; неактивний: суцільна заливка
    val fill: Brush = if (selected) {
        Brush.horizontalGradient(listOf(palette.activeStart, palette.activeEnd))
    } else {
        SolidColor(palette.inactiveFill)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
                .size(40.dp),
        )
        Text(
            text = tab.title.uppercase(),
            color = contentColor,
            fontFamily = khand,
            fontWeight = FontWeight.Medium,
            fontSize = 24.sp,
        )
    }
}

@Composable
private fun BottomBar(
    selected: ShellTab,
    onSelect: (ShellTab) -> Unit,
    palette: ShellPalette,
) {
    // Спершу background, потім navigationBarsPadding: фон тягнеться до низу екрана,
    // а іконки піднімаються над смужкою жестів
    Row(
        modifier = Modifier.fillMaxWidth().background(palette.bottomBar).navigationBarsPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Як навігація Material 3: іконка з підписом (самі іконки вгадувати важче), активна в пігулці
        ShellTab.entries.forEach { tab ->
            val active = tab == selected
            val color = if (active) palette.activeText else palette.inactiveText
            Column(
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) })
                    .padding(top = 10.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(NavIndicatorShape)
                        .background(if (active) Brush.horizontalGradient(listOf(palette.activeStart, palette.activeEnd)) else SolidColor(Color.Transparent))
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painter = painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
                }
                Text(text = tab.title, color = color, fontFamily = khandFontFamily(), fontSize = 14.sp, maxLines = 1)
            }
        }
    }
}
