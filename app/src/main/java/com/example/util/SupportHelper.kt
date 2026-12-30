package com.example.util

import com.example.ui.i18n.AppStrings
import java.net.URLEncoder

enum class SupportCategory {
    FEATURE_CUSTOMIZATION,
    NEW_FEATURE_SUGGESTION,
    TECHNICAL_ISSUE,
    GENERAL_QUERY,
    OTHER_ASSISTANCE
}

data class SupportRequestDraft(
    val category: SupportCategory,
    val message: String = "",
    val featureName: String = "",
    val currentBehavior: String = "",
    val expectedBehavior: String = "",
    val reason: String = ""
)

object SupportHelper {
    const val WHATSAPP_DISPLAY = "+91 99343 09053"
    const val WHATSAPP_E164 = "919934309053"
    const val WHATSAPP_BASE_URL = "https://wa.me/919934309053"
    const val PHONE_DISPLAY = "7903603102"
    const val PHONE_TEL_URL = "tel:7903603102"
    const val SUPPORT_EMAIL = "support@whishpertales.store"
    const val SUPPORT_EMAIL_MAILTO_URL = "mailto:$SUPPORT_EMAIL"

    fun categoryTitle(category: SupportCategory, strings: AppStrings): String {
        val s = strings.support
        return when (category) {
            SupportCategory.FEATURE_CUSTOMIZATION -> s.categoryFeatureCustom
            SupportCategory.NEW_FEATURE_SUGGESTION -> s.categorySuggestion
            SupportCategory.TECHNICAL_ISSUE -> s.categoryTechIssue
            SupportCategory.GENERAL_QUERY -> s.categoryGeneral
            SupportCategory.OTHER_ASSISTANCE -> s.categoryOther
        }
    }

    fun categoryDescription(category: SupportCategory, strings: AppStrings): String {
        val s = strings.support
        return when (category) {
            SupportCategory.FEATURE_CUSTOMIZATION -> s.categoryFeatureCustomDesc
            SupportCategory.NEW_FEATURE_SUGGESTION -> s.categorySuggestionDesc
            SupportCategory.TECHNICAL_ISSUE -> s.categoryTechIssueDesc
            SupportCategory.GENERAL_QUERY -> s.categoryGeneralDesc
            SupportCategory.OTHER_ASSISTANCE -> s.categoryOtherDesc
        }
    }

    fun buildWhatsAppMessage(
        draft: SupportRequestDraft,
        strings: AppStrings,
        appVersion: String
    ): String {
        val s = strings.support
        val lines = mutableListOf<String>()

        lines.add(s.greeting)
        lines.add("")
        lines.add("${s.requestTypePrefix}: ${categoryTitle(draft.category, strings)}")

        if (draft.category == SupportCategory.FEATURE_CUSTOMIZATION) {
            if (draft.featureName.isNotBlank()) {
                lines.add("${s.featurePrefix}: ${draft.featureName.trim()}")
            }
            if (draft.currentBehavior.isNotBlank()) {
                lines.add("${s.currentBehaviorPrefix}: ${draft.currentBehavior.trim()}")
            }
            if (draft.expectedBehavior.isNotBlank()) {
                lines.add("${s.expectedBehaviorPrefix}: ${draft.expectedBehavior.trim()}")
            }
            if (draft.reason.isNotBlank()) {
                lines.add("${s.reasonPrefix}: ${draft.reason.trim()}")
            }
        }

        if (draft.message.isNotBlank()) {
            lines.add("${s.messagePrefix}: ${draft.message.trim()}")
        }

        if (appVersion.isNotBlank()) {
            lines.add("")
            lines.add("${s.versionPrefix}: ${appVersion.trim()}")
        }

        lines.add("")
        lines.add(s.closing)

        return lines.joinToString(separator = "\n")
    }

    fun buildWhatsAppUrl(
        draft: SupportRequestDraft,
        strings: AppStrings,
        appVersion: String
    ): String {
        val message = buildWhatsAppMessage(draft, strings, appVersion)
        val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
        return "$WHATSAPP_BASE_URL?text=$encoded"
    }

    fun buildTelUrl(): String = PHONE_TEL_URL

    fun buildEmailUrl(
        subject: String = "",
        body: String = ""
    ): String {
        val params = mutableListOf<String>()
        if (subject.isNotBlank()) {
            val encodedSubject = URLEncoder.encode(subject.trim(), "UTF-8").replace("+", "%20")
            params.add("subject=$encodedSubject")
        }
        if (body.isNotBlank()) {
            val encodedBody = URLEncoder.encode(body.trim(), "UTF-8").replace("+", "%20")
            params.add("body=$encodedBody")
        }
        return if (params.isEmpty()) {
            SUPPORT_EMAIL_MAILTO_URL
        } else {
            "$SUPPORT_EMAIL_MAILTO_URL?${params.joinToString("&")}"
        }
    }
}
