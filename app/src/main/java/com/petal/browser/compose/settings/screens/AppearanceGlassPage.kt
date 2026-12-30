package com.petal.browser.compose.settings.screens

import com.petal.browser.ui.theme.PetalText

import com.petal.browser.ui.components.PetalSpring

import com.petal.browser.ui.theme.ExpressiveButtonShape
import com.petal.browser.ui.icons.imagetoolbox.AutoAwesome
import com.petal.browser.ui.icons.imagetoolbox.HyperOS
import com.petal.browser.ui.icons.imagetoolbox.ImageToolboxIcons
import com.petal.browser.ui.icons.imagetoolbox.ToggleOn
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import com.petal.browser.ui.containment.PetalSettingsSection
import com.petal.browser.ui.containment.liquidGlassChrome
import com.petal.browser.ui.theme.layout.UiExperience
import com.petal.browser.ui.theme.layout.PetalLayoutState
import com.petal.browser.ui.theme.layout.PetalLayoutSettings
import com.petal.browser.ui.theme.layout.PetalSwitchType
import com.petal.browser.ui.theme.layout.PetalSliderType
import com.petal.browser.ui.theme.layout.PetalShapeType
import com.petal.browser.ui.theme.layout.PetalContainmentShapeChoice
import com.petal.browser.ui.theme.layout.PetalBadgeShape
import com.petal.browser.ui.theme.layout.rememberPetalLayoutSettings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.preference.PreferenceManager
import androidx.appcompat.app.AppCompatDelegate
import com.petal.browser.unit.PetalAndroidUtils
import com.petal.browser.unit.PetalLanguages
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import com.petal.browser.ui.theme.trackRevealOrigin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import com.petal.browser.ui.kit.Card
import com.petal.browser.ui.kit.TextField
import com.petal.browser.ui.kit.IconButton
import com.petal.browser.ui.kit.TextButton
import com.petal.browser.ui.kit.FilledTonalButton
import com.petal.browser.ui.kit.Button
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petal.browser.compose.settings.viewmodel.AppearanceSettingsViewModel
import com.petal.browser.ui.components.*
import com.petal.browser.ui.theme.*
import com.petal.browser.unit.PetalHighRefreshRateManager
import com.petal.browser.widget.PetalSearchWidgetProvider
import androidx.compose.ui.res.stringResource
import com.petal.browser.R
import androidx.compose.runtime.saveable.rememberSaveable
import com.petal.browser.ui.theme.ThemeReveal

