/*
 * PetalAdBlockSettingsScreen.kt
 * Recreated Material 3 Expressive Shields & Content Protection Center.
 * Designed for extreme simplicity, clarity, and rock-solid privacy:
 *   1. Master Shield Hero Card & 1-tap protection switch.
 *   2. Clear Protection Modes: Standard (Recommended) vs Aggressive.
 *   3. 4 Everyday Protection Toggles (Ads, Cookie Banners, Annoyances, URL Tracking).
 *   4. Clean Site Exceptions (Whitelisted Domains) management.
 *   5. Local custom rules.
 */

package com.petal.browser.compose.settings.screens

import com.petal.browser.ui.theme.PetalText

import com.petal.browser.ui.components.PetalSpring

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import com.petal.browser.browser.PetalAdBlockEngine
import com.petal.browser.browser.PetalAdBlockMode
import com.petal.browser.browser.PetalFilterSubscriptionManager
import com.petal.browser.ui.components.ExpressiveHeader
import com.petal.browser.ui.components.IconSwitch
import com.petal.browser.ui.components.scrollMotionBlur
import com.petal.browser.ui.containment.*
import com.petal.browser.ui.kit.Button
import com.petal.browser.ui.kit.IconButton
import com.petal.browser.ui.kit.TextButton
import com.petal.browser.ui.kit.TextField
import com.petal.browser.ui.theme.ExpressiveButtonShape
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PetalAdBlockSettingsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sp = remember(context) { PreferenceManager.getDefaultSharedPreferences(context) }

    // Core States
    var activeMode by remember { mutableStateOf(PetalAdBlockEngine.getAdBlockMode(context)) }
    val isShieldEnabled = activeMode != PetalAdBlockMode.DISABLED

    var cookieDismissEnabled by remember {
        mutableStateOf(sp.getBoolean("sp_cookie_banner_auto_reject", sp.getBoolean("petal_builtin_consent_manager", true)))
    }
    // Filter List & Advanced State (brave_social subscription is the single source of truth)
    var subscriptions by remember { mutableStateOf(PetalFilterSubscriptionManager.getSubscriptions(context)) }
    val blockAnnoyances = subscriptions.firstOrNull { it.id == "brave_social" }?.isEnabled ?: false
    var stripTrackingParams by remember {
        mutableStateOf(sp.getBoolean("sp_strip_tracking_parameters", true))
    }

    // Whitelist State
    var showWhitelistDialog by remember { mutableStateOf(false) }
    var whitelistDomainInput by remember { mutableStateOf("") }
    var whitelistedDomains by remember { mutableStateOf(PetalAdBlockEngine.getWhitelistedDomains()) }

    // Custom Rules & Lists Dialogs
    var showCustomRulesDialog by remember { mutableStateOf(false) }
    var customRulesText by remember { mutableStateOf(PetalFilterSubscriptionManager.getCustomUserRules(context)) }

    val isGlass = isLiquidGlassEnabled("sp_liquid_glass_containments")
    val heroTitleColor = if (isGlass) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer
    val heroBodyColor = if (isGlass) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)


    // Dialog: Domain Whitelist

    if (showWhitelistDialog) {
        PetalMaterialAlertDialog(
            onDismissRequest = { showWhitelistDialog = false },
            title = { Text("Allowed Websites") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Websites added here will completely bypass ad blocking and tracking shields.",
                        style = PetalText.dialogBody,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextField(
                            value = whitelistDomainInput,
                            onValueChange = { whitelistDomainInput = it },
                            placeholder = { Text("example.com") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                val domain = whitelistDomainInput.trim()
                                if (domain.isNotBlank()) {
                                    PetalAdBlockEngine.addDomainToWhitelist(context, domain)
                                    whitelistedDomains = PetalAdBlockEngine.getWhitelistedDomains()
                                    whitelistDomainInput = ""
                                }
                            }
                        ) {
                            Text("Add")
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    if (whitelistedDomains.isEmpty()) {
                        Text(
                            "No websites currently whitelisted.",
                            style = PetalText.emptyState,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            whitelistedDomains.forEach { domain ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = domain,
                                        style = PetalText.listItemTitle,
                                        maxLines = 1, modifier = Modifier.basicMarquee()
                                    )
                                    IconButton(
                                        onClick = {
                                            PetalAdBlockEngine.removeDomainFromWhitelist(context, domain)
                                            whitelistedDomains = PetalAdBlockEngine.getWhitelistedDomains()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove website",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWhitelistDialog = false }) {
                    Text("Done")
                }
            }
        )
    }


    // Dialog: Custom User Rules

    if (showCustomRulesDialog) {
        PetalMaterialAlertDialog(
            onDismissRequest = { showCustomRulesDialog = false },
            title = { Text("Custom Filter Rules") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Write or paste custom EasyList/uBlock rules (one per line, e.g. ||doubleclick.net^ or @@||example.com^).",
                        style = PetalText.dialogBody,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextField(
                        value = customRulesText,
                        onValueChange = { customRulesText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        shape = RoundedCornerShape(12.dp),
                        placeholder = { Text("||example.com/ads/*\n@@||trusted-site.com^") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        PetalFilterSubscriptionManager.saveCustomUserRules(context, customRulesText)
                        showCustomRulesDialog = false
                    }
                ) {
                    Text("Save Rules")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomRulesDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }


    // Main UI Layout

    Box(modifier = modifier.fillMaxSize()) {
        com.petal.browser.ui.components.PetalGlassHeaderLayout(
            modifier = Modifier.fillMaxSize(),
            pageBackground = { com.petal.browser.ui.components.PetalPageBackground(pageKey = "petal_shields_center", modifier = Modifier.fillMaxSize()) },
            header = { headerModifier, headerBackdrop ->
                ExpressiveHeader(
                    modifier = headerModifier,
                    backdrop = headerBackdrop,
                    title = "Shields & Ad Blocking",
                    subtitle = "Fast, clean, tracker-free browsing",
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
                // 1. Hero Shield Status Card
                val totalBlocked = PetalAdBlockEngine.getTotalBlockedCount()
                val blockedLabel = if (totalBlocked == 1L) "1 ad or tracker blocked" else "$totalBlocked ads & trackers blocked"

                PetalHeroCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isShieldEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isShieldEnabled) Icons.Rounded.Shield else Icons.Rounded.ShieldMoon,
                                    contentDescription = null,
                                    tint = if (isShieldEnabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isShieldEnabled) "Prism Shield Active" else "Prism Shield Disabled",
                                style = PetalText.cardTitle,
                                color = heroTitleColor
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isShieldEnabled) blockedLabel else "Browsing without ad or tracker defense",
                                style = PetalText.cardBody,
                                color = heroBodyColor
                            )
                        }
                    }
                }

                // 2. Master Shield Switch
                PetalSettingsToggleRow(
                    position = PetalGroupPosition.SINGLE,
                    title = "Shield Protection",
                    subtitle = "Blocks ads, trackers, banners, and intrusive network requests",
                    icon = Icons.Rounded.Security,
                    checked = isShieldEnabled,
                    onCheckedChange = { on ->
                        activeMode = if (on) PetalAdBlockMode.STANDARD else PetalAdBlockMode.DISABLED
                        PetalAdBlockEngine.setAdBlockMode(context, activeMode)
                    }
                )

                // 3. Protection Mode Selector (When Shield is Active)
                AnimatedVisibility(
                    visible = isShieldEnabled,
                    enter = fadeIn(animationSpec = PetalSpring.calm()) + expandVertically(animationSpec = PetalSpring.calm()),
                    exit = fadeOut(animationSpec = PetalSpring.calm()) + shrinkVertically(animationSpec = PetalSpring.calm())
                ) {
                    PetalSettingsSection(
                        title = "Protection Level",
                        icon = Icons.Rounded.Tune
                    ) {
                        PetalGroupListRow(
                            position = PetalGroupPosition.TOP,
                            onClick = {
                                activeMode = PetalAdBlockMode.STANDARD
                                PetalAdBlockEngine.setAdBlockMode(context, activeMode)
                            },
                            leading = {
                                RadioButton(
                                    selected = activeMode == PetalAdBlockMode.STANDARD,
                                    onClick = {
                                        activeMode = PetalAdBlockMode.STANDARD
                                        PetalAdBlockEngine.setAdBlockMode(context, activeMode)
                                    }
                                )
                            },
                            content = {
                                Text(
                                    text = "Standard (Recommended)",
                                    style = PetalText.rowTitle
                                )
                                Text(
                                    text = "Blocks cross-site trackers, ads, and cookies while preserving first-party page features.",
                                    style = PetalText.rowSubtitle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )

                        PetalGroupListRow(
                            position = PetalGroupPosition.BOTTOM,
                            onClick = {
                                activeMode = PetalAdBlockMode.AGGRESSIVE
                                PetalAdBlockEngine.setAdBlockMode(context, activeMode)
                            },
                            leading = {
                                RadioButton(
                                    selected = activeMode == PetalAdBlockMode.AGGRESSIVE,
                                    onClick = {
                                        activeMode = PetalAdBlockMode.AGGRESSIVE
                                        PetalAdBlockEngine.setAdBlockMode(context, activeMode)
                                    }
                                )
                            },
                            content = {
                                Text(
                                    text = "Aggressive",
                                    style = PetalText.rowTitle
                                )
                                Text(
                                    text = "Strictly blocks all advertising scripts, first-party tracking, and telemetry pings.",
                                    style = PetalText.rowSubtitle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                }

                // 4. Key Protection Toggles (Simple & Transparent)
                PetalSettingsSection(
                    title = "Protection Features",
                    icon = Icons.Rounded.CheckCircleOutline
                ) {
                    // Cookie & GDPR Popups
                    PetalSettingsToggleRow(
                        position = PetalGroupPosition.TOP,
                        title = "Auto-Dismiss Cookie Popups",
                        subtitle = "Automatically rejects non-essential tracking and closes GDPR consent modals",
                        icon = Icons.Rounded.Cookie,
                        checked = cookieDismissEnabled,
                        onCheckedChange = { on ->
                            cookieDismissEnabled = on
                            sp.edit()
                                .putBoolean("sp_cookie_banner_auto_reject", on)
                                .putBoolean("petal_builtin_consent_manager", on)
                                .apply()
                            try {
                                com.petal.browser.engine.gecko.PetalGeckoRuntime.syncPreferences(sp)
                            } catch (_: Throwable) {}
                        }
                    )

                    // Page Clutter & Annoyances
                    PetalSettingsToggleRow(
                        position = PetalGroupPosition.MIDDLE,
                        title = "Block Clutter & Annoyances",
                        subtitle = "Hides newsletter popups, floating chat widgets, and social media prompts",
                        icon = Icons.Rounded.NotificationsOff,
                        checked = blockAnnoyances,
                        onCheckedChange = { on ->
                            PetalFilterSubscriptionManager.toggleSubscription(context, "brave_social", on)
                            subscriptions = PetalFilterSubscriptionManager.getSubscriptions(context)
                            PetalFilterSubscriptionManager.reloadActiveRules(context)
                        }
                    )

                    // Strip URL Tracking
                    PetalSettingsToggleRow(
                        position = PetalGroupPosition.BOTTOM,
                        title = "Strip Tracking Parameters",
                        subtitle = "Removes tracking query tokens (utm_*, fbclid, gclid) from opened URLs",
                        icon = Icons.Rounded.LinkOff,
                        checked = stripTrackingParams,
                        onCheckedChange = { on ->
                            stripTrackingParams = on
                            sp.edit().putBoolean("sp_strip_tracking_parameters", on).apply()
                        }
                    )
                }

                // 5. Site Exceptions (Whitelist)
                PetalSettingsSection(
                    title = "Exceptions",
                    icon = Icons.Rounded.Rule
                ) {
                    PetalGroupNavigationRow(
                        title = "Allowed Websites (${whitelistedDomains.size})",
                        subtitle = if (whitelistedDomains.isEmpty()) "No websites currently bypass shields" else "Websites permitted to run ads and trackers",
                        position = PetalGroupPosition.SINGLE,
                        onClick = { showWhitelistDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null) }
                    )
                }

                // 6. Local Custom Rules
                PetalSettingsSection(
                    title = "Custom Rules",
                    icon = Icons.Rounded.EditNote
                ) {
                    PetalGroupNavigationRow(
                        title = "Custom User Rules",
                        subtitle = "Add custom URL blocking or exception rules",
                        position = PetalGroupPosition.SINGLE,
                        onClick = { showCustomRulesDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) }
                    )
                }

                Spacer(Modifier.navigationBarsPadding().height(16.dp))
            }
        }
    }
}
