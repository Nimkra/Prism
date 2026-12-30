package com.petal.browser.feedback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.petal.browser.BuildConfig
import com.petal.browser.R

object PetalFeedbackManager {

    private const val SUPPORT_EMAIL = "hereyourchampion@gmail.com"
    private const val GITHUB_ISSUES_URL = "https://github.com/shreyagarwal72/petal/issues/new?title="

    @JvmStatic
    fun buildDiagnosticFeedbackBody(
        verName: String,
        verCode: Int,
        userComment: String,
        buildType: String = BuildConfig.BUILD_TYPE,
        osRelease: String = Build.VERSION.RELEASE ?: "unknown",
        sdkInt: Int = Build.VERSION.SDK_INT,
        manufacturer: String = Build.MANUFACTURER ?: "",
        model: String = Build.MODEL ?: ""
    ): String = """
        Hi,

        ${userComment.trim().ifEmpty { "[Please describe your feedback or issue here]" }}

        ────────────────────────────────────────
        Diagnostic Info:
        App Version: $verName ($verCode)
        Build Type: $buildType
        Web Engine: Mozilla GeckoView 161.0 Beta
        Android OS: $osRelease (API $sdkInt)
        Device: ${"$manufacturer $model".trim()}
        ────────────────────────────────────────
    """.trimIndent()

    @JvmStatic
    fun sendFeedbackReport(context: Context) {
        val packageInfo = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val verName = packageInfo?.versionName ?: "4.9"
        @Suppress("DEPRECATION")
        val verCode = packageInfo?.versionCode ?: 490
        val subject = "Prism Browser Feedback [v$verName]"
        val body = buildDiagnosticFeedbackBody(verName, verCode, "")
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$SUPPORT_EMAIL")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(
                Intent.createChooser(emailIntent, context.getString(R.string.about_feedback_bug_report))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            val issueUrl = GITHUB_ISSUES_URL + Uri.encode(subject) + "&body=" + Uri.encode(body)
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(issueUrl))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {}
        }
    }
}
