package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.CarPaint
import com.example.game.HudSnapshot
import com.example.ui.theme.ApexRed
import com.example.ui.theme.CarbonBg
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceHigh
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudWhite
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.SignalAmber
import java.util.Locale

@Composable
fun MenuOverlay(
    hud: HudSnapshot,
    onStart: () -> Unit,
    onSelectPaint: (CarPaint) -> Unit,
    onCycleCamera: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to CarbonBg.copy(alpha = 0.62f),
                    0.35f to Color.Transparent,
                    0.65f to Color.Transparent,
                    1.0f to CarbonBg.copy(alpha = 0.86f),
                )
            )
    ) {
        // Top minimal utility bar (Best score chip + camera/audio icons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hud.bestScore > 0L) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CarbonSurface.copy(alpha = 0.78f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SignalAmber.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.label_best),
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalAmber,
                        )
                        Text(
                            text = String.format(Locale.US, "%,d", hud.bestScore),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = HudWhite,
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onCycleCamera,
                    modifier = Modifier.testTag("menu_camera_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = stringResource(R.string.action_camera),
                        tint = HudWhite,
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("menu_audio_button"),
                ) {
                    Icon(
                        imageVector = if (hud.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(if (hud.muted) R.string.action_audio_off else R.string.action_audio_on),
                        tint = HudWhite,
                    )
                }
            }
        }

        // Bold title anchored upper-center leaving the live 3D hero sports car completely unobstructed!
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "APEX RUN",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 44.sp,
                    letterSpacing = 3.sp,
                ),
                color = HudWhite,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.size(width = 24.dp, height = 2.dp).background(ApexRed))
                Text(
                    text = stringResource(R.string.game_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = NitroCyan,
                    letterSpacing = 2.2.sp,
                )
                Box(modifier = Modifier.size(width = 24.dp, height = 2.dp).background(ApexRed))
            }
        }

        // Bottom deck: live 3D car paint selector + bold RACE CTA
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "${stringResource(R.string.label_select_paint)} · ${hud.paint.label.uppercase(Locale.US)}",
                style = MaterialTheme.typography.labelSmall,
                color = HudMuted,
                letterSpacing = 1.8.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CarPaint.entries.forEach { paint ->
                    val selected = hud.paint == paint
                    val swatchColor = Color(paint.r, paint.g, paint.b)
                    Box(
                        modifier = Modifier
                            .testTag("paint_swatch_${paint.id}")
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clickable { onSelectPaint(paint) }
                            .semantics {
                                contentDescription = "${paint.label} paint"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (selected) 34.dp else 26.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) HudWhite else CarbonBorder,
                                    shape = CircleShape,
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onStart,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ApexRed, contentColor = HudWhite),
                modifier = Modifier
                    .testTag("start_game_button")
                    .fillMaxWidth()
                    .height(58.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_play),
                    style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.5.sp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.label_hint_controls),
                style = MaterialTheme.typography.labelSmall,
                color = HudMuted.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun PauseOverlay(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CarbonBg.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CarbonSurface.copy(alpha = 0.94f))
                .border(1.5.dp, CarbonBorder, RoundedCornerShape(22.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.label_paused),
                style = MaterialTheme.typography.displayMedium,
                color = HudWhite,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                StatChip(stringResource(R.string.label_score), String.format(Locale.US, "%,d", hud.score), NitroCyan)
                StatChip(stringResource(R.string.label_top_speed), "${hud.maxSpeedKmh}", SignalAmber)
            }
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onResume,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ApexRed, contentColor = HudWhite),
                modifier = Modifier
                    .testTag("resume_game_button")
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onRestart,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CarbonSurfaceHigh, contentColor = HudWhite),
                modifier = Modifier
                    .testTag("pause_restart_button")
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_restart), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    hud: HudSnapshot,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + scaleIn(initialScale = 0.9f, animationSpec = spring()),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CarbonBg.copy(alpha = 0.68f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CarbonSurface.copy(alpha = 0.95f))
                    .border(1.5.dp, ApexRed.copy(alpha = 0.72f), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.label_crashed),
                    style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 3.sp),
                    color = ApexRed,
                )
                if (hud.isNewRecord) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SignalAmber.copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SignalAmber),
                    ) {
                        Text(
                            text = stringResource(R.string.label_new_record),
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalAmber,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.label_score),
                    style = MaterialTheme.typography.labelSmall,
                    color = HudMuted,
                )
                Text(
                    text = String.format(Locale.US, "%,d", hud.score),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 38.sp,
                    ),
                    color = HudWhite,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatChip(
                        stringResource(R.string.label_best),
                        String.format(Locale.US, "%,d", hud.bestScore),
                        SignalAmber,
                    )
                    StatChip(
                        stringResource(R.string.label_distance),
                        String.format(Locale.US, "%.2f km", hud.distanceMeters / 1000f),
                        NitroCyan,
                    )
                    StatChip(
                        stringResource(R.string.label_top_speed),
                        "${hud.maxSpeedKmh}",
                        HudWhite,
                    )
                    StatChip(
                        stringResource(R.string.label_near_misses),
                        "${hud.nearMisses}",
                        ApexRed,
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onRestart,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexRed, contentColor = HudWhite),
                    modifier = Modifier
                        .testTag("restart_game_button")
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_restart),
                        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = HudMuted,
            fontSize = 9.sp,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold,
            ),
            color = valueColor,
        )
    }
}
