package com.saadaphone.app.telecom

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

sealed interface CallLaunchOutcome {
    data class LaunchedDirectCall(val speakerphoneRequested: Boolean) : CallLaunchOutcome
    data class LaunchedDialerFallback(val note: String?) : CallLaunchOutcome
    data class Failed(val titleSaraiki: String, val messageSaraiki: String, val detailEnglish: String) : CallLaunchOutcome
}

sealed interface SmsLaunchOutcome {
    data object LaunchedSmsComposer : SmsLaunchOutcome
    data class Failed(val titleSaraiki: String, val messageSaraiki: String, val detailEnglish: String) : SmsLaunchOutcome
}

/**
 * Handles Android Telecom / Intent call placement, ACTION_DIAL safe fallback,
 * best-effort speakerphone extra, and prefilled SMS Call Me launching.
 */
class CallManager(
    private val context: Context
) {
    fun hasCallPhonePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun inspectEnvironment(): TelephonyEnvironment {
        val pm = context.packageManager
        val hasTelephony = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val isAirplaneOn = Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.AIRPLANE_MODE_ON,
            0
        ) != 0

        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val simAbsent = if (hasTelephony && telephony != null) {
            val slotCount = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                telephony.activeModemCount.coerceAtLeast(1)
            } else {
                @Suppress("DEPRECATION")
                telephony.phoneCount.coerceAtLeast(1)
            }
            (0 until slotCount).all { slot ->
                telephony.getSimState(slot) == TelephonyManager.SIM_STATE_ABSENT
            }
        } else {
            !hasTelephony
        }

        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:123"))
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:123"))

        return TelephonyEnvironment(
            hasTelephonyFeature = hasTelephony,
            hasCallPhonePermission = hasCallPhonePermission(),
            isAirplaneModeOn = isAirplaneOn,
            isSimAbsent = simAbsent,
            hasDialerApp = dialIntent.resolveActivity(pm) != null,
            hasSmsApp = smsIntent.resolveActivity(pm) != null
        )
    }

    fun placeDirectCall(sanitizedNumber: String, attemptSpeakerphone: Boolean): CallLaunchOutcome {
        val uri = Uri.parse("tel:$sanitizedNumber")

        if (hasCallPhonePermission()) {
            // Try TelecomManager.placeCall first so START_CALL_WITH_SPEAKERPHONE extra can be passed cleanly
            // where OEM dialers/Telecom support it.
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (telecom != null) {
                try {
                    val extras = Bundle().apply {
                        if (attemptSpeakerphone) {
                            putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
                        }
                    }
                    telecom.placeCall(uri, extras)
                    return CallLaunchOutcome.LaunchedDirectCall(speakerphoneRequested = attemptSpeakerphone)
                } catch (_: SecurityException) {
                    // Fall through to ACTION_CALL or ACTION_DIAL
                } catch (_: Throwable) {
                    // Fall through to ACTION_CALL
                }
            }

            try {
                val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (attemptSpeakerphone) {
                        putExtra(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
                    }
                }
                context.startActivity(callIntent)
                return CallLaunchOutcome.LaunchedDirectCall(speakerphoneRequested = attemptSpeakerphone)
            } catch (_: SecurityException) {
                return openDialer(sanitizedNumber, "براہ راست کال کی اجازت نہیں ملی — ڈائلر کھول دیا گیا ہے۔")
            } catch (_: ActivityNotFoundException) {
                return CallLaunchOutcome.Failed(
                    titleSaraiki = "فون ایپ نہیں ملی",
                    messageSaraiki = "کال کرنے والی ایپ اس فون پر موجود نہیں ہے۔",
                    detailEnglish = "No Activity found to handle ACTION_CALL."
                )
            } catch (t: Throwable) {
                return CallLaunchOutcome.Failed(
                    titleSaraiki = "کال شروع نہیں ہو سکی",
                    messageSaraiki = "کال کرنے میں مسئلہ آیا ہے۔ ڈائلر میں دوبارہ کوشش کریں۔",
                    detailEnglish = t.message ?: "Failed to start call."
                )
            }
        }

        return openDialer(sanitizedNumber, "براہ راست کال کی اجازت نہیں ملی — ڈائلر کھول دیا گیا ہے۔")
    }

    fun openDialer(sanitizedNumber: String, note: String? = null): CallLaunchOutcome {
        return try {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitizedNumber")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            CallLaunchOutcome.LaunchedDialerFallback(note = note)
        } catch (_: ActivityNotFoundException) {
            CallLaunchOutcome.Failed(
                titleSaraiki = "ڈائلر نہیں کھلا",
                messageSaraiki = "اس ڈیوائس پر ڈائلر ایپ موجود نہیں ہے۔",
                detailEnglish = "No dialer application found for ACTION_DIAL."
            )
        } catch (t: Throwable) {
            CallLaunchOutcome.Failed(
                titleSaraiki = "ڈائلر کا مسئلہ",
                messageSaraiki = "ڈائلر کھولنے میں خرابی آئی ہے۔",
                detailEnglish = t.message ?: "Failed to open dialer."
            )
        }
    }

    fun launchSmsComposer(sanitizedNumber: String, messageBody: String): SmsLaunchOutcome {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$sanitizedNumber")).apply {
                putExtra("sms_body", messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            SmsLaunchOutcome.LaunchedSmsComposer
        } catch (_: ActivityNotFoundException) {
            SmsLaunchOutcome.Failed(
                titleSaraiki = "ایس ایم ایس ایپ نہیں ملی",
                messageSaraiki = "اس فون پر ایس ایم ایس بھیجنے والی ایپ موجود نہیں ہے۔",
                detailEnglish = "No SMS application available to handle smsto: intent."
            )
        } catch (t: Throwable) {
            SmsLaunchOutcome.Failed(
                titleSaraiki = "ایس ایم ایس کا مسئلہ",
                messageSaraiki = "ایس ایم ایس ایپ کھولنے میں مسئلہ آیا ہے۔",
                detailEnglish = t.message ?: "Failed to open SMS app."
            )
        }
    }
}
