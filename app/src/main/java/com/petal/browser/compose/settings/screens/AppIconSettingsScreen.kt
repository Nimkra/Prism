package com.petal.browser.compose.settings.screens

import com.petal.browser.ui.theme.PetalText

import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.LayerDrawable
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import com.petal.browser.ui.kit.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.petal.browser.ui.kit.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petal.browser.R
import com.petal.browser.compose.settings.viewmodel.AppearanceSettingsViewModel
import com.petal.browser.compose.splash.PetalSplashScreen
import com.petal.browser.compose.splash.PetalSplashState
import com.petal.browser.ui.components.ExpressiveHeader
import com.petal.browser.ui.components.scrollMotionBlur
import com.petal.browser.ui.containment.PetalBadgeVariant
import com.petal.browser.ui.containment.PetalGroup
import com.petal.browser.ui.containment.PetalGroupIconBadge
import com.petal.browser.ui.containment.PetalGroupListRow
import com.petal.browser.ui.containment.PetalGroupPosition
import com.petal.browser.ui.containment.PetalSettingsSection
import com.petal.browser.ui.containment.PetalSettingsToggleRow
import com.petal.browser.ui.layout.LiquidRippleEffect

/**
 * Settings > Launch & Ripple.
 *
 * Configures startup launch style (`intro` / `quantum`) and manages the launch ripple.
 */
@Composable
fun AppIconSettingsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    targetHighlightItemId: String? = null,
    viewModel: AppearanceSettingsViewModel = hiltViewModel()
) {
    val hostView = LocalView.current
    val launchStyle by viewModel.launchStyle.collectAsStateWithLifecycle()
    val launchRippleEnabled by viewModel.launchRippleEnabled.collectAsStateWithLifecycle()
    var showIntro by remember { mutableStateOf(false) }
    var showQuantumPreview by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        com.petal.browser.ui.components.PetalGlassHeaderLayout(
            modifier = Modifier.fillMaxSize(),
            pageBackground = { com.petal.browser.ui.components.PetalPageBackground(pageKey = "app_icon_settings", modifier = Modifier.fillMaxSize()) },
            header = { headerModifier, headerBackdrop ->
                ExpressiveHeader(
                    modifier = headerModifier,
                    backdrop = headerBackdrop,
                    title = stringResource(R.string.app_icon_title),
                    subtitle = stringResource(R.string.app_icon_subtitle),
                    onBack = onNavigateBack
                )
            }
        ) { topInset ->

            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxSize()
                    .scrollMotionBlur(scrollState)
                    .verticalScroll(scrollState, flingBehavior = com.petal.browser.ui.theme.layout.petalFlingBehavior())
                    .padding(start = 16.dp, end = 16.dp, top = topInset + 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PetalSettingsSection(
                    title = "Launch style",
                    icon = Icons.Rounded.AutoAwesome,
                    cardId = "app_icon_intro",
                    highlightIds = listOf("app_icon_launch_style", "app_icon_quantum", "app_icon_ripple"),
                    targetHighlightId = targetHighlightItemId
                ) {
                    val styleOptions = listOf(
                        Triple(
                            PetalSplashState.STYLE_INTRO,
                            "App Intro",
                            "Standard Android launch splash with the Petal icon"
                        ),
                        Triple(
                            PetalSplashState.STYLE_QUANTUM,
                            "Quantum Web Animation",
                            "Procedural stream of web icons fading in from the system splash"
                        )
                    )
                    PetalGroup(rowCount = styleOptions.size) { index, position ->
                        val (styleKey, title, subtitle) = styleOptions[index]
                        val isSelected = launchStyle == styleKey
                        PetalGroupListRow(
                            position = position,
                            selected = isSelected,
                            onClick = { viewModel.setLaunchStyle(styleKey) },
                            leading = {
                                PetalGroupIconBadge(
                                    icon = if (styleKey == PetalSplashState.STYLE_INTRO) Icons.Rounded.Spa else Icons.Rounded.AutoAwesome,
                                    variant = if (isSelected) PetalBadgeVariant.PRIMARY else PetalBadgeVariant.SURFACE_TONAL
                                )
                            },
                            content = {
                                Text(
                                    text = title,
                                    style = PetalText.rowTitle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = PetalText.rowSubtitle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                FilledTonalButton(
                                    onClick = {
                                        if (styleKey == PetalSplashState.STYLE_INTRO) {
                                            showIntro = true
                                        } else {
                                            showQuantumPreview = true
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Preview")
                                }
                            },
                            trailing = {
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        )
                    }

                    Text(
                        text = stringResource(R.string.app_icon_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )

                    PetalSettingsToggleRow(
                        title = stringResource(R.string.ui_app_launch_ripple_effect),
                        subtitle = stringResource(R.string.ui_display_fluid_liquid_displacement_ripp),
                        icon = Icons.Rounded.WaterDrop,
                        checked = launchRippleEnabled,
                        position = PetalGroupPosition.SINGLE,
                        onCheckedChange = viewModel::setLaunchRippleEnabled
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = { LiquidRippleEffect.trigger(hostView, force = true) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Preview Ripple")
                        }
                    }
                }
            }
        }
    }

    if (showIntro) {
        IntroPreviewDialog(onDismiss = { showIntro = false })
    }

    if (showQuantumPreview) {
        Dialog(
            onDismissRequest = { showQuantumPreview = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                PetalSplashScreen(
                    onSplashComplete = { showQuantumPreview = false },
                    durationMs = 2200L,
                    markSessionShown = false
                )
            }
        }
    }
}

@Composable
private fun IntroPreviewDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = colorResource(R.color.petal_splash_bg)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DrawableImage(
                    res = R.mipmap.ic_launcher,
                    modifier = Modifier.size(220.dp),
                    flattenAdaptive = true
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = PetalText.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.app_icon_intro_done)) }
                }
            }
        }
    }
}

/**
 * Draws an adaptive icon's background and foreground layers unmasked for the launch preview.
 */
@Composable
private fun DrawableImage(
    @DrawableRes res: Int,
    modifier: Modifier = Modifier,
    flattenAdaptive: Boolean = false
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_XY
                var d = ContextCompat.getDrawable(ctx, res)?.mutate()
                if (flattenAdaptive && d is AdaptiveIconDrawable) {
                    d = LayerDrawable(arrayOf(d.background, d.foreground))
                }
                setImageDrawable(d)
            }
        }
    )
}
