package com.petal.browser.ui.components

import com.petal.browser.ui.theme.ExpressiveButtonShape
import android.content.Context
import android.os.Environment
import android.webkit.URLUtil
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import com.petal.browser.ui.kit.Button
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import com.petal.browser.ui.theme.PetalText
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.petal.browser.ui.theme.PetalExpressiveTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.petal.browser.ui.glass.LocalPetalGlassSource
import com.petal.browser.ui.containment.liquidGlassChrome
import java.io.File
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.petal.browser.R

/**
 * NOTE: This is intentionally a *plain* composable (Surface/Column), not a
 * Compose `AlertDialog`/`Dialog`. This content is hosted inside a real
 * platform `AlertDialog` (see [PetalDownloadDialogBridge.showDownloadConfirmation]).
 * Compose's `AlertDialog` internally opens its own separate Android window,
 * so nesting it inside another platform dialog created two stacked windows:
 * tapping "Download"/"Cancel" only dismissed the outer (invisible) wrapper
 * while the actual visible inner window stayed on screen, appearing frozen.
 * Keeping this as flat content that shares the single outer dialog's window
 * ensures dismiss() from the bridge actually closes what the user sees.
 */
@Composable
fun PetalDownloadConfirmationDialog(
    fileName: String,
    fileSizeFormatted: String,
    isDuplicate: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isGlass = com.petal.browser.ui.containment.isLiquidGlassEnabled("sp_liquid_glass_containments")
    val context = androidx.compose.ui.platform.LocalContext.current
    val sheen = com.petal.browser.ui.glass.rememberGlassSheen(isGlass)
    val dialogShape = MaterialTheme.shapes.extraLarge

    com.petal.browser.ui.glass.PetalGlassContainer(
        modifier = Modifier.fillMaxWidth(),
        enabled = isGlass,
        live = true
    ) {
        Surface(
            shape = dialogShape,
            color = if (isGlass) com.petal.browser.ui.containment.petalGroupSurfaceColor() else MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = if (isGlass) 0.dp else 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassChrome(shape = dialogShape, enabled = isGlass, sheenIntensity = sheen),
            border = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isDuplicate) "Download File Again?" else "Download File?",
                style = PetalText.dialogTitle
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Do you want to download this file?",
                style = PetalText.dialogBody
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isGlass) 0.55f else 1f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatMiddleEllipsisFileName(fileName),
                            style = PetalText.listItemTitle,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (fileSizeFormatted.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = fileSizeFormatted,
                                style = PetalText.listItemMeta
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            val downloadLabel = if (isDuplicate) "Download Again" else "Download"

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ui_cancel),
                        style = PetalText.button
                    )
                }

                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 50.dp, bottomEnd = 50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = downloadLabel,
                        style = PetalText.button
                    )
                }
            }
        }
    }
    }
}

object PetalDownloadDialogBridge {

