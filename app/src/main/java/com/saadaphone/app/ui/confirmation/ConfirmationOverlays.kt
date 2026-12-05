package com.saadaphone.app.ui.confirmation

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.saadaphone.app.data.model.FamilyContact
import com.saadaphone.app.ui.components.AudioLevelMeter
import com.saadaphone.app.ui.components.ElderlyActionButton
import com.saadaphone.app.ui.components.FamilyPhotoAvatar
import com.saadaphone.app.ui.theme.SaadaColors
import com.saadaphone.app.ui.theme.UrduNastaliqFontFamily
import com.saadaphone.app.ui.theme.scaledSp

/**
 * Confirmation screen shown before placing ANY outgoing phone call.
 * Uses calm navy framing, green strictly for Confirm, and red strictly for Cancel.
 */
@Composable
fun ConfirmCallScreen(
    contact: FamilyContact,
    isPlayingAudio: Boolean,
    fromVoiceMatch: Boolean,
    onReplayAudio: () -> Unit,
    onConfirmCall: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = if (contact.accentColorHex != 0L) Color(contact.accentColorHex) else SaadaColors.PrimaryNavy

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaadaColors.SoftBackground)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = SaadaColors.MutedSurface,
            border = BorderStroke(1.dp, SaadaColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (fromVoiceMatch) Icons.Rounded.Mic else Icons.Rounded.Call,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${contact.displayName} کو فون کریں؟",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(18f),
                    lineHeight = scaledSp(32f),
                    fontWeight = FontWeight.Bold,
                    color = SaadaColors.TextPrimary,
                    style = TextStyle(textDirection = TextDirection.ContentOrRtl)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                border = BorderStroke(5.dp, primary),
                shadowElevation = 6.dp,
                modifier = Modifier.size(190.dp)
            ) {
                FamilyPhotoAvatar(
                    photoPath = contact.photoPath,
                    displayName = contact.displayName,
                    accentColor = primary,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 84.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = contact.displayName,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(28f),
                lineHeight = scaledSp(48f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = contact.phoneNumber,
                fontSize = scaledSp(18f),
                fontWeight = FontWeight.Medium,
                color = SaadaColors.TextSecondary,
                textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.Ltr)
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onReplayAudio,
                shape = RoundedCornerShape(50),
                border = BorderStroke(2.dp, primary),
                modifier = Modifier.heightIn(min = 52.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPlayingAudio) "آواز چل رہی ہے..." else "دوبارہ سنیں",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(16f),
                    lineHeight = scaledSp(28f),
                    fontWeight = FontWeight.Bold,
                    color = primary,
                    style = TextStyle(textDirection = TextDirection.Rtl)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElderlyActionButton(
                text = "ہاں، فون ملائیں",
                icon = Icons.Rounded.Call,
                containerColor = SaadaColors.ConfirmGreen,
                onClick = onConfirmCall,
                height = 82.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_call_green_button")
            )

            ElderlyActionButton(
                text = "نہیں، بند کریں",
                icon = Icons.Rounded.Close,
                containerColor = SaadaColors.CancelRed,
                onClick = onCancel,
                height = 76.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_call_red_cancel")
            )
        }
    }
}

/**
 * Confirmation screen for the "Call Me" SMS feature.
 */
@Composable
fun ConfirmCallMeScreen(
    recipientName: String,
    recipientNumber: String,
    recipientPhotoPath: String?,
    messageText: String,
    isPlayingAudio: Boolean,
    onReplayAudio: () -> Unit,
    onConfirmOpenSms: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = SaadaColors.PrimaryNavy

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaadaColors.SoftBackground)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = SaadaColors.MutedSurface,
            border = BorderStroke(1.dp, SaadaColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "مجھے فون کریں (پیغام)",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(18f),
                    lineHeight = scaledSp(32f),
                    fontWeight = FontWeight.Bold,
                    color = SaadaColors.TextPrimary,
                    style = TextStyle(textDirection = TextDirection.Rtl)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                border = BorderStroke(4.dp, primary),
                shadowElevation = 5.dp,
                modifier = Modifier.size(144.dp)
            ) {
                FamilyPhotoAvatar(
                    photoPath = recipientPhotoPath,
                    displayName = recipientName,
                    accentColor = primary,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 64.dp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = recipientName,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(24f),
                lineHeight = scaledSp(42f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )
            Text(
                text = recipientNumber,
                fontSize = scaledSp(17f),
                color = SaadaColors.TextSecondary,
                style = TextStyle(textDirection = TextDirection.Ltr)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SaadaColors.CardSurface,
                border = BorderStroke(1.5.dp, primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "\"$messageText\"",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(18f),
                    lineHeight = scaledSp(32f),
                    fontWeight = FontWeight.SemiBold,
                    color = SaadaColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    style = TextStyle(textDirection = TextDirection.ContentOrRtl),
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onReplayAudio,
                shape = RoundedCornerShape(50),
                border = BorderStroke(2.dp, primary),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPlayingAudio) "آواز چل رہی ہے..." else "آواز سنیں",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(15.5f),
                    lineHeight = scaledSp(28f),
                    fontWeight = FontWeight.Bold,
                    color = primary,
                    style = TextStyle(textDirection = TextDirection.Rtl)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElderlyActionButton(
                text = "ہاں، پیغام کھولیں",
                icon = Icons.Rounded.CheckCircle,
                containerColor = SaadaColors.ConfirmGreen,
                onClick = onConfirmOpenSms,
                height = 82.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_sms_green_button")
            )

            ElderlyActionButton(
                text = "نہیں، بند کریں",
                icon = Icons.Rounded.Close,
                containerColor = SaadaColors.CancelRed,
                onClick = onCancel,
                height = 76.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_sms_red_cancel")
            )
        }
    }
}

