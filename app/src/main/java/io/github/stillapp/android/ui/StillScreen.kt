// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stillapp.android.BuildConfig
import io.github.stillapp.android.Engine
import io.github.stillapp.android.MainActivity
import io.github.stillapp.android.Pairing
import io.github.stillapp.android.R
import io.github.stillapp.android.Updater
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.IconButton
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge

private val CardShape = RoundedCornerShape(24.dp)

@Composable
fun StillScreen(
    engine: Engine,
    setup: MainActivity.Setup,
    onGrantAccess: () -> Unit,
    onBattery: () -> Unit,
    onUseShizuku: () -> Unit,
    onUseRoot: () -> Unit,
    onOpenSpotifyStore: () -> Unit,
    onOpenDeviceInfo: () -> Unit,
    onStartPairing: () -> Unit,
    onReconnect: () -> Unit,
    onStopHelper: () -> Unit,
    onAutoRestart: (Boolean) -> Unit,
    onOpenAppInfo: () -> Unit,
    onRefresh: () -> Unit,
) {
    val ui by engine.ui.collectAsStateWithLifecycle()
    val pairing by Pairing.step.collectAsStateWithLifecycle()
    LaunchedEffect(pairing) { if (pairing == Pairing.Step.DONE) onRefresh() }
    val log by engine.log.entries.collectAsStateWithLifecycle()
    val today = remember(ui.last, ui.muted, log.size) { engine.settings.today() }
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    // The test button and the activity log exist for testing and support only:
    // they are not part of the published app at all.
    val tools = BuildConfig.DEBUG
    val update by Updater.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var info by rememberSaveable { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Tone.Ground)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Header(
                Modifier.reveal(0),
                newVersion = update is Updater.State.Available,
                onInfo = { info = true },
            )
            UpdateBanner(update, onUpdate = { Updater.update(context) })

            SetupGuide(
                Modifier.reveal(1), setup, pairing, onGrantAccess, onBattery, onUseShizuku, onUseRoot, onOpenSpotifyStore,
                onOpenDeviceInfo, onStartPairing, onReconnect, onOpenAppInfo,
            )

            // What Spotify is playing comes first: seeing it is what makes Still believable.
            NowCard(ui, setup, today.skipped, today.muted, Modifier.reveal(2))
            Spacer(Modifier.height(14.dp))
            MainSwitch(on = ui.enabled, modifier = Modifier.reveal(3)) {
                view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= 34) {
                        if (it) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
                    } else HapticFeedbackConstants.CONTEXT_CLICK,
                )
                engine.setEnabled(it)
            }

            // Always visible while Still's helper runs: what it is, and a way to stop it.
            AnimatedVisibility(setup.helper, enter = fadeIn(), exit = fadeOut()) {
                HelperCard(setup.autoRestart, onStop = onStopHelper, onAutoRestart = onAutoRestart, modifier = Modifier.padding(top = 14.dp))
            }

            if (tools) {
                HorizontalDivider(Modifier.padding(top = 28.dp, bottom = 16.dp), color = Tone.Line)
                if (setup.shell != null) {
                    OutlinedButton(
                        onClick = engine::testRestart,
                        enabled = !ui.busy,
                        border = BorderStroke(1.dp, Tone.Line),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.test_skip), color = Tone.Text) }
                    Spacer(Modifier.height(8.dp))
                }
                LogPanel(log, onClear = engine.log::clear)
            }
            Spacer(Modifier.height(28.dp))
        }
    }
    if (info) {
        InfoSheet(
            update = update,
            onCheck = { Updater.check(context) },
            onUpdate = { Updater.update(context) },
            onDismiss = { info = false },
        )
    }
}

// ---- header ------------------------------------------------------------------------------

@Composable
private fun Header(modifier: Modifier, newVersion: Boolean, onInfo: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Mark(Modifier.size(30.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            color = Tone.Text,
            modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
        )
        IconButton(onClick = onInfo) {
            BadgedBox(badge = { if (newVersion) Badge(containerColor = Tone.Green) }) {
                Icon(Icons.Outlined.Info, stringResource(R.string.info), tint = Tone.Muted)
            }
        }
    }
}

/** Still's mark: an open green ring (the music going on) around a short red line (the cut). */
@Composable
fun Mark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.minDimension * 0.11f
        val r = size.minDimension / 2f - w
        val c = Offset(size.width / 2f, size.height / 2f + w * 0.35f)
        drawArc(
            Tone.Green, startAngle = -50f, sweepAngle = 280f, useCenter = false,
            topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
            style = Stroke(w, cap = StrokeCap.Round),
        )
        drawLine(Tone.Red, Offset(c.x, c.y - r - w * 0.4f), Offset(c.x, c.y - r * 0.05f), w, StrokeCap.Round)
    }
}