@Composable
fun AppearanceGlassPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    targetHighlightItemId: String? = null,
    viewModel: AppearanceSettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val liquidGlassEnabled by viewModel.liquidGlassEnabled.collectAsStateWithLifecycle()
    val liquidGlassAlpha by viewModel.liquidGlassAlpha.collectAsStateWithLifecycle()
    val liquidGlassSheen by viewModel.liquidGlassSheen.collectAsStateWithLifecycle()
    val liquidGlassRefraction by viewModel.liquidGlassRefraction.collectAsStateWithLifecycle()
    val liquidGlassRefractionWidth by viewModel.liquidGlassRefractionWidth.collectAsStateWithLifecycle()
    val liquidGlassContainments by viewModel.liquidGlassContainments.collectAsStateWithLifecycle()
    val liquidGlassBottomNav by viewModel.liquidGlassBottomNav.collectAsStateWithLifecycle()
    val liquidGlassAddressBar by viewModel.liquidGlassAddressBar.collectAsStateWithLifecycle()
    val onLiquidGlassEnabledChange: (Boolean) -> Unit = viewModel::setLiquidGlassEnabled
    val onLiquidGlassAlphaChange: (Float) -> Unit = viewModel::setLiquidGlassAlpha
    val onLiquidGlassSheenChange: (Float) -> Unit = viewModel::setLiquidGlassSheen
    val onLiquidGlassRefractionChange: (Float) -> Unit = viewModel::setLiquidGlassRefraction
    val onLiquidGlassRefractionWidthChange: (Float) -> Unit = viewModel::setLiquidGlassRefractionWidth
    val onLiquidGlassContainmentsChange: (Boolean) -> Unit = viewModel::setLiquidGlassContainments
    val onLiquidGlassBottomNavChange: (Boolean) -> Unit = viewModel::setLiquidGlassBottomNav
    val onLiquidGlassAddressBarChange: (Boolean) -> Unit = viewModel::setLiquidGlassAddressBar

    val onSelectExperience: (UiExperience) -> Unit = { exp ->
        val isGlass = (exp == UiExperience.LIQUID_GLASS)
        onLiquidGlassEnabledChange(isGlass)
        val sp = PreferenceManager.getDefaultSharedPreferences(context)
        sp.edit().putBoolean("sp_liquid_glass_enabled", isGlass).apply()
        // Only the experience changes: the user's own switch / slider / shape picks are kept.
        PetalLayoutState.update(context) { current -> current.copy(uiExperience = exp) }
    }

    AppearanceSubPageScaffold(
        title = "Glass & Blur",
        subtitle = "Liquid Glass surfaces and background blur",
        pageSeed = "appearance_glass",
        onBack = onBack,
        modifier = modifier,
    ) {
        // Tuning state is hoisted so the preview, sliders and reset share it.
                        // Real-time local state so sliding immediately updates on this screen and system-wide without lag
                        val sp = remember(context) { PreferenceManager.getDefaultSharedPreferences(context) }
                        var liveAlpha by remember { mutableFloatStateOf(liquidGlassAlpha) }
                        var liveSheen by remember { mutableFloatStateOf(liquidGlassSheen) }
                        var liveRefraction by remember { mutableFloatStateOf(liquidGlassRefraction) }
                        var liveRefractionWidth by remember { mutableFloatStateOf(liquidGlassRefractionWidth) }

                        LaunchedEffect(liquidGlassAlpha) { liveAlpha = liquidGlassAlpha }
                        LaunchedEffect(liquidGlassSheen) { liveSheen = liquidGlassSheen }
                        LaunchedEffect(liquidGlassRefraction) { liveRefraction = liquidGlassRefraction }
                        LaunchedEffect(liquidGlassRefractionWidth) { liveRefractionWidth = liquidGlassRefractionWidth }

                        val lensSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

                        var liveBlur by remember(sp) { mutableFloatStateOf(sp.getFloat("sp_liquid_glass_blur", -1f)) }

        PetalSettingsSection(
            title = "Liquid Glass",
            cardId = "appearance_liquid_glass",
            targetHighlightId = targetHighlightItemId
        ) {
                // Master Toggle
                com.petal.browser.ui.containment.PetalSettingsToggleRow(
                    title = "Liquid Glass UI",
                    subtitle = if (liquidGlassEnabled) "Active system-wide across containments, bottom bar & address bar" else "Enable liquid glass materials & specular effects",
                    icon = Icons.Rounded.BlurOn,
                    checked = liquidGlassEnabled,
                    position = if (liquidGlassEnabled) com.petal.browser.ui.containment.PetalGroupPosition.TOP else com.petal.browser.ui.containment.PetalGroupPosition.SINGLE,
                    onCheckedChange = { checked ->
                        if (checked) {
                            onSelectExperience(UiExperience.LIQUID_GLASS)
                        } else {
                            onSelectExperience(UiExperience.MATERIAL_EXPRESSIVE)
                        }
                    }
                )

            if (liquidGlassEnabled) {
                com.petal.browser.ui.containment.PetalHeroCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Live preview: authentic Liquid Glass AGSL over moving colour. Every slider below
                        // drives it frame by frame (the values are the unsaved live ones) with zero lag.
                        com.petal.browser.ui.glass.PetalGlassLab(
                            opacity = liveAlpha,
                            sheen = liveSheen,
                            refraction = liveRefraction,
                            refractionWidth = liveRefractionWidth,
                            fx = com.petal.browser.ui.glass.rememberGlassFx()
                        )

                        // Glass Tier Selector (Full / Balanced / Performance)
                        val currentTier = com.petal.browser.ui.glass.LocalGlassPrefs.current.tier
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val lockedBackend = com.petal.browser.ui.glass.GeckoGlassBackend.lockedTextureBackend
                        val pendingRestart = lockedBackend != null &&
                            com.petal.browser.ui.glass.GeckoGlassBackend.wantTextureFromSettings(context) != lockedBackend
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.petal.browser.R.string.glass_performance_tier),
                                style = PetalText.sectionHeader,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            com.petal.browser.ui.components.PetalChoiceButtonGroup(
                                options = com.petal.browser.ui.glass.GlassTier.entries.map { tier ->
                                    com.petal.browser.ui.components.PetalButtonGroupItem(tier.storageKey, tier.label)
                                },
                                selected = currentTier.storageKey,
                                onSelect = { selectedKey ->
                                    sp.edit().putString("sp_liquid_glass_tier", selectedKey).apply()
                                }
                            )
                            if (pendingRestart) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.petal.browser.R.string.glass_tier_restart_note),
                                    style = PetalText.listItemMeta,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                    }
                }
            }
        }

        if (liquidGlassEnabled) {
            PetalSettingsSection(title = "Tuning") {
                com.petal.browser.ui.components.EnhancedSliderItem(
                    value = liveAlpha,
                    title = "Opacity",
                    valueText = "${Math.round(liveAlpha * 100)}%",
                    valueRange = 0.10f..0.95f,
                    position = com.petal.browser.ui.containment.PetalGroupPosition.TOP,
                    onValueChange = {
                        liveAlpha = it
                        sp.edit().putFloat("sp_liquid_glass_alpha", it).apply()
                    },
                    onValueChangeFinished = { onLiquidGlassAlphaChange(liveAlpha) }
                )
                com.petal.browser.ui.components.EnhancedSliderItem(
                    value = if (liveBlur < 0f) 12f else liveBlur,
                    title = "Blur strength",
                    valueText = if (liveBlur < 0f) "Auto" else "${Math.round(liveBlur)} dp",
                    valueRange = 0f..32f,
                    position = com.petal.browser.ui.containment.PetalGroupPosition.MIDDLE,
                    onValueChange = {
                        liveBlur = it
                        sp.edit().putFloat("sp_liquid_glass_blur", it).apply()
                    }
                )
                com.petal.browser.ui.components.EnhancedSliderItem(
                    value = liveSheen,
                    title = "Specular sheen",
                    valueText = "${Math.round(liveSheen * 100)}%",
                    valueRange = 0f..1f,
                    position = com.petal.browser.ui.containment.PetalGroupPosition.MIDDLE,
                    onValueChange = {
                        liveSheen = it
                        sp.edit().putFloat("sp_liquid_glass_sheen", it).apply()
                    },
                    onValueChangeFinished = { onLiquidGlassSheenChange(liveSheen) }
                )
                com.petal.browser.ui.components.EnhancedSliderItem(
                    value = liveRefraction,
                    title = "Refraction strength",
                    valueText = if (lensSupported) "${Math.round(liveRefraction * 100)}%" else "Android 13+",
                    valueRange = 0f..2f,
                    position = com.petal.browser.ui.containment.PetalGroupPosition.MIDDLE,
                    enabled = lensSupported,
                    onValueChange = {
                        liveRefraction = it
                        sp.edit().putFloat("sp_liquid_glass_refraction", it).apply()
                    },
                    onValueChangeFinished = { onLiquidGlassRefractionChange(liveRefraction) }
                )
                com.petal.browser.ui.components.EnhancedSliderItem(
                    value = liveRefractionWidth,
                    title = "Refraction width",
                    valueText = if (lensSupported) "${Math.round(liveRefractionWidth * 100)}%" else "Android 13+",
                    valueRange = 0f..2f,
                    position = com.petal.browser.ui.containment.PetalGroupPosition.BOTTOM,
                    enabled = lensSupported,
                    onValueChange = {
                        liveRefractionWidth = it
                        sp.edit().putFloat("sp_liquid_glass_refraction_width", it).apply()
                    },
                    onValueChangeFinished = { onLiquidGlassRefractionWidthChange(liveRefractionWidth) }
                )
                        com.petal.browser.ui.kit.TextButton(
                            onClick = {
                                liveAlpha = 0.70f
                                liveSheen = 0.60f
                                liveRefraction = 1f
                                liveRefractionWidth = 1f
                                liveBlur = -1f
                                sp.edit()
                                    .remove("sp_liquid_glass_blur")
                                    .putFloat("sp_liquid_glass_alpha", 0.70f)
                                    .putFloat("sp_liquid_glass_sheen", 0.60f)
                                    .putFloat("sp_liquid_glass_refraction", 1f)
                                    .putFloat("sp_liquid_glass_refraction_width", 1f)
                                    .apply()
                                onLiquidGlassAlphaChange(0.70f)
                                onLiquidGlassSheenChange(0.60f)
                                onLiquidGlassRefractionChange(1f)
                                onLiquidGlassRefractionWidthChange(1f)
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) { Text("Reset glass tuning") }

                com.petal.browser.ui.glass.GlassEffectsSettings()
            }

            PetalSettingsSection(title = "Surfaces") {
                                com.petal.browser.ui.containment.PetalSettingsToggleRow(
                                    title = "Cards & Containments",
                                    subtitle = "Apply liquid glass material to cards, list groups & dialogs",
                                    icon = Icons.Rounded.Layers,
                                    checked = liquidGlassContainments,
                                    position = com.petal.browser.ui.containment.PetalGroupPosition.TOP,
                                    onCheckedChange = onLiquidGlassContainmentsChange
                                )
                                com.petal.browser.ui.containment.PetalSettingsToggleRow(
                                    title = "Bottom Navigation Bar",
                                    subtitle = "Translucent floating or persistent bottom navigation bar",
                                    icon = Icons.Rounded.SpaceBar,
                                    checked = liquidGlassBottomNav,
                                    position = com.petal.browser.ui.containment.PetalGroupPosition.MIDDLE,
                                    onCheckedChange = onLiquidGlassBottomNavChange
                                )
                                com.petal.browser.ui.containment.PetalSettingsToggleRow(
                                    title = "Address & Search Bar",
                                    subtitle = "Translucent address bar pill with specular edge glow",
                                    icon = Icons.Rounded.Search,
                                    checked = liquidGlassAddressBar,
                                    position = com.petal.browser.ui.containment.PetalGroupPosition.MIDDLE,
                                    onCheckedChange = onLiquidGlassAddressBarChange
                                )
                                // Toolbars/top bars read sp_liquid_glass_toolbars (default on); it had no toggle.
                                var toolbarGlass by remember(sp) {
                                    mutableStateOf(sp.getBoolean("sp_liquid_glass_toolbars", true))
                                }
                                com.petal.browser.ui.containment.PetalSettingsToggleRow(
                                    title = "Top Bars & Toolbars",
                                    subtitle = "Glass on collapsing top bars and custom tab toolbars",
                                    icon = Icons.Rounded.Layers,
                                    checked = toolbarGlass,
                                    position = com.petal.browser.ui.containment.PetalGroupPosition.MIDDLE,
                                    onCheckedChange = {
                                        toolbarGlass = it
                                        sp.edit().putBoolean("sp_liquid_glass_toolbars", it).apply()
                                    }
                                )
                                var progressiveBlur by remember(sp) {
                                    mutableStateOf(sp.getBoolean("sp_liquid_glass_progressive_blur", false))
                                }
                                com.petal.browser.ui.containment.PetalSettingsToggleRow(
                                    title = "Progressive Blur",
                                    subtitle = "Docked edge bars feather smoothly from sharp page to frosted glass (Android 13+)",
                                    icon = Icons.Rounded.BlurOn,
                                    checked = progressiveBlur,
                                    position = com.petal.browser.ui.containment.PetalGroupPosition.BOTTOM,
                                    onCheckedChange = {
                                        progressiveBlur = it
                                        sp.edit().putBoolean("sp_liquid_glass_progressive_blur", it).apply()
                                    }
                                )
            }
        }

        // Background blur behind menus, sheets and dialogs (works in M3E and Liquid Glass).
        com.petal.browser.ui.blur.PetalBlurSettingsSection(targetHighlightId = targetHighlightItemId)
    }
}
