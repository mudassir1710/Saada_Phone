package com.saadaphone.app.telecom

data class TelephonyEnvironment(
    val hasTelephonyFeature: Boolean,
    val hasCallPhonePermission: Boolean,
    val isAirplaneModeOn: Boolean,
    val isSimAbsent: Boolean,
    val hasDialerApp: Boolean,
    val hasSmsApp: Boolean
)

sealed interface CallActionPlan {
    data class PlaceDirectCall(
        val sanitizedNumber: String,
        val attemptSpeakerphone: Boolean
    ) : CallActionPlan

    data class OpenDialerFallback(
        val sanitizedNumber: String,
        val reasonNote: String? = null
    ) : CallActionPlan

    data class WarningBeforeDial(
        val sanitizedNumber: String,
        val titleSaraiki: String,
        val messageSaraiki: String,
        val detailEnglish: String
    ) : CallActionPlan

    data class Blocked(
        val titleSaraiki: String,
        val messageSaraiki: String,
        val detailEnglish: String
    ) : CallActionPlan
}

sealed interface CallMeActionPlan {
    data class LaunchSmsComposer(
        val sanitizedNumber: String,
        val messageBody: String
    ) : CallMeActionPlan

    data class Blocked(
        val titleSaraiki: String,
        val messageSaraiki: String,
        val detailEnglish: String
    ) : CallMeActionPlan
}

/**
 * Pure, unit-testable policy evaluating phone call and Call Me SMS preconditions
 * and permission fallbacks.
 */
object CallActionPolicy {

    fun sanitizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder()
        trimmed.forEachIndexed { index, c ->
            when {
                c.isDigit() -> sb.append(c)
                c == '+' && index == 0 -> sb.append(c)
                c == '*' || c == '#' -> sb.append(c)
            }
        }
        return sb.toString()
    }

    fun evaluateCallAction(
        rawPhoneNumber: String,
        preferSpeakerphone: Boolean,
        env: TelephonyEnvironment
    ): CallActionPlan {
        val sanitized = sanitizePhoneNumber(rawPhoneNumber)
        if (!sanitized.any { it.isDigit() }) {
            return CallActionPlan.Blocked(
                titleSaraiki = "نمبر محفوظ نہیں ہے",
                messageSaraiki = "خاندانی ترتیبات میں اس کا فون نمبر درج کریں۔",
                detailEnglish = "No phone number configured for this contact."
            )
        }

        if (!env.hasDialerApp) {
            return CallActionPlan.Blocked(
                titleSaraiki = "فون ایپ موجود نہیں ہے",
                messageSaraiki = "اس ڈیوائس پر کال کرنے والی فون ایپ نہیں ملی۔",
                detailEnglish = "This device has no phone/dialer application available."
            )
        }

        if (env.isAirplaneModeOn) {
            return CallActionPlan.WarningBeforeDial(
                sanitizedNumber = sanitized,
                titleSaraiki = "ایئرپلین موڈ آن ہے",
                messageSaraiki = "فون نیٹ ورک بند ہے۔ ایئرپلین موڈ بند کریں یا ڈائلر میں کوشش کریں۔",
                detailEnglish = "Airplane mode is enabled. Cellular calls may fail until turned off."
            )
        }

        if (!env.hasTelephonyFeature || env.isSimAbsent) {
            return CallActionPlan.WarningBeforeDial(
                sanitizedNumber = sanitized,
                titleSaraiki = "سم کارڈ نہیں ملا",
                messageSaraiki = "فون میں سم کارڈ یا نیٹ ورک چیک کریں۔ آپ پھر بھی ڈائلر کھول سکتے ہیں۔",
                detailEnglish = "No active SIM card or cellular telephony hardware detected."
            )
        }

        return if (env.hasCallPhonePermission) {
            CallActionPlan.PlaceDirectCall(
                sanitizedNumber = sanitized,
                attemptSpeakerphone = preferSpeakerphone
            )
        } else {
            CallActionPlan.OpenDialerFallback(
                sanitizedNumber = sanitized,
                reasonNote = "براہ راست کال کی اجازت نہیں ملی — ڈائلر کھول دیا گیا ہے۔"
            )
        }
    }

    fun evaluateCallMeAction(
        rawPhoneNumber: String,
        messageText: String,
        hasSmsApp: Boolean
    ): CallMeActionPlan {
        val sanitized = sanitizePhoneNumber(rawPhoneNumber)
        if (!sanitized.any { it.isDigit() }) {
            return CallMeActionPlan.Blocked(
                titleSaraiki = "کال می نمبر نہیں ہے",
                messageSaraiki = "خاندانی ترتیبات میں 'مجھے فون کریں' کا نمبر درج کریں۔",
                detailEnglish = "No Call Me recipient phone number configured."
            )
        }

        if (!hasSmsApp) {
            return CallMeActionPlan.Blocked(
                titleSaraiki = "ایس ایم ایس ایپ نہیں ملی",
                messageSaraiki = "اس ڈیوائس پر پیغام بھیجنے والی ایپ موجود نہیں ہے۔",
                detailEnglish = "No SMS messaging application is available on this device."
            )
        }

        val finalBody = messageText.trim().ifEmpty { "Main theek haan, menu phone kar lo." }
        return CallMeActionPlan.LaunchSmsComposer(
            sanitizedNumber = sanitized,
            messageBody = finalBody
        )
    }
}
