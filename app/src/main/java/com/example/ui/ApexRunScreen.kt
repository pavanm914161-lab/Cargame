package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.ApexRunViewModel
import com.example.game.GamePhase
import com.example.game.HudSnapshot
import com.example.gl.CityHighwayRenderer
import com.example.ui.theme.ApexRed
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudWhite
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import java.util.Locale

@Composable
fun ApexRunScreen(
    viewModel: ApexRunViewModel,
    modifier: Modifier = Modifier,
) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glSurfaceView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(
                CityHighwayRenderer(
                    world = viewModel.world,
                    input = viewModel.input,
                    onHudUpdate = { snapshot ->
                        viewModel.onHudSnapshotFromGl(snapshot)
                    }
                )
            )
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glSurfaceView.onResume()
                    viewModel.audio.start()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.clearInputs()
                    viewModel.audio.stop()
                    glSurfaceView.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.clearInputs()
            viewModel.audio.stop()
            glSurfaceView.onPause()
        }
    }

    // Back button pauses active game cleanly
    BackHandler(enabled = hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.PAUSED) {
        viewModel.togglePause()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed live 3D OpenGL ES 2.0 city highway & sculpted sports car
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_gl_surface"),
        )

        // Speed wind-lines during nitro/high speed + crimson collision vignette
        SpeedAndImpactFxOverlay(
            speedRatio = hud.speedRatio,
            nitroActive = hud.nitroActive,
            crashFlashAlpha = hud.crashFlashAlpha,
        )

        // Safe-area overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            when (hud.phase) {
                GamePhase.MENU -> MenuOverlay(
                    hud = hud,
                    onStart = { viewModel.startRace() },
                    onSelectPaint = { viewModel.selectPaint(it) },
                    onCycleCamera = { viewModel.cycleCamera() },
                    onToggleMute = { viewModel.toggleMute() },
                )

                GamePhase.PLAYING -> ActiveRacingHud(
                    hud = hud,
                    onSteerLeft = { viewModel.input.steerLeft = it },
                    onSteerRight = { viewModel.input.steerRight = it },
                    onGas = { viewModel.input.gas = it },
                    onBrake = { viewModel.input.brake = it },
                    onNitro = { viewModel.input.nitro = it },
                    onPause = { viewModel.togglePause() },
                    onRestart = { viewModel.startRace() },
                    onCycleCamera = { viewModel.cycleCamera() },
                    onToggleMute = { viewModel.toggleMute() },
                )

                GamePhase.PAUSED -> {
                    ActiveTopBar(
                        hud = hud,
                        onPause = { viewModel.togglePause() },
                        onRestart = { viewModel.startRace() },
                        onCycleCamera = { viewModel.cycleCamera() },
                        onToggleMute = { viewModel.toggleMute() },
                    )
                    PauseOverlay(
                        hud = hud,
                        onResume = { viewModel.togglePause() },
                        onRestart = { viewModel.startRace() },
                    )
                }

                GamePhase.GAME_OVER -> GameOverOverlay(
                    hud = hud,
                    onRestart = { viewModel.startRace() },
                )
            }
        }
    }
}

