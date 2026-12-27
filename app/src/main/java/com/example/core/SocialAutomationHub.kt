package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

enum class SocialPlatform(
    val displayName: String,
    val packageName: String,
    val fallbackUrl: String
) {
    INSTAGRAM("Instagram", "com.instagram.android", "https://www.instagram.com/"),
    YOUTUBE("YouTube", "com.google.android.youtube", "https://www.youtube.com/"),
    FACEBOOK("Facebook", "com.facebook.katana", "https://www.facebook.com/"),
    WHATSAPP("WhatsApp", "com.whatsapp", "https://web.whatsapp.com/")
}

sealed interface ContactSendCheck {
    data class ExactSaved(val contact: ContactMatch) : ContactSendCheck
    data class Ambiguous(val query: String, val matches: List<ContactMatch>) : ContactSendCheck
    data class UnknownOrUnsaved(val query: String, val looksLikePhone: Boolean) : ContactSendCheck
}

object SocialAutomationHub {

    /**
     * Verifies a WhatsApp/SMS recipient against real device contacts before opening any compose intent.
     * Prevents accidentally messaging the wrong person or an unverified unknown number.
     */
    fun verifyRecipient(context: Context, recipientQuery: String): ContactSendCheck {
        val cleaned = recipientQuery.trim()
        if (cleaned.isEmpty()) {
            return ContactSendCheck.UnknownOrUnsaved("", looksLikePhone = false)
        }
        val digitsOnly = cleaned.filter { it.isDigit() || it == '+' }
        val looksLikePhone = digitsOnly.count { it.isDigit() } >= 7

        val matches = if (looksLikePhone) {
            val lookup = ContactSafetyResolver.lookupByNumber(context, digitsOnly)
            if (lookup.isSaved) listOf(lookup) else emptyList()
        } else {
            ContactSafetyResolver.findMatchesByName(context, cleaned)
        }

        return when {
            matches.size == 1 -> ContactSendCheck.ExactSaved(matches.first())
            matches.size > 1 -> ContactSendCheck.Ambiguous(cleaned, matches)
            else -> ContactSendCheck.UnknownOrUnsaved(cleaned, looksLikePhone = looksLikePhone)
        }
    }

    /**
     * Opens WhatsApp directly to a verified contact number with pre-filled message text.
     */
    fun openVerifiedWhatsAppMessage(context: Context, phoneNumber: String, message: String): Boolean {
        val digits = phoneNumber.filter { it.isDigit() }
        if (digits.length < 7) return false
        val encoded = runCatching { URLEncoder.encode(message, "UTF-8") }.getOrDefault(message)
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encoded")
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(SocialPlatform.WHATSAPP.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.recoverCatching {
            val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }

    /**
     * Opens default SMS app with a pre-filled draft to a verified phone number (user taps Send).
     */
    fun openSmsDraft(context: Context, phoneNumber: String, message: String): Boolean {
        val digits = phoneNumber.filter { it.isDigit() || it == '+' }
        if (digits.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Zero-permission media share/upload handoff for Instagram, YouTube, or Facebook using
     * URIs returned strictly by Android Photo Picker (PickVisualMedia).
     */
    fun shareMediaToPlatform(
        context: Context,
        uri: Uri,
        mimeType: String,
        caption: String,
        platform: SocialPlatform
    ): Boolean {
        val safeMime = mimeType.ifBlank { "image/*" }
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = safeMime
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
                if (platform == SocialPlatform.YOUTUBE) {
                    putExtra(Intent.EXTRA_SUBJECT, caption.take(90))
                }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val targeted = Intent(baseIntent).apply { setPackage(platform.packageName) }
        val launchedTargeted = runCatching {
            context.startActivity(targeted)
            true
        }.getOrDefault(false)
        if (launchedTargeted) return true

        // Fallback to native Android share chooser if target app is not installed
        return runCatching {
            val chooser = Intent.createChooser(baseIntent, "Share to ${platform.displayName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    /**
     * Launches a social platform app or its web page fallback.
     */
    fun openPlatform(context: Context, platform: SocialPlatform): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(platform.packageName)
        if (launchIntent != null) {
            return runCatching {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
        return runCatching {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse(platform.fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(web)
            true
        }.getOrDefault(false)
    }

    /**
     * Accessibility-assisted visible "Like" helper for active social feeds.
     * Strictly requires the user-enabled AccessibilityService.
     */
    fun tapLikeOnActiveScreen(systemController: SystemController): Boolean {
        val labels = listOf("Like", "লাইক", "Love", "Heart")
        return labels.any { systemController.clickScreenText(it) }
    }
}
