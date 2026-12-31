package com.petal.browser.compose.settings.screens
import com.petal.browser.ui.theme.PetalText

import com.petal.browser.ui.containment.PetalSettingsSection

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import com.petal.browser.ui.kit.TextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petal.browser.compose.settings.viewmodel.SearchHomeSettingsViewModel
import com.petal.browser.ui.components.ExpressiveHeader
import com.petal.browser.ui.components.ScrollFadeRow
import androidx.compose.ui.res.stringResource
import com.petal.browser.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchHomeSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAddressBarSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    targetHighlightItemId: String? = null,
    viewModel: SearchHomeSettingsViewModel = hiltViewModel()
) {
    val homepageType by viewModel.homepageType.collectAsStateWithLifecycle()
    val customHomepageUrl by viewModel.customHomepageUrl.collectAsStateWithLifecycle()

    SearchHomeSettingsScreenContent(
        homepageType = homepageType,
        customHomepageUrl = customHomepageUrl,
        onHomepageTypeChange = viewModel::setHomepageType,
        onCustomHomepageUrlChange = viewModel::setCustomHomepageUrl,
        onNavigateBack = onNavigateBack,
        onNavigateToAddressBarSettings = onNavigateToAddressBarSettings,
        targetHighlightItemId = targetHighlightItemId,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchHomeSettingsScreenContent(
    homepageType: String,
    customHomepageUrl: String,
    onHomepageTypeChange: (String) -> Unit,
    onCustomHomepageUrlChange: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToAddressBarSettings: () -> Unit = {},
    targetHighlightItemId: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Box(modifier = modifier.fillMaxSize()) {
        com.petal.browser.ui.components.PetalGlassHeaderLayout(
            modifier = Modifier.fillMaxSize(),
            pageBackground = { com.petal.browser.ui.components.PetalPageBackground(pageKey = "search_home_settings", modifier = Modifier.fillMaxSize()) },
            header = { headerModifier, headerBackdrop ->
                ExpressiveHeader(
                    modifier = headerModifier,
                    backdrop = headerBackdrop,
                    title = "Search & Home",
                    subtitle = "DuckDuckGo search and custom homepage",
                    onBack = onNavigateBack
                )
            }
        ) { topInset ->

            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, top = topInset + 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Homepage Configuration Card
                PetalSettingsSection(
                    title = stringResource(R.string.ui_custom_homepage),
                    iconRes = com.petal.browser.R.drawable.home_filled,
                    cardId = "search_homepage",
                    highlightIds = listOf("search_homepage_type", "search_custom_homepage_url"),
                    targetHighlightId = targetHighlightItemId
                ) {
                    Text(
                        stringResource(R.string.ui_custom_homepage),
                        style = PetalText.sectionHeader,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    com.petal.browser.ui.components.PetalChoiceButtonGroup(
                        options = listOf(
                            com.petal.browser.ui.components.PetalButtonGroupItem(
                                value = "0",
                                label = stringResource(R.string.ui_petal_start_page)
                            ),
                            com.petal.browser.ui.components.PetalButtonGroupItem(
                                value = "1",
                                label = stringResource(R.string.ui_custom_url)
                            ),
                        ),
                        selected = homepageType,
                        onSelect = onHomepageTypeChange,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (homepageType == "1") {
                        TextField(
                            value = customHomepageUrl,
                            onValueChange = onCustomHomepageUrlChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.ui_enter_homepage_url)) },
                            placeholder = { Text("https://duckduckgo.com") },
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Done
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