@Composable
fun ListeningVoiceScreen(
    amplitude: Float,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaadaColors.SoftBackground)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(168.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(SaadaColors.SecondaryTeal.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = SaadaColors.SecondaryTeal,
                    modifier = Modifier.size(122.dp),
                    shadowElevation = 6.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "سن رہے ہیں",
                            tint = Color.White,
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "بولیں...",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(30f),
                lineHeight = scaledSp(50f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                style = TextStyle(textDirection = TextDirection.Rtl)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "مثال: \"دھی نوں فون لا\"",
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(18f),
                lineHeight = scaledSp(32f),
                color = SaadaColors.TextSecondary,
                textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )

            Spacer(modifier = Modifier.height(22.dp))

            AudioLevelMeter(
                level = amplitude,
                barColor = SaadaColors.SecondaryTeal,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        ElderlyActionButton(
            text = "بند کریں",
            icon = Icons.Rounded.Close,
            containerColor = SaadaColors.CancelRed,
            onClick = onCancel,
            height = 78.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun VoiceRetryScreen(
    titleSaraiki: String,
    guidanceSaraiki: String,
    onRetryMic: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaadaColors.SoftBackground)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = SaadaColors.MutedSurface,
                border = BorderStroke(2.dp, SaadaColors.SecondaryTeal.copy(alpha = 0.4f)),
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Hearing,
                        contentDescription = null,
                        tint = SaadaColors.SecondaryTeal,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = titleSaraiki,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(24f),
                lineHeight = scaledSp(42f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = guidanceSaraiki,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(18f),
                lineHeight = scaledSp(32f),
                color = SaadaColors.TextSecondary,
                textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElderlyActionButton(
                text = "دوبارہ بولیں",
                icon = Icons.Rounded.Mic,
                containerColor = SaadaColors.SecondaryTeal,
                onClick = onRetryMic,
                height = 82.dp,
                modifier = Modifier.fillMaxWidth()
            )

            ElderlyActionButton(
                text = "واپس جائیں",
                icon = Icons.Rounded.Close,
                containerColor = SaadaColors.CancelRed,
                onClick = onCancel,
                height = 76.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun WarningOrErrorScreen(
    titleSaraiki: String,
    messageSaraiki: String,
    detailEnglish: String,
    fallbackDialNumber: String?,
    onOpenDialerAnyway: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaadaColors.SoftBackground)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = SaadaColors.MutedSurface,
                border = BorderStroke(2.dp, SaadaColors.PrimaryNavy.copy(alpha = 0.35f)),
                modifier = Modifier.size(112.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = SaadaColors.PrimaryNavy,
                        modifier = Modifier.size(60.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = titleSaraiki,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(24f),
                lineHeight = scaledSp(42f),
                fontWeight = FontWeight.Bold,
                color = SaadaColors.TextPrimary,
                textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = messageSaraiki,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(18f),
                lineHeight = scaledSp(32f),
                color = SaadaColors.TextPrimary,
                textAlign = TextAlign.Center,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = detailEnglish,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!fallbackDialNumber.isNullOrBlank()) {
                Button(
                    onClick = { onOpenDialerAnyway(fallbackDialNumber) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 78.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SaadaColors.PrimaryNavy)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "ڈائلر کھولیں",
                        fontFamily = UrduNastaliqFontFamily,
                        fontSize = scaledSp(19f),
                        lineHeight = scaledSp(32f),
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )
                }
            }

            ElderlyActionButton(
                text = "بند کریں",
                icon = Icons.Rounded.Close,
                containerColor = SaadaColors.CancelRed,
                onClick = onDismiss,
                height = 78.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("error_dismiss_button")
            )
        }
    }
}
