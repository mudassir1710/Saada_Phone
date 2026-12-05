package com.saadaphone.app.data

import com.saadaphone.app.audio.WavFileHelper
import com.saadaphone.app.data.model.AppFontSize
import com.saadaphone.app.data.model.CallMeConfig
import com.saadaphone.app.data.model.FamilyContact
import com.saadaphone.app.data.model.VoiceTemplate
import com.saadaphone.app.data.storage.InMemorySettingsRepository
import com.saadaphone.app.data.storage.VoiceTemplateStore
import com.saadaphone.app.telecom.CallActionPlan
import com.saadaphone.app.telecom.CallActionPolicy
import com.saadaphone.app.telecom.CallMeActionPlan
import com.saadaphone.app.telecom.TelephonyEnvironment
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StorageAndPolicyTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `voice template store saves loads and clears templates accurately`() = runTest {
        val dir = tempFolder.newFolder("templates")
        val store = VoiceTemplateStore(dir)

        val features = listOf(floatArrayOf(0.1f, -0.5f, 1.2f), floatArrayOf(0.4f, 0.2f, -0.8f))
        val template = VoiceTemplate.fromFloatArrays(
            targetId = "call_slot_0",
            sampleIndex = 0,
            phrase = "Dhee nu phone laa",
            features = features,
            createdAtEpochMs = 123456L
        )
        store.saveTemplate(template)

        val loaded = store.loadAllTemplates()
        assertEquals(1, loaded.size)
        assertEquals("call_slot_0", loaded[0].targetId)
        assertEquals("Dhee nu phone laa", loaded[0].phrase)
        assertArrayEquals(features[0], loaded[0].framesAsFloatArrays()[0], 1e-5f)

        store.clearTemplatesForTarget("call_slot_0")
        assertTrue(store.loadAllTemplates().isEmpty())
    }

    @Test
    fun `settings repository persists contact updates and resolves call me recipient`() = runTest {
        val repo = InMemorySettingsRepository()
        val initial = repo.getConfig()
        assertEquals(4, initial.contacts.size)
        assertEquals(CallMeConfig.DEFAULT_CALL_ME_MESSAGE, initial.callMeConfig.messageText)

        val updatedSlot0 = FamilyContact(
            slotIndex = 0,
            displayName = "Zainab (Dhee)",
            phoneNumber = "+92 300 1234567",
            voicePhrase = "Dhee nu phone laa",
            accentColorHex = initial.contacts[0].accentColorHex
        )
        repo.updateContact(updatedSlot0)

        val afterUpdate = repo.getConfig()
        assertEquals("Zainab (Dhee)", afterUpdate.contacts[0].displayName)
        assertEquals("+92 300 1234567", afterUpdate.callMeConfig.resolveRecipientNumber(afterUpdate.contacts))
    }

    @Test
    fun `settings repository persists font size update`() = runTest {
        val repo = InMemorySettingsRepository()
        assertEquals(AppFontSize.MEDIUM, repo.getConfig().fontSize)

        repo.updateFontSize(AppFontSize.LARGE)
        assertEquals(AppFontSize.LARGE, repo.getConfig().fontSize)
    }

    @Test
    fun `wav helper roundtrips pcm16 samples cleanly`() {
        val wavFile = tempFolder.newFile("confirm.wav")
        val samples = shortArrayOf(0, 1200, -3400, 16000, -16000, 32000)
        WavFileHelper.writePcm16MonoWav(wavFile, samples)
        val decoded = WavFileHelper.readPcm16MonoWav(wavFile)
        assertArrayEquals(samples, decoded)
    }

    @Test
    fun `call action policy handles permission granted vs denied dialer fallback`() {
        val envGranted = TelephonyEnvironment(
            hasTelephonyFeature = true,
            hasCallPhonePermission = true,
            isAirplaneModeOn = false,
            isSimAbsent = false,
            hasDialerApp = true,
            hasSmsApp = true
        )
        val directPlan = CallActionPolicy.evaluateCallAction("+92 300 123-4567", true, envGranted)
        assertTrue(directPlan is CallActionPlan.PlaceDirectCall)
        assertEquals("+923001234567", (directPlan as CallActionPlan.PlaceDirectCall).sanitizedNumber)

        val envDenied = envGranted.copy(hasCallPhonePermission = false)
        val fallbackPlan = CallActionPolicy.evaluateCallAction("03001234567", true, envDenied)
        assertTrue(fallbackPlan is CallActionPlan.OpenDialerFallback)
        assertEquals("03001234567", (fallbackPlan as CallActionPlan.OpenDialerFallback).sanitizedNumber)
    }

    @Test
    fun `call action policy blocks missing number and warns on missing sim or airplane mode`() {
        val baseEnv = TelephonyEnvironment(
            hasTelephonyFeature = true,
            hasCallPhonePermission = true,
            isAirplaneModeOn = false,
            isSimAbsent = false,
            hasDialerApp = true,
            hasSmsApp = true
        )
        assertTrue(CallActionPolicy.evaluateCallAction("", true, baseEnv) is CallActionPlan.Blocked)
        assertTrue(
            CallActionPolicy.evaluateCallAction("03001234567", true, baseEnv.copy(isAirplaneModeOn = true))
                is CallActionPlan.WarningBeforeDial
        )
        assertTrue(
            CallActionPolicy.evaluateCallAction("03001234567", true, baseEnv.copy(isSimAbsent = true))
                is CallActionPlan.WarningBeforeDial
        )
    }

    @Test
    fun `call me policy prepares prefilled sms or blocks when sms unavailable`() {
        val launch = CallActionPolicy.evaluateCallMeAction("+92 300 9998887", "Main theek haan, menu phone kar lo.", true)
        assertTrue(launch is CallMeActionPlan.LaunchSmsComposer)
        assertEquals("+923009998887", (launch as CallMeActionPlan.LaunchSmsComposer).sanitizedNumber)

        val blocked = CallActionPolicy.evaluateCallMeAction("+923009998887", "Test", hasSmsApp = false)
        assertTrue(blocked is CallMeActionPlan.Blocked)
    }
}