// ---- main switch -------------------------------------------------------------------------

@Composable
private fun MainSwitch(on: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    val bg by animateColorAsState(if (on) Tone.Green else Tone.CardHigh, tween(300, easing = Settle), label = "bar")
    val fg by animateColorAsState(if (on) Tone.OnGreen else Tone.Text, tween(300, easing = Settle), label = "barText")
    val src = remember { MutableInteractionSource() }
    Row(
        modifier
            .pressScale(src, 0.97f)
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(42.dp))
            .background(bg)
            .toggleable(value = on, interactionSource = src, indication = LocalIndication.current, role = Role.Switch, onValueChange = onChange)
            .padding(start = 26.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The second line says the one thing people get wrong: nothing has to be pressed per ad.
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                stringResource(if (on) R.string.chip_on else R.string.chip_off),
                style = MaterialTheme.typography.titleLarge,
                color = fg,
            )
            Text(
                stringResource(if (on) R.string.switch_on_sub else R.string.switch_off_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = fg.copy(alpha = 0.78f),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Switch(
            checked = on,
            onCheckedChange = null,
            thumbContent = if (on) {
                { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
            } else null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedIconColor = Tone.OnGreen,
                checkedTrackColor = Tone.OnGreen,
                checkedBorderColor = Tone.OnGreen,
                uncheckedThumbColor = Tone.Muted,
                uncheckedTrackColor = Tone.Ground,
                uncheckedBorderColor = Tone.Muted,
            ),
        )
    }
}

// ---- what is playing ---------------------------------------------------------------------

private enum class Chip { NONE, LISTENING, AD, MUTED, SKIPPING }

@Composable
private fun NowCard(ui: Engine.Ui, setup: MainActivity.Setup, skipped: Int, muted: Int, modifier: Modifier) {
    val ctx = LocalContext.current
    val track = ui.title?.takeIf { ui.spotifySession }
    val spotify = "Spotify"
    val (icon, title, chip) = when {
        !setup.spotify -> Triple(Icons.Rounded.MusicOff, stringResource(R.string.status_no_spotify), Chip.NONE)
        !setup.access -> Triple(Icons.Rounded.MusicOff, stringResource(R.string.status_needs_access), Chip.NONE)
        !ui.enabled -> Triple(Icons.Rounded.MusicOff, track ?: spotify, Chip.NONE)
        ui.busy -> Triple(Icons.Rounded.Campaign, stringResource(R.string.chip_ad), Chip.SKIPPING)
        ui.ad -> Triple(Icons.Rounded.Campaign, stringResource(R.string.chip_ad), if (ui.muted) Chip.MUTED else Chip.AD)
        ui.playing -> Triple(Icons.Rounded.MusicNote, track ?: spotify, Chip.LISTENING)
        else -> Triple(Icons.Rounded.MusicNote, stringResource(R.string.waiting_short), Chip.NONE)
    }
    val adLike = chip == Chip.AD || chip == Chip.MUTED || chip == Chip.SKIPPING
    val tint = when {
        adLike -> Tone.Red
        chip == Chip.LISTENING -> Tone.Green
        else -> Tone.Muted
    }
    val art = ui.art?.takeIf { ui.spotifySession && !adLike && setup.access }
    // The card takes a little of the cover's colour, the way music apps do.
    val cover by produceState<Color?>(null, art) {
        value = art?.let { a ->
            withContext(Dispatchers.Default) {
                val p = Palette.from(a).maximumColorCount(16).generate()
                (p.vibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch)?.rgb?.let { Color(it) }
            }
        }
    }
    val wash = when {
        adLike -> lerp(Tone.Card, Tone.Red, 0.30f)
        !ui.enabled -> Tone.Card
        cover != null -> lerp(Tone.Card, cover!!, 0.42f)
        chip == Chip.LISTENING -> lerp(Tone.Card, Tone.Green, 0.22f)
        else -> Tone.Card
    }
    val top by animateColorAsState(wash, tween(700, easing = Settle), label = "wash")
    val src = remember { MutableInteractionSource() }
    val openLabel = stringResource(R.string.open_spotify)
    Column(
        modifier
            .pressScale(src, 0.98f)
            .fillMaxWidth()
            .clip(CardShape)
            .background(Brush.verticalGradient(listOf(top, Tone.Card)))
            .clickable(src, LocalIndication.current, enabled = setup.spotify, onClickLabel = openLabel) {
                ctx.packageManager.getLaunchIntentForPackage(SPOTIFY)?.let {
                    ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .animateContentSize(tween(300, easing = Settle))
            .padding(18.dp),
    ) {
        // Top: the state in words, and the way into Spotify.
        Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
            Crossfade(chip, animationSpec = tween(250), label = "chip", modifier = Modifier.weight(1f)) { c ->
                when (c) {
                    Chip.NONE -> {}
                    Chip.LISTENING -> StateChip(stringResource(R.string.status_listening), Tone.Green, Tone.GreenSoft)
                    Chip.AD -> StateChip(stringResource(R.string.chip_ad), Tone.Red, Tone.RedSoft)
                    Chip.MUTED -> StateChip(stringResource(R.string.chip_muted), Tone.Red, Tone.RedSoft)
                    Chip.SKIPPING -> StateChip(stringResource(R.string.chip_skipping), Tone.Red, Tone.RedSoft)
                }
            }
            if (setup.spotify) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = Tone.Muted, modifier = Modifier.size(20.dp))
            }
        }
        // Middle: the cover, big, the way a music player shows it.
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 18.dp), contentAlignment = Alignment.Center) {
            // Big in portrait, but never taller than about a third of the screen (landscape, small phones).
            val cap = minOf(320, (LocalConfiguration.current.screenHeightDp * 0.36f).toInt()).dp
            Cover(art, icon, tint, dim = !ui.enabled, Modifier.size(minOf(maxWidth * 0.82f, cap)))
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = Tone.Text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        val sub = when {
            adLike -> spotify
            track != null && title == track -> ui.artist?.takeIf { it.isNotBlank() } ?: spotify
            else -> null
        }
        if (sub != null) {
            Text(
                sub,
                style = MaterialTheme.typography.bodyLarge,
                color = Tone.Muted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
        // Bottom: what Still has done today, counted for real.
        HorizontalDivider(Modifier.padding(top = 18.dp, bottom = 14.dp), color = Tone.Line)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Equalizer(
                color = if (adLike) Tone.Red else if (chip == Chip.LISTENING) Tone.Green else Tone.Line,
                moving = chip == Chip.LISTENING || chip == Chip.SKIPPING,
                modifier = Modifier.size(width = 22.dp, height = 16.dp),
            )
            Today(skipped, muted, ui.enabled, Modifier.weight(1f).padding(start = 12.dp))
        }
        AnimatedVisibility(chip == Chip.SKIPPING) {
            LinearProgressIndicator(
                color = Tone.Red,
                trackColor = Tone.CardHigh,
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            )
        }
    }
}

