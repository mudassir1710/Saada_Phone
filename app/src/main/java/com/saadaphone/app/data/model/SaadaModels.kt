package com.saadaphone.app.data.model

import kotlinx.serialization.Serializable

object VoiceTargetIds {
    const val CALL_ME = "call_me"
    const val REQUIRED_SAMPLES_PER_COMMAND = 3

    fun forSlot(slotIndex: Int): String = "call_slot_$slotIndex"

    fun parseSlotIndex(targetId: String): Int? {
        if (!targetId.startsWith("call_slot_")) return null
        return targetId.removePrefix("call_slot_").toIntOrNull()?.takeIf { it in 0..3 }
    }
}

@Serializable
enum class AppFontSize(
    val scale: Float,
    val labelUrdu: String,
    val labelEnglish: String
) {
    SMALL(scale = 0.88f, labelUrdu = "چھوٹا", labelEnglish = "Small"),
    MEDIUM(scale = 1.00f, labelUrdu = "درمیانہ", labelEnglish = "Medium"),
    LARGE(scale = 1.18f, labelUrdu = "بڑا", labelEnglish = "Large")
}

@Serializable
data class FamilyContact(
    val slotIndex: Int,
    val id: String = "slot_$slotIndex",
    val displayName: String,
    val phoneNumber: String = "",
    val photoPath: String? = null,
    val voicePhrase: String,
    val confirmationAudioPath: String? = null,
    val accentColorHex: Long = 0xFF6A1B9AL
) {
    val hasPhoneNumber: Boolean
        get() = phoneNumber.any { it.isDigit() }
}

@Serializable
data class CallMeConfig(
    val recipientSlotIndex: Int = 0,
    val customPhoneNumber: String = "",
    val messageText: String = DEFAULT_CALL_ME_MESSAGE,
    val voicePhrase: String = "Mainu phone karwa",
    val confirmationAudioPath: String? = null
) {
    fun resolveRecipientNumber(contacts: List<FamilyContact>): String {
        val custom = customPhoneNumber.trim()
        if (custom.any { it.isDigit() }) return custom
        return contacts.getOrNull(recipientSlotIndex)?.phoneNumber?.trim().orEmpty()
    }

    fun resolveRecipientName(contacts: List<FamilyContact>): String {
        val custom = customPhoneNumber.trim()
        if (custom.any { it.isDigit() }) return custom
        return contacts.getOrNull(recipientSlotIndex)?.displayName ?: "خاندان"
    }

    fun resolveRecipientPhoto(contacts: List<FamilyContact>): String? {
        if (customPhoneNumber.trim().any { it.isDigit() }) return null
        return contacts.getOrNull(recipientSlotIndex)?.photoPath
    }

    companion object {
        const val DEFAULT_CALL_ME_MESSAGE = "میں ٹھیک ہوں، مجھے فون کر لیں۔"
    }
}

@Serializable
data class VoiceSettings(
    val dtwThreshold: Float = 0.62f,
    val vadMinRms: Float = 0.015f,
    val preferSpeakerphoneAttempt: Boolean = true,
    val audioGuidanceEnabled: Boolean = true,
    val settingsHoldSeconds: Int = 5
)

@Serializable
data class AppConfig(
    val contacts: List<FamilyContact> = defaultFamilyContacts(),
    val callMeConfig: CallMeConfig = CallMeConfig(),
    val voiceSettings: VoiceSettings = VoiceSettings(),
    val fontSize: AppFontSize = AppFontSize.MEDIUM
)

@Serializable
data class VoiceTemplate(
    val targetId: String,
    val sampleIndex: Int,
    val phrase: String,
    val frames: List<List<Float>>,
    val createdAtEpochMs: Long = 0L
) {
    fun framesAsFloatArrays(): List<FloatArray> = frames.map { it.toFloatArray() }

    companion object {
        fun fromFloatArrays(
            targetId: String,
            sampleIndex: Int,
            phrase: String,
            features: List<FloatArray>,
            createdAtEpochMs: Long = System.currentTimeMillis()
        ): VoiceTemplate = VoiceTemplate(
            targetId = targetId,
            sampleIndex = sampleIndex,
            phrase = phrase,
            frames = features.map { it.toList() },
            createdAtEpochMs = createdAtEpochMs
        )
    }
}

fun defaultFamilyContacts(): List<FamilyContact> = listOf(
    FamilyContact(
        slotIndex = 0,
        id = "slot_0",
        displayName = "دھی",
        phoneNumber = "",
        voicePhrase = "Dhee nu phone laa",
        accentColorHex = 0xFF6A1B9AL
    ),
    FamilyContact(
        slotIndex = 1,
        id = "slot_1",
        displayName = "پتر",
        phoneNumber = "",
        voicePhrase = "Puttar nu phone laa",
        accentColorHex = 0xFF00695CL
    ),
    FamilyContact(
        slotIndex = 2,
        id = "slot_2",
        displayName = "بھین",
        phoneNumber = "",
        voicePhrase = "Bhen nu phone laa",
        accentColorHex = 0xFFD84315L
    ),
    FamilyContact(
        slotIndex = 3,
        id = "slot_3",
        displayName = "بھرا",
        phoneNumber = "",
        voicePhrase = "Bhira nu phone laa",
        accentColorHex = 0xFF2E7D32L
    )
)