@Composable
private fun ActiveRacingHud(
    hud: HudSnapshot,
    onSteerLeft: (Boolean) -> Unit,
    onSteerRight: (Boolean) -> Unit,
    onGas: (Boolean) -> Unit,
    onBrake: (Boolean) -> Unit,
    onNitro: (Boolean) -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    onCycleCamera: () -> Unit,
    onToggleMute: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight

        // Top score, health, and utility buttons
        ActiveTopBar(
            hud = hud,
            onPause = onPause,
            onRestart = onRestart,
            onCycleCamera = onCycleCamera,
            onToggleMute = onToggleMute,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Dynamic event popup (Near Miss combo / Nitro Pickup / Impact)
        AnimatedVisibility(
            visible = hud.popupLabel.isNotEmpty(),
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isLandscape) 64.dp else 94.dp),
        ) {
            val popupColor = when {
                hud.popupLabel.contains("IMPACT") -> ApexRed
                hud.popupLabel.contains("NITRO") -> NitroCyan
                else -> SignalAmber
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarbonSurface.copy(alpha = 0.85f))
                    .border(1.2.dp, popupColor, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = hud.popupLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = popupColor,
                )
            }
        }

        // Bottom ergonomic multi-touch control deck + speedometer
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HoldControlButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        label = "LEFT",
                        contentDesc = stringResource(R.string.action_steer_left),
                        testTag = "steer_left_button",
                        accentColor = NitroCyan,
                        sizeWidth = 78.dp,
                        sizeHeight = 78.dp,
                        onHoldChange = onSteerLeft,
                    )
                    HoldControlButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        label = "RIGHT",
                        contentDesc = stringResource(R.string.action_steer_right),
                        testTag = "steer_right_button",
                        accentColor = NitroCyan,
                        sizeWidth = 78.dp,
                        sizeHeight = 78.dp,
                        onHoldChange = onSteerRight,
                    )
                }

                SpeedometerCluster(
                    speedKmh = hud.speedKmh,
                    rpmRatio = hud.rpmRatio,
                    gear = hud.gear,
                    nitro = hud.nitro,
                    nitroActive = hud.nitroActive,
                    modifier = Modifier.padding(bottom = 2.dp),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HoldControlButton(
                        icon = Icons.Rounded.Bolt,
                        label = "NITRO",
                        contentDesc = stringResource(R.string.action_nitro),
                        testTag = "nitro_button",
                        accentColor = NitroCyan,
                        isActiveHighlight = hud.nitroActive || hud.nitro > 0.98f,
                        enabled = hud.nitro > 0.04f,
                        sizeWidth = 68.dp,
                        sizeHeight = 68.dp,
                        onHoldChange = onNitro,
                    )
                    HoldControlButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        label = "BRAKE",
                        contentDesc = stringResource(R.string.action_brake),
                        testTag = "brake_button",
                        accentColor = ApexRed,
                        sizeWidth = 68.dp,
                        sizeHeight = 68.dp,
                        onHoldChange = onBrake,
                    )
                    HoldControlButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        label = "GAS",
                        contentDesc = stringResource(R.string.action_gas),
                        testTag = "gas_button",
                        accentColor = SignalGreen,
                        sizeWidth = 78.dp,
                        sizeHeight = 86.dp,
                        onHoldChange = onGas,
                    )
                }
            }
        } else {
            // Portrait thumb-friendly control layout (leaves generous 3D highway sightline!)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    SpeedometerCluster(
                        speedKmh = hud.speedKmh,
                        rpmRatio = hud.rpmRatio,
                        gear = hud.gear,
                        nitro = hud.nitro,
                        nitroActive = hud.nitroActive,
                    )
                    HoldControlButton(
                        icon = Icons.Rounded.Bolt,
                        label = "NITRO",
                        contentDesc = stringResource(R.string.action_nitro),
                        testTag = "nitro_button",
                        accentColor = NitroCyan,
                        isActiveHighlight = hud.nitroActive || hud.nitro > 0.98f,
                        enabled = hud.nitro > 0.04f,
                        sizeWidth = 86.dp,
                        sizeHeight = 62.dp,
                        onHoldChange = onNitro,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HoldControlButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            label = "LEFT",
                            contentDesc = stringResource(R.string.action_steer_left),
                            testTag = "steer_left_button",
                            accentColor = NitroCyan,
                            sizeWidth = 80.dp,
                            sizeHeight = 76.dp,
                            onHoldChange = onSteerLeft,
                        )
                        HoldControlButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            label = "RIGHT",
                            contentDesc = stringResource(R.string.action_steer_right),
                            testTag = "steer_right_button",
                            accentColor = NitroCyan,
                            sizeWidth = 80.dp,
                            sizeHeight = 76.dp,
                            onHoldChange = onSteerRight,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HoldControlButton(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            label = "BRAKE",
                            contentDesc = stringResource(R.string.action_brake),
                            testTag = "brake_button",
                            accentColor = ApexRed,
                            sizeWidth = 72.dp,
                            sizeHeight = 76.dp,
                            onHoldChange = onBrake,
                        )
                        HoldControlButton(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            label = "GAS",
                            contentDesc = stringResource(R.string.action_gas),
                            testTag = "gas_button",
                            accentColor = SignalGreen,
                            sizeWidth = 82.dp,
                            sizeHeight = 76.dp,
                            onHoldChange = onGas,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTopBar(
    hud: HudSnapshot,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    onCycleCamera: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        // Score & hull integrity cluster
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(CarbonSurface.copy(alpha = 0.72f))
                .border(1.dp, CarbonBorder.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .testTag("score_card"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.label_score),
                    style = MaterialTheme.typography.labelSmall,
                    color = HudMuted,
                )
                if (hud.comboCount > 1) {
                    Text(
                        text = "×${hud.comboCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalAmber,
                    )
                }
            }
            Text(
                text = String.format(Locale.US, "%,d", hud.score),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                ),
                color = if (hud.nitroActive) NitroCyan else HudWhite,
            )
            Spacer(modifier = Modifier.height(4.dp))
            HealthPips(health = hud.health, maxHealth = hud.maxHealth)
        }

        // Utility buttons (Camera, Mute, Quick Restart, Pause) — all full 48dp touch targets!
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(CarbonSurface.copy(alpha = 0.68f))
                .border(1.dp, CarbonBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCycleCamera, modifier = Modifier.testTag("camera_toggle_button")) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = stringResource(R.string.action_camera),
                    tint = HudWhite,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onToggleMute, modifier = Modifier.testTag("audio_toggle_button")) {
                Icon(
                    imageVector = if (hud.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(if (hud.muted) R.string.action_audio_off else R.string.action_audio_on),
                    tint = HudWhite,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onRestart, modifier = Modifier.testTag("quick_restart_button")) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_restart),
                    tint = HudWhite,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onPause, modifier = Modifier.testTag("pause_button")) {
                Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = stringResource(R.string.action_pause),
                    tint = HudWhite,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
