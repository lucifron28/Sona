package com.example.sona

import android.content.Intent
import android.net.Uri

internal data class ParsedMainIntent(
    val sharedUrl: String? = null,
    val openedAudioUriString: String? = null,
)

internal object MainIntentParser {
    private val SHARED_URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val ALLOWED_VIEW_SCHEMES = setOf("content", "file")

    fun parse(
        action: String?,
        sharedText: String? = null,
        dataUriString: String? = null,
        mimeType: String? = null,
    ): ParsedMainIntent = ParsedMainIntent(
        sharedUrl = parseSharedUrl(action = action, sharedText = sharedText),
        openedAudioUriString = parseOpenedAudioUriString(
            action = action,
            dataUriString = dataUriString,
            mimeType = mimeType,
        ),
    )

    fun parseSharedUrl(
        action: String?,
        sharedText: String?,
    ): String? {
        if (action != Intent.ACTION_SEND) return null
        val candidate = SHARED_URL_REGEX.find(sharedText.orEmpty())
            ?.value
            ?.trimEnd('.', ',', ')', ']')
            ?: return null
        val scheme = candidate.substringBefore(':', missingDelimiterValue = "").lowercase()
        return candidate.takeIf { scheme == "http" || scheme == "https" }
    }

    fun parseOpenedAudioUriString(
        action: String?,
        dataUriString: String?,
        mimeType: String? = null,
    ): String? {
        if (action != Intent.ACTION_VIEW) return null
        val candidate = dataUriString?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!isSupportedAudioMimeType(mimeType)) return null

        val colonIndex = candidate.indexOf(':')
        if (colonIndex <= 0) return null

        val scheme = candidate.substring(0, colonIndex).lowercase()
        if (scheme !in ALLOWED_VIEW_SCHEMES) return null

        val schemeSpecificPart = candidate
            .substring(colonIndex + 1)
            .removePrefix("//")
            .removePrefix("/")
        if (schemeSpecificPart.isBlank()) return null

        return candidate
    }

    private fun isSupportedAudioMimeType(mimeType: String?): Boolean {
        val baseMimeType = mimeType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
            ?: return true
        return baseMimeType.startsWith("audio/") || baseMimeType == "application/ogg"
    }
}

internal fun Intent.parseSharedUrl(): String? =
    MainIntentParser.parseSharedUrl(
        action = action,
        sharedText = getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
    )

internal fun Intent.parseOpenedAudioUri(): Uri? {
    val dataUri = data ?: return null
    val validUriString = MainIntentParser.parseOpenedAudioUriString(
        action = action,
        dataUriString = dataUri.toString(),
        mimeType = type,
    ) ?: return null
    return if (validUriString == dataUri.toString()) dataUri else Uri.parse(validUriString)
}
