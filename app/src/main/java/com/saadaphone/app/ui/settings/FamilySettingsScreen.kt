package com.saadaphone.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saadaphone.app.data.model.AppConfig
import com.saadaphone.app.data.model.AppFontSize
import com.saadaphone.app.data.model.CallMeConfig
import com.saadaphone.app.data.model.FamilyContact
import com.saadaphone.app.data.model.VoiceSettings
import com.saadaphone.app.data.model.VoiceTargetIds
import com.saadaphone.app.ui.SaadaUiState
import com.saadaphone.app.ui.components.AudioLevelMeter
import com.saadaphone.app.ui.components.FamilyPhotoAvatar
import com.saadaphone.app.ui.theme.SaadaColors
import com.saadaphone.app.ui.theme.SaadaPhoneTheme
import com.saadaphone.app.ui.theme.UrduNastaliqFontFamily
import com.saadaphone.app.ui.theme.scaledSp
import java.io.File
import java.util.Locale

/**
 * Protected Family Settings screen (unlocked via long-press on the Home screen).
 * Uses the calm Navy/Teal palette, Urdu Nastaliq font, live font-size selector,
 * hold-time configuration, and a persistent Urdu "مکمل" Done footer protected by safeDrawingPadding().
 */
@Composable
fun FamilySettingsScreen(
    uiState: SaadaUiState,
    onBackToHome: () -> Unit,
    onPickPhoto: (slotIndex: Int) -> Unit,
    onClearPhoto: (slotIndex: Int) -> Unit,
    onUpdateContact: (slotIndex: Int, name: String, phone: String, phrase: String) -> Unit,
    onEnrollSample: (targetId: String, sampleIndex: Int, phrase: String) -> Unit,
    onPlaySample: (targetId: String, sampleIndex: Int) -> Unit,
    onClearSamples: (targetId: String) -> Unit,
    onRecordConfirmation: (targetId: String) -> Unit,
    onPlayConfirmation: (path: String?) -> Unit,
    onDeleteConfirmation: (targetId: String) -> Unit,
    onUpdateCallMe: (CallMeConfig) -> Unit,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onUpdateFontSize: (AppFontSize) -> Unit,
    onTestVoiceMatching: () -> Unit,
    onStopRecording: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSlot by remember { mutableIntStateOf(0) }
    val contacts = uiState.config.contacts
    val activeContact = contacts.getOrNull(selectedSlot) ?: contacts.first()
    val recordingState = uiState.settingsRecording
    val isAnyRecording = recordingState.activeTargetId != null || recordingState.isTestingVoice

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaadaColors.SoftBackground)
            .safeDrawingPadding()
            .testTag("family_settings_screen")
    ) {
        // Calm Top Header
        Surface(
            color = SaadaColors.CardSurface,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBackToHome) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "واپس جائیں",
                            tint = SaadaColors.PrimaryNavy
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "خاندانی ترتیبات",
                            fontFamily = UrduNastaliqFontFamily,
                            fontSize = scaledSp(20f),
                            lineHeight = scaledSp(34f),
                            fontWeight = FontWeight.Bold,
                            color = SaadaColors.TextPrimary,
                            style = TextStyle(textDirection = TextDirection.Rtl)
                        )
                        Text(
                            text = "مکمل آف لائن • صرف اسی فون میں محفوظ",
                            fontFamily = UrduNastaliqFontFamily,
                            fontSize = scaledSp(13f),
                            lineHeight = scaledSp(22f),
                            color = SaadaColors.TextSecondary,
                            style = TextStyle(textDirection = TextDirection.Rtl)
                        )
                    }
                }
            }
        }

        // Status / Live Microphone Bar
        if (!recordingState.statusMessage.isNullOrBlank() || isAnyRecording) {
            Surface(
                color = if (recordingState.isError) SaadaColors.CancelRed.copy(alpha = 0.10f)
                else SaadaColors.SecondaryTeal.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = recordingState.statusMessage ?: "آواز ریکارڈ ہو رہی ہے...",
                            color = if (recordingState.isError) SaadaColors.CancelRed else SaadaColors.TextPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAnyRecording) {
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(onClick = onStopRecording) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "روکیں",
                                    fontFamily = UrduNastaliqFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (isAnyRecording) {
                        Spacer(modifier = Modifier.height(6.dp))
                        AudioLevelMeter(
                            level = uiState.audioAmplitude,
                            barColor = SaadaColors.SecondaryTeal
                        )
                    }
                }
            }
        }

        // Scrollable Settings Sections
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // SECTION 1: Font Size Selector + Preview
            FontSizeSettingsCard(
                selectedFontSize = uiState.config.fontSize,
                onSelectFontSize = onUpdateFontSize
            )

            // SECTION 2: 4 Family Contacts
            Text(
                text = "۱۔ خاندانی تصاویر اور نمبر",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(19f),
                lineHeight = scaledSp(34f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                contacts.forEach { contact ->
                    val selected = contact.slotIndex == selectedSlot
                    FilterChip(
                        selected = selected,
                        onClick = { selectedSlot = contact.slotIndex },
                        label = {
                            Text(
                                text = contact.displayName,
                                fontFamily = UrduNastaliqFontFamily,
                                fontSize = scaledSp(14f),
                                lineHeight = scaledSp(24f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SaadaColors.PrimaryNavy,
                            selectedLabelColor = Color.White,
                            containerColor = SaadaColors.CardSurface,
                            labelColor = SaadaColors.TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SaadaColors.BorderSubtle
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            ContactEditorCard(
                contact = activeContact,
                enrolledSampleIndices = uiState.templates
                    .filter { it.targetId == VoiceTargetIds.forSlot(activeContact.slotIndex) }
                    .map { it.sampleIndex }
                    .toSet(),
                isRecordingNow = isAnyRecording,
                isRecordingThisConfirm = recordingState.isRecordingConfirmation &&
                    recordingState.activeTargetId == VoiceTargetIds.forSlot(activeContact.slotIndex),
                onPickPhoto = { onPickPhoto(activeContact.slotIndex) },
                onClearPhoto = { onClearPhoto(activeContact.slotIndex) },
                onSaveDetails = { name, phone, phrase ->
                    onUpdateContact(activeContact.slotIndex, name, phone, phrase)
                },
                onEnrollSample = { sampleIdx, phrase ->
                    onEnrollSample(VoiceTargetIds.forSlot(activeContact.slotIndex), sampleIdx, phrase)
                },
                onPlaySample = { sampleIdx ->
                    onPlaySample(VoiceTargetIds.forSlot(activeContact.slotIndex), sampleIdx)
                },
                onClearSamples = {
                    onClearSamples(VoiceTargetIds.forSlot(activeContact.slotIndex))
                },
                onRecordConfirm = {
                    onRecordConfirmation(VoiceTargetIds.forSlot(activeContact.slotIndex))
                },
                onPlayConfirm = { onPlayConfirmation(activeContact.confirmationAudioPath) },
                onDeleteConfirm = {
                    onDeleteConfirmation(VoiceTargetIds.forSlot(activeContact.slotIndex))
                }
            )

            // SECTION 3: Call Me Configuration
            CallMeEditorCard(
                contacts = contacts,
                callMeConfig = uiState.config.callMeConfig,
                enrolledSampleIndices = uiState.templates
                    .filter { it.targetId == VoiceTargetIds.CALL_ME }
                    .map { it.sampleIndex }
                    .toSet(),
                isRecordingNow = isAnyRecording,
                isRecordingThisConfirm = recordingState.isRecordingConfirmation &&
                    recordingState.activeTargetId == VoiceTargetIds.CALL_ME,
                onUpdateCallMe = onUpdateCallMe,
                onEnrollSample = { sampleIdx, phrase ->
                    onEnrollSample(VoiceTargetIds.CALL_ME, sampleIdx, phrase)
                },
                onPlaySample = { sampleIdx ->
                    onPlaySample(VoiceTargetIds.CALL_ME, sampleIdx)
                },
                onClearSamples = { onClearSamples(VoiceTargetIds.CALL_ME) },
                onRecordConfirm = { onRecordConfirmation(VoiceTargetIds.CALL_ME) },
                onPlayConfirm = { onPlayConfirmation(uiState.config.callMeConfig.confirmationAudioPath) },
                onDeleteConfirm = { onDeleteConfirmation(VoiceTargetIds.CALL_ME) }
            )

            // SECTION 4: Voice, Hold-Time & Call Preferences
            VoiceAndCallPreferencesCard(
                voiceSettings = uiState.config.voiceSettings,
                testResultSummary = recordingState.testResultSummary,
                isTestingNow = recordingState.isTestingVoice,
                isAnyRecording = isAnyRecording,
                onUpdateVoiceSettings = onUpdateVoiceSettings,
                onTestVoiceMatching = onTestVoiceMatching
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Sticky Bottom Footer with prominent Urdu "مکمل" Done Button
        Surface(
            color = SaadaColors.CardSurface,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, SaadaColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onBackToHome,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SaadaColors.ConfirmGreen,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("settings_done_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "مکمل",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(20f),
                        lineHeight = scaledSp(34f),
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )
                }
            }
        }
    }
}

@Composable
private fun FontSizeSettingsCard(
    selectedFontSize: AppFontSize,
    onSelectFontSize: (AppFontSize) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SaadaColors.CardSurface),
        border = BorderStroke(1.5.dp, SaadaColors.BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("font_size_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatSize,
                    contentDescription = null,
                    tint = SaadaColors.PrimaryNavy,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "فونٹ کا سائز",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(19f),
                        lineHeight = scaledSp(33f),
                        fontWeight = FontWeight.Bold,
                        color = SaadaColors.TextPrimary,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )
                    Text(
                        text = "اپنی سہولت کے مطابق تحریر کا سائز منتخب کریں",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(13.5f),
                        lineHeight = scaledSp(24f),
                        color = SaadaColors.TextSecondary,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppFontSize.entries.forEach { option ->
                    val isSelected = option == selectedFontSize
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) SaadaColors.PrimaryNavy else SaadaColors.MutedSurface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) SaadaColors.PrimaryNavy else SaadaColors.BorderSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.RadioButton) { onSelectFontSize(option) }
                            .testTag("font_size_option_${option.name.lowercase()}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = option.labelUrdu,
                                fontFamily = UrduNastaliqFontFamily,
                                fontSize = (17f * option.scale).sp,
                                lineHeight = (29f * option.scale).sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else SaadaColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                style = TextStyle(textDirection = TextDirection.Rtl)
                            )
                            Text(
                                text = option.labelEnglish,
                                fontSize = 11.sp,
                                color = if (isSelected) Color.White.copy(alpha = 0.85f) else SaadaColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Live Preview Box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SaadaColors.SoftBackground,
                border = BorderStroke(1.dp, SaadaColors.BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("font_size_preview_box")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "نمونہ: دھی کو فون کریں؟",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(18f),
                        lineHeight = scaledSp(32f),
                        fontWeight = FontWeight.Bold,
                        color = SaadaColors.PrimaryNavy,
                        textAlign = TextAlign.Center,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )
                    Text(
                        text = "میں ٹھیک ہوں، مجھے فون کر لیں۔",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(15.5f),
                        lineHeight = scaledSp(28f),
                        color = SaadaColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactEditorCard(
    contact: FamilyContact,
    enrolledSampleIndices: Set<Int>,
    isRecordingNow: Boolean,
    isRecordingThisConfirm: Boolean,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onSaveDetails: (name: String, phone: String, phrase: String) -> Unit,
    onEnrollSample: (sampleIndex: Int, phrase: String) -> Unit,
    onPlaySample: (sampleIndex: Int) -> Unit,
    onClearSamples: () -> Unit,
    onRecordConfirm: () -> Unit,
    onPlayConfirm: () -> Unit,
    onDeleteConfirm: () -> Unit
) {
    var name by remember(contact.slotIndex) { mutableStateOf(contact.displayName) }
    var phone by remember(contact.slotIndex) { mutableStateOf(contact.phoneNumber) }
    var phrase by remember(contact.slotIndex) { mutableStateOf(contact.voicePhrase) }
    val targetId = VoiceTargetIds.forSlot(contact.slotIndex)
    val primary = SaadaColors.PrimaryNavy

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SaadaColors.CardSurface),
        border = BorderStroke(1.5.dp, SaadaColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(2.5.dp, primary),
                    modifier = Modifier.size(80.dp)
                ) {
                    FamilyPhotoAvatar(
                        photoPath = contact.photoPath,
                        displayName = contact.displayName,
                        accentColor = primary,
                        modifier = Modifier.fillMaxSize(),
                        iconSize = 40.dp
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Button(
                        onClick = onPickPhoto,
                        colors = ButtonDefaults.buttonColors(containerColor = primary),
                        modifier = Modifier.heightIn(min = 46.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تصویر منتخب کریں",
                            fontFamily = UrduNastaliqFontFamily,
                            fontSize = scaledSp(14.5f),
                            lineHeight = scaledSp(24f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!contact.photoPath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onClearPhoto,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SaadaColors.CancelRed),
                            border = BorderStroke(1.dp, SaadaColors.CancelRed.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تصویر ہٹائیں",
                                fontFamily = UrduNastaliqFontFamily,
                                fontSize = scaledSp(14f),
                                lineHeight = scaledSp(24f)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    onSaveDetails(it, phone, phrase)
                },
                label = {
                    Text(
                        text = "رشتے دار کا نام (مثلاً دھی، پتر)",
                        fontFamily = UrduNastaliqFontFamily
                    )
                },
                textStyle = TextStyle(
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(16f),
                    lineHeight = scaledSp(28f),
                    textDirection = TextDirection.ContentOrRtl
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = phone,
                onValueChange = {
                    phone = it
                    onSaveDetails(name, it, phrase)
                },
                label = {
                    Text(
                        text = "فون نمبر (مثلاً 923001234567+)",
                        fontFamily = UrduNastaliqFontFamily
                    )
                },
                textStyle = TextStyle(
                    fontSize = scaledSp(16f),
                    textDirection = TextDirection.Ltr
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = SaadaColors.BorderSubtle)

            Text(
                text = "آف لائن آواز کمانڈ (${enrolledSampleIndices.size}/3 نمونے)",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(16.5f),
                lineHeight = scaledSp(29f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )
            Text(
                text = "بزرگ سے یہ جملہ 3 بار بول کر ریکارڈ کروائیں تاکہ آواز کی پہچان محفوظ ہو سکے۔",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(13.5f),
                lineHeight = scaledSp(24f),
                color = SaadaColors.TextSecondary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )

            OutlinedTextField(
                value = phrase,
                onValueChange = {
                    phrase = it
                    onSaveDetails(name, phone, it)
                },
                label = {
                    Text(
                        text = "سرائیکی کمانڈ جملہ",
                        fontFamily = UrduNastaliqFontFamily
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SampleEnrollmentRow(
                targetId = targetId,
                enrolledIndices = enrolledSampleIndices,
                isRecordingNow = isRecordingNow,
                onRecordSample = { idx -> onEnrollSample(idx, phrase) },
                onPlaySample = onPlaySample,
                onClearSamples = onClearSamples
            )

            HorizontalDivider(color = SaadaColors.BorderSubtle)

            val hasConfirmAudio = !contact.confirmationAudioPath.isNullOrBlank() &&
                File(contact.confirmationAudioPath).exists()
            Text(
                text = "تصدیقی آواز کی ریکارڈنگ",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(16.5f),
                lineHeight = scaledSp(29f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )
            Text(
                text = "مثال: \"${contact.displayName} نوں فون کراں؟\" — کال ملانے سے پہلے سنائی دے گی۔",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(13.5f),
                lineHeight = scaledSp(24f),
                color = SaadaColors.TextSecondary,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )

            ConfirmationAudioControls(
                hasAudio = hasConfirmAudio,
                isRecordingThis = isRecordingThisConfirm,
                isAnyRecording = isRecordingNow,
                onRecordToggle = onRecordConfirm,
                onPlay = onPlayConfirm,
                onDelete = onDeleteConfirm
            )
        }
    }
}

@Composable
private fun CallMeEditorCard(
    contacts: List<FamilyContact>,
    callMeConfig: CallMeConfig,
    enrolledSampleIndices: Set<Int>,
    isRecordingNow: Boolean,
    isRecordingThisConfirm: Boolean,
    onUpdateCallMe: (CallMeConfig) -> Unit,
    onEnrollSample: (sampleIndex: Int, phrase: String) -> Unit,
    onPlaySample: (sampleIndex: Int) -> Unit,
    onClearSamples: () -> Unit,
    onRecordConfirm: () -> Unit,
    onPlayConfirm: () -> Unit,
    onDeleteConfirm: () -> Unit
) {
    var customNumber by remember { mutableStateOf(callMeConfig.customPhoneNumber) }
    var messageText by remember { mutableStateOf(callMeConfig.messageText) }
    var voicePhrase by remember { mutableStateOf(callMeConfig.voicePhrase) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SaadaColors.CardSurface),
        border = BorderStroke(1.5.dp, SaadaColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "۲۔ مجھے فون کریں (ایس ایم ایس)",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(19f),
                lineHeight = scaledSp(34f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )
            Text(
                text = "پہلے سے لکھا ہوا پیغام SMS ایپ میں کھل جائے گا تاکہ صارف تصدیق کر کے بھیج سکے۔",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(13.5f),
                lineHeight = scaledSp(24f),
                color = SaadaColors.TextSecondary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )

            Text(
                text = "پیغام وصول کرنے والا:",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(15.5f),
                lineHeight = scaledSp(28f),
                fontWeight = FontWeight.SemiBold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                contacts.forEach { contact ->
                    val selected = callMeConfig.recipientSlotIndex == contact.slotIndex &&
                        customNumber.isBlank()
                    FilterChip(
                        selected = selected,
                        onClick = {
                            customNumber = ""
                            onUpdateCallMe(
                                callMeConfig.copy(
                                    recipientSlotIndex = contact.slotIndex,
                                    customPhoneNumber = ""
                                )
                            )
                        },
                        label = {
                            Text(
                                text = contact.displayName,
                                fontFamily = UrduNastaliqFontFamily,
                                fontSize = scaledSp(13.5f),
                                lineHeight = scaledSp(24f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SaadaColors.PrimaryNavy,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = customNumber,
                onValueChange = {
                    customNumber = it
                    onUpdateCallMe(callMeConfig.copy(customPhoneNumber = it))
                },
                label = {
                    Text(
                        text = "یا الگ فون نمبر درج کریں (اختیاری)",
                        fontFamily = UrduNastaliqFontFamily
                    )
                },
                textStyle = TextStyle(
                    fontSize = scaledSp(16f),
                    textDirection = TextDirection.Ltr
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = messageText,
                onValueChange = {
                    messageText = it
                    onUpdateCallMe(callMeConfig.copy(messageText = it))
                },
                label = {
                    Text(
                        text = "ایس ایم ایس پیغام",
                        fontFamily = UrduNastaliqFontFamily
                    )
                },
                textStyle = TextStyle(
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(16f),
                    lineHeight = scaledSp(28f),
                    textDirection = TextDirection.ContentOrRtl
                ),
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = SaadaColors.BorderSubtle)

            Text(
                text = "Call Me آواز کمانڈ (${enrolledSampleIndices.size}/3 نمونے)",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(16f),
                lineHeight = scaledSp(28f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary
            )
            OutlinedTextField(
                value = voicePhrase,
                onValueChange = {
                    voicePhrase = it
                    onUpdateCallMe(callMeConfig.copy(voicePhrase = it))
                },
                label = {
                    Text(
                        text = "سرائیکی جملہ (مثلاً مینوں فون کروا)",
                        fontFamily = UrduNastaliqFontFamily
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SampleEnrollmentRow(
                targetId = VoiceTargetIds.CALL_ME,
                enrolledIndices = enrolledSampleIndices,
                isRecordingNow = isRecordingNow,
                onRecordSample = { idx -> onEnrollSample(idx, voicePhrase) },
                onPlaySample = onPlaySample,
                onClearSamples = onClearSamples
            )

            HorizontalDivider(color = SaadaColors.BorderSubtle)

            val hasConfirm = !callMeConfig.confirmationAudioPath.isNullOrBlank() &&
                File(callMeConfig.confirmationAudioPath).exists()
            Text(
                text = "Call Me تصدیقی آواز (اختیاری)",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(16f),
                lineHeight = scaledSp(28f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )
            ConfirmationAudioControls(
                hasAudio = hasConfirm,
                isRecordingThis = isRecordingThisConfirm,
                isAnyRecording = isRecordingNow,
                onRecordToggle = onRecordConfirm,
                onPlay = onPlayConfirm,
                onDelete = onDeleteConfirm
            )
        }
    }
}

@Composable
private fun SampleEnrollmentRow(
    targetId: String,
    enrolledIndices: Set<Int>,
    isRecordingNow: Boolean,
    onRecordSample: (Int) -> Unit,
    onPlaySample: (Int) -> Unit,
    onClearSamples: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (0..2).forEach { idx ->
                val recorded = idx in enrolledIndices
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(
                        onClick = { onRecordSample(idx) },
                        enabled = !isRecordingNow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (recorded) SaadaColors.ConfirmGreen else SaadaColors.SecondaryTeal
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Icon(
                            imageVector = if (recorded) Icons.Rounded.CheckCircle else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${idx + 1}", fontWeight = FontWeight.Bold)
                    }
                    if (recorded) {
                        OutlinedButton(
                            onClick = { onPlaySample(idx) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "نمونہ ${idx + 1} سنیں")
                        }
                    }
                }
            }
        }
        if (enrolledIndices.isNotEmpty()) {
            OutlinedButton(
                onClick = onClearSamples,
                enabled = !isRecordingNow,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SaadaColors.CancelRed),
                border = BorderStroke(1.dp, SaadaColors.CancelRed.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "آواز کے نمونے صاف کریں ($targetId)",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(13.5f),
                    lineHeight = scaledSp(24f)
                )
            }
        }
    }
}

@Composable
private fun ConfirmationAudioControls(
    hasAudio: Boolean,
    isRecordingThis: Boolean,
    isAnyRecording: Boolean,
    onRecordToggle: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onRecordToggle,
            enabled = isRecordingThis || !isAnyRecording,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRecordingThis) SaadaColors.CancelRed else SaadaColors.SecondaryTeal
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 46.dp)
        ) {
            Icon(
                imageVector = if (isRecordingThis) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when {
                    isRecordingThis -> "ریکارڈنگ روکیں"
                    hasAudio -> "دوبارہ ریکارڈ کریں"
                    else -> "آواز ریکارڈ کریں"
                },
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(14.5f),
                lineHeight = scaledSp(24f),
                fontWeight = FontWeight.Bold
            )
        }

        if (hasAudio) {
            OutlinedButton(
                onClick = onPlay,
                modifier = Modifier.heightIn(min = 46.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "تصدیقی آواز سنیں")
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "سنیں",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(14f),
                    lineHeight = scaledSp(24f)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "تصدیقی آواز حذف کریں",
                    tint = SaadaColors.CancelRed
                )
            }
        }
    }
}

@Composable
private fun VoiceAndCallPreferencesCard(
    voiceSettings: VoiceSettings,
    testResultSummary: String?,
    isTestingNow: Boolean,
    isAnyRecording: Boolean,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onTestVoiceMatching: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SaadaColors.CardSurface),
        border = BorderStroke(1.5.dp, SaadaColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "۳۔ آواز، ہولڈ ٹائم اور کال ترتیبات",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(19f),
                lineHeight = scaledSp(34f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )

            // Settings Hold-Time Control (3s / 5s / 7s) with clear visible circular badge
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SaadaColors.SoftBackground,
                border = BorderStroke(1.dp, SaadaColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Mini clear circular ring preview
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = SaadaColors.MutedSurface,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = SaadaColors.PrimaryNavy,
                                    startAngle = -90f,
                                    sweepAngle = 270f,
                                    useCenter = false,
                                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${voiceSettings.settingsHoldSeconds}s",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SaadaColors.PrimaryNavy
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = SaadaColors.PrimaryNavy,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ترتیبات کھولنے کا وقت",
                                    fontFamily = UrduNastaliqFontFamily,
                                    fontSize = scaledSp(15.5f),
                                    lineHeight = scaledSp(27f),
                                    fontWeight = FontWeight.Bold,
                                    color = SaadaColors.TextPrimary
                                )
                            }
                            Text(
                                text = "ہوم اسکرین پر سیٹنگز بٹن کتنی دیر دبائے رکھنا ہو گا",
                                fontFamily = UrduNastaliqFontFamily,
                                fontSize = scaledSp(13f),
                                lineHeight = scaledSp(23f),
                                color = SaadaColors.TextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3, 5, 7).forEach { seconds ->
                            val selected = voiceSettings.settingsHoldSeconds == seconds
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateVoiceSettings(voiceSettings.copy(settingsHoldSeconds = seconds))
                                },
                                label = {
                                    Text(
                                        text = "$seconds سیکنڈ",
                                        fontFamily = UrduNastaliqFontFamily,
                                        fontSize = scaledSp(14f),
                                        lineHeight = scaledSp(24f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SaadaColors.PrimaryNavy,
                                    selectedLabelColor = Color.White,
                                    containerColor = SaadaColors.CardSurface
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Text(
                text = "آواز کی حساسیت (DTW Threshold): ${String.format(Locale.US, "%.2f", voiceSettings.dtwThreshold)}",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(15f),
                lineHeight = scaledSp(27f),
                fontWeight = FontWeight.SemiBold,
                color = SaadaColors.TextPrimary
            )
            Slider(
                value = voiceSettings.dtwThreshold,
                onValueChange = { onUpdateVoiceSettings(voiceSettings.copy(dtwThreshold = it)) },
                valueRange = 0.40f..0.85f,
                colors = SliderDefaults.colors(
                    thumbColor = SaadaColors.PrimaryNavy,
                    activeTrackColor = SaadaColors.PrimaryNavy
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "آواز کی رہنمائی",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(15.5f),
                        lineHeight = scaledSp(28f),
                        fontWeight = FontWeight.SemiBold,
                        color = SaadaColors.TextPrimary
                    )
                    Text(
                        text = "اگر تصدیقی آواز ریکارڈ نہ ہو تو ہلکی گھنٹی بجائیں",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(13f),
                        lineHeight = scaledSp(23f),
                        color = SaadaColors.TextSecondary
                    )
                }
                Switch(
                    checked = voiceSettings.audioGuidanceEnabled,
                    onCheckedChange = {
                        onUpdateVoiceSettings(voiceSettings.copy(audioGuidanceEnabled = it))
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = SaadaColors.PrimaryNavy)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "کال پر اسپیکر فون کی کوشش",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(15.5f),
                        lineHeight = scaledSp(28f),
                        fontWeight = FontWeight.SemiBold,
                        color = SaadaColors.TextPrimary
                    )
                    Text(
                        text = "کال ملاتے وقت اسپیکر فون آن کرنے کی درخواست (کچھ فونز پر ڈائلر پر منحصر)",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(13f),
                        lineHeight = scaledSp(23f),
                        color = SaadaColors.TextSecondary
                    )
                }
                Switch(
                    checked = voiceSettings.preferSpeakerphoneAttempt,
                    onCheckedChange = {
                        onUpdateVoiceSettings(voiceSettings.copy(preferSpeakerphoneAttempt = it))
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = SaadaColors.PrimaryNavy)
                )
            }

            HorizontalDivider(color = SaadaColors.BorderSubtle)

            Text(
                text = "۴۔ آف لائن آواز کا ٹیسٹ",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(16.5f),
                lineHeight = scaledSp(29f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary
            )

            Button(
                onClick = onTestVoiceMatching,
                enabled = !isAnyRecording,
                colors = ButtonDefaults.buttonColors(containerColor = SaadaColors.SecondaryTeal),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isTestingNow) "سن رہے ہیں..." else "ابھی آواز چیک کریں",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(16f),
                    lineHeight = scaledSp(28f),
                    fontWeight = FontWeight.Bold
                )
            }

            if (!testResultSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SaadaColors.MutedSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = testResultSummary,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Preview(name = "Settings - Redmi Note 12", showBackground = true, widthDp = 393, heightDp = 851)
@Composable
private fun FamilySettingsPreview() {
    SaadaPhoneTheme(fontSize = AppFontSize.MEDIUM) {
        FamilySettingsScreen(
            uiState = SaadaUiState(config = AppConfig()),
            onBackToHome = {},
            onPickPhoto = {},
            onClearPhoto = {},
            onUpdateContact = { _, _, _, _ -> },
            onEnrollSample = { _, _, _ -> },
            onPlaySample = { _, _ -> },
            onClearSamples = {},
            onRecordConfirmation = {},
            onPlayConfirmation = {},
            onDeleteConfirmation = {},
            onUpdateCallMe = {},
            onUpdateVoiceSettings = {},
            onUpdateFontSize = {},
            onTestVoiceMatching = {},
            onStopRecording = {}
        )
    }
}
