package com.saadaphone.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MarkUnreadChatAlt
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.saadaphone.app.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saadaphone.app.data.model.AppFontSize
import com.saadaphone.app.data.model.FamilyContact
import com.saadaphone.app.data.model.defaultFamilyContacts
import com.saadaphone.app.ui.components.FamilyPhotoAvatar
import com.saadaphone.app.ui.components.FiveSecondSettingsTrigger
import com.saadaphone.app.ui.theme.SaadaColors
import com.saadaphone.app.ui.theme.SaadaPhoneTheme
import com.saadaphone.app.ui.theme.UrduNastaliqFontFamily
import com.saadaphone.app.ui.theme.scaledSp

/**
 * Full-screen, zero-scroll, calm high-contrast photo home screen designed for elderly users.
 * Balances the 4 family photo tiles so the bottom Call Me SMS and Voice controls are always
 * completely visible without clipping or scrolling across screen sizes and font scales.
 */
@Composable
fun HomeScreen(
    contacts: List<FamilyContact>,
    transientBanner: String?,
    holdDurationMs: Long = 5_000L,
    onFamilyTileClick: (FamilyContact) -> Unit,
    onCallMeClick: () -> Unit,
    onMicClick: () -> Unit,
    onOpenSettingsUnlocked: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeContacts = (0..3).map { idx ->
        contacts.getOrNull(idx) ?: defaultFamilyContacts()[idx]
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaadaColors.SoftBackground)
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact header with calm app identity and discreet hold-time Family Settings trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = SaadaColors.PrimaryNavy,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "سادہ فون",
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(19f),
                    lineHeight = scaledSp(32f),
                    fontWeight = FontWeight.Bold,
                    color = SaadaColors.TextPrimary,
                    style = TextStyle(textDirection = TextDirection.Rtl)
                )
            }

            FiveSecondSettingsTrigger(
                onUnlocked = onOpenSettingsUnlocked,
                holdDurationMs = holdDurationMs
            )
        }

        AnimatedVisibility(visible = !transientBanner.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SaadaColors.CardSurface,
                border = BorderStroke(1.5.dp, SaadaColors.PrimaryNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = transientBanner.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissBanner) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "بند کریں",
                            tint = SaadaColors.TextPrimary
                        )
                    }
                }
            }
        }

        // Slightly compact 2x2 Family Photo Grid (~65% of remaining height) so bottom buttons
        // always remain generously sized and fully legible at every font scale.
        Column(
            modifier = Modifier
                .weight(0.82f)
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FamilyPhotoTile(
                    contact = safeContacts[0],
                    onClick = { onFamilyTileClick(safeContacts[0]) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                FamilyPhotoTile(
                    contact = safeContacts[1],
                    onClick = { onFamilyTileClick(safeContacts[1]) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FamilyPhotoTile(
                    contact = safeContacts[2],
                    onClick = { onFamilyTileClick(safeContacts[2]) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                FamilyPhotoTile(
                    contact = safeContacts[3],
                    onClick = { onFamilyTileClick(safeContacts[3]) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Bottom Action Bar: Full-visibility Call Me SMS & Microphone controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 118.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomePrimaryControlButton(
                labelUrdu = "مجھے فون کریں",
                labelSubtitle = "SMS / Call Me",
                icon = Icons.Rounded.MarkUnreadChatAlt,
                containerColor = Color(0xFF1565C0),
                onClick = onCallMeClick,
                testTag = "home_call_me_button",
                modifier = Modifier.weight(1f)
            )

            HomePrimaryControlButton(
                labelUrdu = "آواز کمانڈ",
                labelSubtitle = "بولیں (مائیک)",
                icon = Icons.Rounded.Mic,
                containerColor = Color(0xFF00838F),
                onClick = onMicClick,
                testTag = "home_mic_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FamilyPhotoTile(
    contact: FamilyContact,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tilePrimary = if (contact.accentColorHex != 0L) Color(contact.accentColorHex) else SaadaColors.PrimaryNavy
    Card(
        modifier = modifier
            .testTag("family_tile_${contact.slotIndex}")
            .semantics {
                contentDescription = contact.displayName
                role = Role.Button
            }
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SaadaColors.CardSurface),
        border = BorderStroke(2.dp, tilePrimary.copy(alpha = 0.75f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                FamilyPhotoAvatar(
                    photoPath = contact.photoPath,
                    displayName = contact.displayName,
                    accentColor = tilePrimary,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 50.dp
                )

                // Calm status badge (navy for ready, neutral slate for missing number)
                Surface(
                    shape = CircleShape,
                    color = if (contact.hasPhoneNumber) tilePrimary else SaadaColors.NeutralSlate,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(30.dp),
                    shadowElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (contact.hasPhoneNumber) Icons.Rounded.Call else Icons.Rounded.PhoneDisabled,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Surface(
                color = tilePrimary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = contact.displayName,
                    color = Color.White,
                    fontFamily = UrduNastaliqFontFamily,
                    fontSize = scaledSp(18f),
                    lineHeight = scaledSp(30f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TextStyle(textDirection = TextDirection.ContentOrRtl),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun HomePrimaryControlButton(
    labelUrdu: String,
    labelSubtitle: String,
    icon: ImageVector,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .testTag(testTag)
            .heightIn(min = 118.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "$labelUrdu $labelSubtitle"
                role = Role.Button
            },
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.20f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = labelUrdu,
                color = Color.White,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(16.5f),
                lineHeight = scaledSp(28f),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )
            Text(
                text = labelSubtitle,
                color = Color.White.copy(alpha = 0.90f),
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(13f),
                lineHeight = scaledSp(22f),
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.ContentOrRtl)
            )
        }
    }
}

@Preview(name = "Redmi Note 12 - Medium Font", showBackground = true, widthDp = 393, heightDp = 851)
@Composable
private fun HomeScreenRedmiPreview() {
    SaadaPhoneTheme(fontSize = AppFontSize.MEDIUM) {
        HomeScreen(
            contacts = defaultFamilyContacts().mapIndexed { index, contact ->
                if (index == 0) contact.copy(phoneNumber = "+923001234567") else contact
            },
            transientBanner = null,
            onFamilyTileClick = {},
            onCallMeClick = {},
            onMicClick = {},
            onOpenSettingsUnlocked = {},
            onDismissBanner = {}
        )
    }
}

@Preview(name = "Compact Phone - Large Font", showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun HomeScreenLargeFontPreview() {
    SaadaPhoneTheme(fontSize = AppFontSize.LARGE) {
        HomeScreen(
            contacts = defaultFamilyContacts().mapIndexed { index, contact ->
                if (index == 0) contact.copy(phoneNumber = "+923001234567") else contact
            },
            transientBanner = null,
            onFamilyTileClick = {},
            onCallMeClick = {},
            onMicClick = {},
            onOpenSettingsUnlocked = {},
            onDismissBanner = {}
        )
    }
}
