package com.saadaphone.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.saadaphone.app.ui.theme.SaadaColors
import com.saadaphone.app.ui.theme.UrduNastaliqFontFamily
import com.saadaphone.app.ui.theme.scaledSp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil

/**
 * Loads a locally stored photograph from disk off the main thread, falling back to a calm,
 * high-contrast person avatar if no photograph is configured yet.
 */
@Composable
fun FamilyPhotoAvatar(
    photoPath: String?,
    displayName: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 56.dp
) {
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoPath) {
        value = if (photoPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(photoPath)
                    if (file.exists() && file.length() > 0L) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else {
                        null
                    }
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier.background(SaadaColors.MutedSurface),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = imageBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .size(iconSize * 1.38f)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = displayName,
                    tint = accentColor,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/**
 * Compact settings trigger requiring a continuous hold (default 5 seconds).
 * While pressed, shows an offset, high-contrast circular countdown ring so the user's
 * finger never covers the circle or hides the remaining timer seconds.
 */
@Composable
fun FiveSecondSettingsTrigger(
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMs: Long = 5_000L
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var remainingMs by remember(holdDurationMs) { mutableLongStateOf(holdDurationMs) }

    LaunchedEffect(isHolding, holdDurationMs) {
        if (!isHolding) {
            progress = 0f
            remainingMs = holdDurationMs
            return@LaunchedEffect
        }
        val stepMs = 50L
        var elapsed = 0L
        remainingMs = holdDurationMs
        while (isHolding && elapsed < holdDurationMs) {
            delay(stepMs)
            elapsed += stepMs
            remainingMs = (holdDurationMs - elapsed).coerceAtLeast(0L)
            progress = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
        }
        if (isHolding && elapsed >= holdDurationMs) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isHolding = false
            progress = 0f
            remainingMs = holdDurationMs
            onUnlocked()
        }
    }

    Box(
        modifier = modifier
            .size(40.dp)
            .testTag("settings_hold_trigger")
            .semantics {
                contentDescription = "ترتیبات کھولنے کے لیے دبائے رکھیں"
                role = Role.Button
            }
            .pointerInput(holdDurationMs) {
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        tryAwaitRelease()
                        isHolding = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = if (isHolding) SaadaColors.PrimaryNavy else SaadaColors.CardSurface,
            border = BorderStroke(
                width = 1.5.dp,
                color = if (isHolding) SaadaColors.PrimaryNavy else SaadaColors.BorderSubtle
            ),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = if (isHolding) Color.White else SaadaColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (isHolding) {
            val offsetX = with(density) { (-95).dp.roundToPx() }
            val offsetY = with(density) { 54.dp.roundToPx() }
            val secondsLeft = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)

            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(offsetX, offsetY),
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SaadaColors.CardSurface,
                    border = BorderStroke(2.5.dp, SaadaColors.PrimaryNavy),
                    shadowElevation = 10.dp,
                    modifier = Modifier.widthIn(min = 180.dp, max = 220.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(80.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = SaadaColors.MutedSurface,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = SaadaColors.PrimaryNavy,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${secondsLeft}s",
                                color = SaadaColors.PrimaryNavy,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ترتیبات کھولنے کے لیے دبائے رکھیں",
                            fontFamily = UrduNastaliqFontFamily,
                            fontSize = scaledSp(14f),
                            lineHeight = scaledSp(25f),
                            fontWeight = FontWeight.Bold,
                            color = SaadaColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AudioLevelMeter(
    level: Float,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedLevel by animateFloatAsState(
        targetValue = level.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 80),
        label = "audioLevel"
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp),
        shape = RoundedCornerShape(7.dp),
        color = barColor.copy(alpha = 0.16f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedLevel)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
fun ElderlyActionButton(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White,
    height: Dp = 76.dp
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = height),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                fontFamily = UrduNastaliqFontFamily,
                fontSize = scaledSp(19f),
                lineHeight = scaledSp(32f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(
                    textDirection = TextDirection.ContentOrRtl
                )
            )
        }
    }
}
