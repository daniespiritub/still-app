// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.stillapp.android.BuildConfig
import io.github.stillapp.android.R
import io.github.stillapp.android.Updater

/** The developer's own pages: support on Ko-fi, Instagram and a star on GitHub, nothing else. */
private object Links {
    const val KOFI = "https://ko-fi.com/danivex"
    const val INSTAGRAM = "https://www.instagram.com/dani.bpe/"
    const val GITHUB = "https://github.com/daniespiritub/still-app"
}

/** Brand logos from Simple Icons 15.0.0 (CC0), drawn as one flat shape on a 24×24 grid. */
private object Brands {
    private fun icon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.White))
        .build()

    val Kofi = icon("Ko-fi", "M11.351 2.715c-2.7 0-4.986.025-6.83.26C2.078 3.285 0 5.154 0 8.61c0 3.506.182 6.13 1.585 8.493 1.584 2.701 4.233 4.182 7.662 4.182h.83c4.209 0 6.494-2.234 7.637-4a9.5 9.5 0 0 0 1.091-2.338C21.792 14.688 24 12.22 24 9.208v-.415c0-3.247-2.13-5.507-5.792-5.87-1.558-.156-2.65-.208-6.857-.208m0 1.947c4.208 0 5.09.052 6.571.182 2.624.311 4.13 1.584 4.13 4v.39c0 2.156-1.792 3.844-3.87 3.844h-.935l-.156.649c-.208 1.013-.597 1.818-1.039 2.546-.909 1.428-2.545 3.064-5.922 3.064h-.805c-2.571 0-4.831-.883-6.078-3.195-1.09-2-1.298-4.155-1.298-7.506 0-2.181.857-3.402 3.012-3.714 1.533-.233 3.559-.26 6.39-.26m6.547 2.287c-.416 0-.65.234-.65.546v2.935c0 .311.234.545.65.545 1.324 0 2.051-.754 2.051-2s-.727-2.026-2.052-2.026m-10.39.182c-1.818 0-3.013 1.48-3.013 3.142 0 1.533.858 2.857 1.949 3.897.727.701 1.87 1.429 2.649 1.896a1.47 1.47 0 0 0 1.507 0c.78-.467 1.922-1.195 2.623-1.896 1.117-1.039 1.974-2.364 1.974-3.897 0-1.662-1.247-3.142-3.039-3.142-1.065 0-1.792.545-2.338 1.298-.493-.753-1.246-1.298-2.312-1.298")
    val GitHub = icon("GitHub", "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12")
    val Instagram = icon("Instagram", "M7.0301.084c-1.2768.0602-2.1487.264-2.911.5634-.7888.3075-1.4575.72-2.1228 1.3877-.6652.6677-1.075 1.3368-1.3802 2.127-.2954.7638-.4956 1.6365-.552 2.914-.0564 1.2775-.0689 1.6882-.0626 4.947.0062 3.2586.0206 3.6671.0825 4.9473.061 1.2765.264 2.1482.5635 2.9107.308.7889.72 1.4573 1.388 2.1228.6679.6655 1.3365 1.0743 2.1285 1.38.7632.295 1.6361.4961 2.9134.552 1.2773.056 1.6884.069 4.9462.0627 3.2578-.0062 3.668-.0207 4.9478-.0814 1.28-.0607 2.147-.2652 2.9098-.5633.7889-.3086 1.4578-.72 2.1228-1.3881.665-.6682 1.0745-1.3378 1.3795-2.1284.2957-.7632.4966-1.636.552-2.9124.056-1.2809.0692-1.6898.063-4.948-.0063-3.2583-.021-3.6668-.0817-4.9465-.0607-1.2797-.264-2.1487-.5633-2.9117-.3084-.7889-.72-1.4568-1.3876-2.1228C21.2982 1.33 20.628.9208 19.8378.6165 19.074.321 18.2017.1197 16.9244.0645 15.6471.0093 15.236-.005 11.977.0014 8.718.0076 8.31.0215 7.0301.0839m.1402 21.6932c-1.17-.0509-1.8053-.2453-2.2287-.408-.5606-.216-.96-.4771-1.3819-.895-.422-.4178-.6811-.8186-.9-1.378-.1644-.4234-.3624-1.058-.4171-2.228-.0595-1.2645-.072-1.6442-.079-4.848-.007-3.2037.0053-3.583.0607-4.848.05-1.169.2456-1.805.408-2.2282.216-.5613.4762-.96.895-1.3816.4188-.4217.8184-.6814 1.3783-.9003.423-.1651 1.0575-.3614 2.227-.4171 1.2655-.06 1.6447-.072 4.848-.079 3.2033-.007 3.5835.005 4.8495.0608 1.169.0508 1.8053.2445 2.228.408.5608.216.96.4754 1.3816.895.4217.4194.6816.8176.9005 1.3787.1653.4217.3617 1.056.4169 2.2263.0602 1.2655.0739 1.645.0796 4.848.0058 3.203-.0055 3.5834-.061 4.848-.051 1.17-.245 1.8055-.408 2.2294-.216.5604-.4763.96-.8954 1.3814-.419.4215-.8181.6811-1.3783.9-.4224.1649-1.0577.3617-2.2262.4174-1.2656.0595-1.6448.072-4.8493.079-3.2045.007-3.5825-.006-4.848-.0608M16.953 5.5864A1.44 1.44 0 1 0 18.39 4.144a1.44 1.44 0 0 0-1.437 1.4424M5.8385 12.012c.0067 3.4032 2.7706 6.1557 6.173 6.1493 3.4026-.0065 6.157-2.7701 6.1506-6.1733-.0065-3.4032-2.771-6.1565-6.174-6.1498-3.403.0067-6.156 2.771-6.1496 6.1738M8 12.0077a4 4 0 1 1 4.008 3.9921A3.9996 3.9996 0 0 1 8 12.0077")
}

