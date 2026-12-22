package com.nuvio.tv.ui.screens.search

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.LocalRequestMenu
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.NuvioTheme

internal fun PackageManager.useTvSearchKeyboard(): Boolean =
    hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        hasSystemFeature("amazon.hardware.fire_tv") ||
        !hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)

internal class KeyboardFocus(val layout: SearchKeyboardLayout) {
    val keys = layout.rows.flatten().associateWith { FocusRequester() }
    fun requester(key: SearchKey?) = keys.getValue(layout.returnKey(key))
}

@Composable
internal fun TvSearchKeyboard(
    focus: KeyboardFocus,
    query: () -> String,
    listening: Boolean,
    onFocus: (SearchKey) -> Unit,
    onPress: (SearchKey) -> Unit,
    onEnterResults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val requestMenu = LocalRequestMenu.current
    val layout = focus.layout
    Column(
        modifier.padding(start = 20.dp, top = 24.dp, bottom = 24.dp).focusGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        QueryDisplay(query, Modifier.weight(1.2f))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            layout.rows.forEachIndexed { row, keys ->
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    keys.forEachIndexed { column, key ->
                        KeyboardButton(
                            key = key,
                            listening = listening && key == SearchKey.Voice,
                            onFocus = { onFocus(key) },
                            onPress = { onPress(key) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                                .focusRequester(focus.keys.getValue(key))
                                .focusProperties {
                                    up = layout.verticalTarget(row, column, -1)
                                        ?.let(focus.keys::getValue) ?: FocusRequester.Cancel
                                    down = layout.verticalTarget(row, column, 1)
                                        ?.let(focus.keys::getValue) ?: FocusRequester.Cancel
                                }
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when {
                                        event.key == Key.DirectionUp && row == 0 ->
                                            requestMenu(Key.DirectionUp)
                                        event.key == Key.DirectionRight && layout.entersResults(row, column) -> {
                                            onEnterResults()
                                            true
                                        }
                                        else -> false
                                    }
                                }
                        )
                    }
                    repeat(layout.columns(row) - keys.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun QueryDisplay(query: () -> String, modifier: Modifier) {
    val text = query()
    Box(
        modifier.fillMaxWidth().background(NuvioTheme.colors.BackgroundCard, RoundedCornerShape(NuvioTheme.radii.md))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = if (text.isEmpty()) stringResource(R.string.search_placeholder) else text,
            color = if (text.isEmpty()) NuvioTheme.colors.TextSecondary else NuvioTheme.colors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis
        )
    }
}

@Composable
private fun KeyboardButton(
    key: SearchKey,
    listening: Boolean,
    onFocus: () -> Unit,
    onPress: () -> Unit,
    modifier: Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(NuvioTheme.radii.md)
    val colors = NuvioTheme.colors
    val tint = if (listening) colors.Secondary else colors.TextPrimary
    Box(
        modifier.onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) onFocus()
        }
            .then(if (focused) Modifier.border(NuvioTheme.focusRing.border(3.dp), shape) else Modifier)
            .clip(shape)
            .background(if (focused) colors.FocusBackground else colors.BackgroundCard)
            .clickable(onClick = onPress),
        contentAlignment = Alignment.Center
    ) {
        when (key) {
            SearchKey.Voice -> Icon(Icons.Default.Mic, stringResource(R.string.cd_voice_search), tint = tint)
            SearchKey.Discover -> Icon(Icons.Default.Explore, stringResource(R.string.cd_open_discover), tint = tint)
            else -> Text(
                text = when (key) {
                    is SearchKey.Character -> key.value.toString()
                    SearchKey.Space -> stringResource(R.string.search_key_space)
                    SearchKey.Delete -> stringResource(R.string.action_delete)
                    else -> stringResource(R.string.action_clear)
                },
                style = if (key is SearchKey.Character) MaterialTheme.typography.titleMedium
                    else MaterialTheme.typography.labelMedium,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