    @JvmStatic
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }

    @JvmStatic
    fun isFileExistsInDownloads(fileName: String): Boolean {
        return try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, fileName)
            file.exists()
        } catch (e: Exception) {
            false
        }
    }

    @JvmStatic
    @JvmOverloads
    fun showDownloadConfirmation(
        context: Context,
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        onCancel: () -> Unit = {},
        onConfirmDownload: (String) -> Unit
    ) {
        val guessedFileName = com.petal.browser.unit.PetalAndroidUtils.resolveFileName(url, contentDisposition, mimeType)
        val formattedSize = formatFileSize(contentLength)
        val isDuplicate = isFileExistsInDownloads(guessedFileName)

        var currContext = context
        while (currContext is android.content.ContextWrapper) {
            if (currContext is androidx.activity.ComponentActivity) break
            currContext = currContext.baseContext
        }
        val activity = currContext as? androidx.activity.ComponentActivity
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onCancel()
            return
        }

        val showConfirmationDialogAction = {
            activity.runOnUiThread {
                var settled = false
                fun finishCancel() {
                    if (!settled) {
                        settled = true
                        onCancel()
                    }
                }
                fun finishConfirm(action: () -> Unit) {
                    if (!settled) {
                        settled = true
                        action()
                    }
                }
                try {
                    lateinit var dialog: androidx.appcompat.app.AlertDialog

                    val sp = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity)
                    val styleName = sp.getString("sp_color_style", "TONAL_SPOT") ?: "TONAL_SPOT"
                    val paletteId = sp.getString("sp_palette_id", com.petal.browser.ui.theme.defaultPaletteId) ?: com.petal.browser.ui.theme.defaultPaletteId
                    val dynamicColor = sp.getBoolean("useDynamicColor", com.petal.browser.ui.theme.isDynamicColorSupported)
                    val isAmoled = sp.getBoolean("sp_amoled", false)

                    val colorStyle = try { com.petal.browser.ui.theme.ColorStyle.valueOf(styleName) } catch (e: Exception) { com.petal.browser.ui.theme.ColorStyle.TONAL_SPOT }

                    val composeView = ComposeView(activity).apply {
                        setViewTreeLifecycleOwner(activity)
                        setViewTreeViewModelStoreOwner(activity)
                        setViewTreeSavedStateRegistryOwner(activity)
                        setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                        setContent {
                            val hostSource = activity.findViewById<android.view.View>(com.petal.browser.R.id.main)
                                ?: activity.findViewById(android.R.id.content)
                            val fontState = com.petal.browser.ui.theme.rememberFontState()
                            CompositionLocalProvider(LocalPetalGlassSource provides hostSource) {
                                PetalExpressiveTheme(
                                    dynamicColor = dynamicColor,
                                    useAmoled = isAmoled,
                                    fontState = fontState,
                                    colorStyle = colorStyle,
                                    paletteId = paletteId
                                ) {
                                    PetalDownloadConfirmationDialog(
                                        fileName = guessedFileName,
                                        fileSizeFormatted = formattedSize,
                                        isDuplicate = isDuplicate,
                                        onConfirm = {
                                            finishConfirm {
                                                if (dialog.isShowing) dialog.dismiss()
                                                onConfirmDownload(guessedFileName)
                                            }
                                        },
                                        onDismiss = {
                                            if (dialog.isShowing) dialog.dismiss()
                                            finishCancel()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    dialog = com.petal.browser.ui.components.PetalAlertDialogBuilder(activity)
                        .setView(composeView)
                        .setCancelable(true)
                        .setOnCancelListener { finishCancel() }
                        .setOnDismissListener { finishCancel() }
                        .create()

                    dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                    dialog.show()
                    com.petal.browser.unit.PetalAndroidUtils.setupDialog(activity, dialog)
                } catch (e: Exception) {
                    android.util.Log.w("PetalDownloadDialog", "Failed to show confirmation dialog: ${e.message}", e)
                    finishCancel()
                }
            }
        }

        showConfirmationDialogAction()
    }

    /**
     * Same confirmation UI as [showDownloadConfirmation], for downloads where the bytes have
     * already been fetched (blob: URLs) and the filename/size are already known - so no
     * URL/mimeType guessing is done here, and [onConfirmDownload] takes no filename argument.
     */
    @JvmStatic
    fun showBlobDownloadConfirmation(
        context: Context,
        fileName: String,
        byteSize: Long,
        onConfirmDownload: () -> Unit,
        onDismiss: () -> Unit
    ) {
        val formattedSize = formatFileSize(byteSize)
        val isDuplicate = isFileExistsInDownloads(fileName)

        var currContext = context
        while (currContext is android.content.ContextWrapper) {
            if (currContext is androidx.activity.ComponentActivity) break
            currContext = currContext.baseContext
        }
        val activity = currContext as? androidx.activity.ComponentActivity
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onDismiss()
            return
        }

        activity.runOnUiThread {
            var settled = false
            fun finishConfirm() {
                if (!settled) {
                    settled = true
                    onConfirmDownload()
                }
            }
            fun finishDismiss() {
                if (!settled) {
                    settled = true
                    onDismiss()
                }
            }
            try {
                lateinit var dialog: androidx.appcompat.app.AlertDialog

                val sp = androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity)
                val styleName = sp.getString("sp_color_style", "TONAL_SPOT") ?: "TONAL_SPOT"
                val paletteId = sp.getString("sp_palette_id", com.petal.browser.ui.theme.defaultPaletteId) ?: com.petal.browser.ui.theme.defaultPaletteId
                val dynamicColor = sp.getBoolean("useDynamicColor", com.petal.browser.ui.theme.isDynamicColorSupported)
                val isAmoled = sp.getBoolean("sp_amoled", false)

                val colorStyle = try { com.petal.browser.ui.theme.ColorStyle.valueOf(styleName) } catch (e: Exception) { com.petal.browser.ui.theme.ColorStyle.TONAL_SPOT }

                val composeView = ComposeView(activity).apply {
                    setViewTreeLifecycleOwner(activity)
                    setViewTreeViewModelStoreOwner(activity)
                    setViewTreeSavedStateRegistryOwner(activity)
                    setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        val fontState = com.petal.browser.ui.theme.rememberFontState()
                        PetalExpressiveTheme(
                            dynamicColor = dynamicColor,
                            useAmoled = isAmoled,
                            fontState = fontState,
                            colorStyle = colorStyle,
                            paletteId = paletteId
                        ) {
                            PetalDownloadConfirmationDialog(
                                fileName = fileName,
                                fileSizeFormatted = formattedSize,
                                isDuplicate = isDuplicate,
                                onConfirm = {
                                    if (dialog.isShowing) dialog.dismiss()
                                    finishConfirm()
                                },
                                onDismiss = {
                                    if (dialog.isShowing) dialog.dismiss()
                                    finishDismiss()
                                }
                            )
                        }
                    }
                }

                dialog = com.petal.browser.ui.components.PetalAlertDialogBuilder(activity)
                    .setView(composeView)
                    .setCancelable(true)
                    .setOnCancelListener { finishDismiss() }
                    .setOnDismissListener { finishDismiss() }
                    .create()

                dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                dialog.show()
                com.petal.browser.unit.PetalAndroidUtils.setupDialog(activity, dialog)
            } catch (e: Exception) {
                android.util.Log.w("PetalDownloadDialog", "Failed to show blob confirmation dialog: ${e.message}", e)
                finishDismiss()
            }
        }
    }
}