/** Ko-fi's own coral, used only on its logo inside the support button. */
private val KofiCoral = Color(0xFFFF6433)

// ---- update banner on the main screen --------------------------------------------------------

/** Shown under the header only while there is a new version to get or it is being installed. */
@Composable
fun UpdateBanner(state: Updater.State, onUpdate: () -> Unit, modifier: Modifier = Modifier) {
    val show = state is Updater.State.Available || state is Updater.State.Downloading || state is Updater.State.Installing
    AnimatedVisibility(show, modifier, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Column(Modifier.padding(bottom = 14.dp)) {
            UpdateRow(state, onCheck = {}, onUpdate = onUpdate, highlighted = true)
        }
    }
}

/**
 * One row for every update state: check, checking, up to date, new version, downloading,
 * installing, failed. [highlighted] gives it the green card used on the main screen.
 */
@Composable
private fun UpdateRow(state: Updater.State, onCheck: () -> Unit, onUpdate: () -> Unit, highlighted: Boolean) {
    val bg = if (highlighted) Tone.GreenCard else Tone.CardHigh
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            val active = state is Updater.State.Available || state is Updater.State.Downloading || state is Updater.State.Installing
            Icon(
                Icons.Rounded.SystemUpdate, null,
                tint = if (active) Tone.Green else Tone.Muted,
                modifier = Modifier.size(22.dp),
            )
            AnimatedContent(
                state, Modifier.weight(1f).padding(start = 14.dp, end = 8.dp),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                contentKey = { it::class }, label = "updateText",
            ) { s ->
                val text = when (s) {
                    Updater.State.Idle -> stringResource(R.string.update_check)
                    Updater.State.Checking -> stringResource(R.string.update_checking)
                    Updater.State.Latest -> stringResource(R.string.update_latest)
                    is Updater.State.Available -> stringResource(R.string.update_available, s.version)
                    is Updater.State.Downloading -> stringResource(R.string.update_downloading, s.percent)
                    is Updater.State.Installing -> stringResource(R.string.update_installing)
                    Updater.State.Failed -> stringResource(R.string.update_failed)
                }
                Text(text, style = MaterialTheme.typography.bodyLarge, color = Tone.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            when (state) {
                is Updater.State.Available -> Button(
                    onClick = onUpdate,
                    colors = ButtonDefaults.buttonColors(containerColor = Tone.Green, contentColor = Tone.OnGreen),
                ) { Text(stringResource(R.string.update_now), fontWeight = FontWeight.SemiBold) }
                Updater.State.Idle, Updater.State.Latest -> TextButton(onClick = onCheck) {
                    Text(stringResource(R.string.update_check_short), color = Tone.Green)
                }
                Updater.State.Failed -> TextButton(onClick = onCheck) {
                    Text(stringResource(R.string.retry), color = Tone.Green)
                }
                else -> Unit
            }
        }
        if (state is Updater.State.Downloading || state is Updater.State.Installing) {
            val p = (state as? Updater.State.Downloading)?.percent
            if (p != null && p > 0) {
                LinearProgressIndicator(
                    progress = { p / 100f },
                    color = Tone.Green, trackColor = Tone.Line,
                    modifier = Modifier.fillMaxWidth().padding(start = 36.dp, end = 6.dp, bottom = 6.dp),
                )
            } else {
                LinearProgressIndicator(
                    color = Tone.Green, trackColor = Tone.Line,
                    modifier = Modifier.fillMaxWidth().padding(start = 36.dp, end = 6.dp, bottom = 6.dp),
                )
            }
        }
    }
}

// ---- info sheet -------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(
    update: Updater.State,
    onCheck: () -> Unit,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val open: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Tone.Card,
        contentColor = Tone.Text,
        dragHandle = null,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mark(Modifier.size(40.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium, color = Tone.Muted,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = Tone.Muted)
                }
            }
            Spacer(Modifier.height(18.dp))
            UpdateRow(update, onCheck, onUpdate, highlighted = false)

            Spacer(Modifier.height(22.dp))
            SupportButton { open(Links.KOFI) }
            Spacer(Modifier.height(10.dp))
            Social(Brands.Instagram, "Instagram", null, Modifier.fillMaxWidth()) { open(Links.INSTAGRAM) }
            Spacer(Modifier.height(10.dp))
            Social(Brands.GitHub, stringResource(R.string.star_github), null, Modifier.fillMaxWidth()) { open(Links.GITHUB) }
        }
    }
}

/** The one loud button in the sheet: white, with Ko-fi's cup in its own colour. */
@Composable
private fun SupportButton(onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier
            .pressScale(src, 0.97f)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Tone.Text)
            .clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Brands.Kofi, null, tint = KofiCoral, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.support),
            style = MaterialTheme.typography.titleMedium,
            color = Tone.Ground,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Social(icon: ImageVector, name: String, handle: String?, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Row(
        modifier
            .pressScale(src)
            .clip(RoundedCornerShape(18.dp))
            .background(Tone.CardHigh)
            .border(1.dp, Tone.Line, RoundedCornerShape(18.dp))
            .clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(Tone.Ground),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Tone.Text, modifier = Modifier.size(18.dp)) }
        Column(Modifier.padding(start = 10.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = Tone.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (handle != null) {
                Text(handle, style = MaterialTheme.typography.bodySmall, color = Tone.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