private const val SPOTIFY = "com.spotify.music"

/** The cover from Spotify when there is one, otherwise an icon tile; grey while Still is off. */
@Composable
private fun Cover(art: Bitmap?, icon: ImageVector, tint: Color, dim: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Crossfade(art to icon, animationSpec = tween(350), label = "cover", modifier = modifier) { (bmp, ic) ->
        Box(
            Modifier.fillMaxSize().clip(shape).background(Tone.CardHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) {
                val image = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (dim) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                    alpha = if (dim) 0.6f else 1f,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(ic, null, tint = tint, modifier = Modifier.size(64.dp))
            }
        }
    }
}

@Composable
private fun StateChip(text: String, fg: Color, bg: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(start = 9.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

// ---- today -------------------------------------------------------------------------------

/** "27 ads skipped today", with the number rolling in as it grows; mutes only when there were some. */
@Composable
private fun Today(skipped: Int, muted: Int, on: Boolean, modifier: Modifier) {
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            skipped,
            transitionSpec = {
                (slideInVertically(tween(380, easing = Settle)) { it } + fadeIn(tween(200)))
                    .togetherWith(slideOutVertically(tween(380, easing = Settle)) { -it } + fadeOut(tween(160)))
            },
            label = "count",
        ) {
            Text(
                it.toString(),
                style = MaterialTheme.typography.titleLarge,
                color = if (on && it > 0) Tone.Green else Tone.Text,
            )
        }
        val label = pluralStringResource(R.plurals.skipped_short, skipped) +
            if (muted > 0) " · $muted " + pluralStringResource(R.plurals.muted_short, muted) else ""
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = Tone.Muted,
            maxLines = 2,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

// ---- setup: what is left, one thing to do ------------------------------------------------

@Composable
private fun SetupGuide(
    modifier: Modifier,
    s: MainActivity.Setup,
    pairing: Pairing.Step,
    onGrantAccess: () -> Unit,
    onBattery: () -> Unit,
    onUseShizuku: () -> Unit,
    onUseRoot: () -> Unit,
    onOpenSpotifyStore: () -> Unit,
    onOpenDeviceInfo: () -> Unit,
    onStartPairing: () -> Unit,
    onReconnect: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    val skipReady = s.shell != null
    if (s.spotify && s.access && s.battery && skipReady) return
    val steps = listOf(
        stringResource(R.string.step_access) to s.access,
        stringResource(R.string.step_skip) to skipReady,
        stringResource(R.string.step_battery) to s.battery,
    )
    val left = steps.count { !it.second }
    val current = steps.indexOfFirst { !it.second }.takeIf { it >= 0 }
    Column(modifier) {

    if (left > 0) {
        Text(
            pluralStringResource(R.plurals.steps_left, left, left),
            style = MaterialTheme.typography.headlineSmall,
            color = Tone.Text,
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp).semantics { heading() },
        )
    }
    if (!s.spotify) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tone.Card).padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.setup_spotify), style = MaterialTheme.typography.bodyLarge, color = Tone.Text, modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenSpotifyStore) { Text(stringResource(R.string.action_install), color = Tone.Green) }
        }
        Spacer(Modifier.height(10.dp))
    }
    steps.forEachIndexed { i, (label, done) ->
        if (i == current) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(Tone.Card)
                    .border(2.dp, Tone.Green, CardShape)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepDot(i, done = false, current = true)
                    Text(label, style = MaterialTheme.typography.titleMedium, color = Tone.Text, modifier = Modifier.padding(start = 14.dp))
                }
                Column(Modifier.padding(start = 50.dp, top = 12.dp)) {
                    when (i) {
                        0 -> {
                            if (s.restricted) Hint(stringResource(R.string.restricted_hint))
                            PrimaryButton(R.string.action_allow, onGrantAccess)
                            if (s.restricted) {
                                Spacer(Modifier.height(10.dp))
                                SecondaryButton(R.string.action_app_info, onOpenAppInfo, Modifier.fillMaxWidth())
                            }
                        }
                        1 -> SkipStep(s, pairing, onOpenDeviceInfo, onStartPairing, onReconnect, onUseShizuku, onUseRoot)
                        else -> PrimaryButton(R.string.action_allow, onBattery)
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tone.Card).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepDot(i, done = done, current = false)
                Text(label, style = MaterialTheme.typography.bodyLarge, color = Tone.Muted, modifier = Modifier.padding(start = 14.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun StepDot(i: Int, done: Boolean, current: Boolean) {
    val bg = if (done || current) Tone.Green else Tone.CardHigh
    Box(Modifier.size(36.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (done) Icon(Icons.Rounded.Check, null, tint = Tone.OnGreen, modifier = Modifier.size(22.dp))
        else Text((i + 1).toString(), style = MaterialTheme.typography.titleMedium, color = if (current) Tone.OnGreen else Tone.Muted)
    }
}

@Composable
private fun PrimaryButton(text: Int, onClick: () -> Unit, enabled: Boolean = true, icon: ImageVector? = null) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Tone.Green, contentColor = Tone.OnGreen),
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(stringResource(text), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SecondaryButton(text: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, Tone.Muted),
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) { Text(stringResource(text), color = Tone.Text) }
}

@Composable
private fun SkipStep(
    s: MainActivity.Setup,
    pairing: Pairing.Step,
    onOpenDeviceInfo: () -> Unit,
    onStartPairing: () -> Unit,
    onReconnect: () -> Unit,
    onUseShizuku: () -> Unit,
    onUseRoot: () -> Unit,
) {
    var others by remember { mutableStateOf(!s.wirelessSupported) }
    if (s.wirelessSupported) {
        when {
            s.paired -> {
                Hint(stringResource(R.string.guide_paired_off_short))
                PrimaryButton(R.string.action_reconnect, onReconnect)
                TextButton(onClick = onStartPairing) { Text(stringResource(R.string.action_pair_again), color = Tone.Green) }
            }
            !s.developerOptions -> {
                Hint(stringResource(R.string.guide_dev_short))
                PrimaryButton(R.string.action_open_settings, onOpenDeviceInfo, icon = Icons.AutoMirrored.Rounded.OpenInNew)
            }
            else -> {
                Hint(stringResource(R.string.guide_wireless_short))
                Hint(stringResource(R.string.guide_helper_note))
                if (!s.wifi) Problem(stringResource(R.string.guide_need_wifi_short))
                PrimaryButton(
                    if (pairing == Pairing.Step.IDLE) R.string.action_open_settings else R.string.action_open_again,
                    onStartPairing,
                    enabled = pairing != Pairing.Step.PAIRING,
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                )
                val status = when (pairing) {
                    Pairing.Step.WAITING -> R.string.pair_waiting
                    Pairing.Step.FOUND -> R.string.pair_found
                    Pairing.Step.PAIRING -> R.string.pair_pairing
                    Pairing.Step.FAILED -> R.string.pair_failed
                    else -> null
                }
                status?.let {
                    if (pairing == Pairing.Step.FAILED) {
                        Spacer(Modifier.height(10.dp))
                        Problem(stringResource(it))
                    } else {
                        Text(
                            stringResource(it),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tone.Green,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }
        }
        TextButton(onClick = { others = !others }, modifier = Modifier.padding(top = 4.dp)) {
            Text(stringResource(R.string.guide_other_ways), color = Tone.Green)
        }
    } else {
        Hint(stringResource(R.string.setup_shell))
    }
    if (others) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(R.string.use_shizuku, onUseShizuku, Modifier.weight(1f))
            SecondaryButton(R.string.use_root, onUseRoot, Modifier.weight(1f))
        }
    }
}

/** Still's helper is running: say so, offer "Stop" and the opt-in to come back after a restart. */
@Composable
private fun HelperCard(autoRestart: Boolean, onStop: () -> Unit, onAutoRestart: (Boolean) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Tone.Card)
            .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Terminal, null, tint = Tone.Green, modifier = Modifier.padding(top = 2.dp).size(22.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
                Text(stringResource(R.string.helper_title), style = MaterialTheme.typography.titleMedium, color = Tone.Text)
                Text(
                    stringResource(R.string.helper_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tone.Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            TextButton(onClick = onStop) { Text(stringResource(R.string.helper_stop), color = Tone.Green) }
        }
        HorizontalDivider(Modifier.padding(start = 36.dp, top = 12.dp, bottom = 4.dp, end = 8.dp), color = Tone.Line)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .toggleable(value = autoRestart, role = Role.Switch, onValueChange = onAutoRestart)
                .padding(start = 36.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.auto_title), style = MaterialTheme.typography.bodyLarge, color = Tone.Text)
                Text(
                    stringResource(R.string.auto_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = Tone.Muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Switch(
                checked = autoRestart,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Tone.OnGreen,
                    checkedTrackColor = Tone.Green,
                    checkedBorderColor = Tone.Green,
                    uncheckedThumbColor = Tone.Muted,
                    uncheckedTrackColor = Tone.Ground,
                    uncheckedBorderColor = Tone.Muted,
                ),
            )
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Tone.Muted, modifier = Modifier.padding(bottom = 12.dp))
}

/** Something the user has to fix: plain text with an outline icon. Red stays reserved for ads. */
@Composable
private fun Problem(text: String) {
    Row(Modifier.padding(bottom = 12.dp)) {
        Icon(Icons.Rounded.ErrorOutline, null, tint = Tone.Muted, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tone.Text, modifier = Modifier.padding(start = 8.dp))
    }
}

// ---- tools (hidden in the published app) -------------------------------------------------

@Composable
private fun LogPanel(entries: List<io.github.stillapp.android.DiagLog.Entry>, onClear: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open }.padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.log_title), style = MaterialTheme.typography.titleMedium, color = Tone.Text, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Tone.Muted)
    }
    if (open) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            if (entries.isEmpty()) {
                Text(stringResource(R.string.log_empty), style = MaterialTheme.typography.bodySmall, color = Tone.Muted)
            }
            entries.take(60).forEach { e ->
                Row(Modifier.padding(top = 10.dp)) {
                    Box(Modifier.padding(top = 5.dp).size(7.dp).clip(CircleShape).background(if (e.error) Tone.Red else Tone.Green))
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(e.time, style = MaterialTheme.typography.labelSmall, color = Tone.Muted)
                        Text(e.text, style = MaterialTheme.typography.bodySmall, color = if (e.error) Tone.Red else Tone.Text)
                    }
                }
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = onClear, modifier = Modifier.padding(top = 4.dp)) {
                    Text(stringResource(R.string.log_clear), color = Tone.Muted)
                }
            }
        }
    }
}
