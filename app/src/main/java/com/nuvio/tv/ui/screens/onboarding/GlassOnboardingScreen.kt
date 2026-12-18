@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.ui.focus.focusProperties
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import com.nuvio.tv.R
import com.nuvio.tv.core.server.AddonWebConfigMode
import com.nuvio.tv.ui.screens.addon.AddonManagerViewModel
import com.nuvio.tv.ui.screens.addon.AddonMessageOverlay
import com.nuvio.tv.ui.screens.addon.ConfirmAddonChangesDialog
import com.nuvio.tv.ui.screens.addon.QrCodeOverlay
import com.nuvio.tv.ui.screens.settings.TRAKT_ACTIVATION_URL
import com.nuvio.tv.ui.screens.settings.TraktConnectionMode
import com.nuvio.tv.ui.screens.settings.TraktUiState
import com.nuvio.tv.ui.screens.settings.TraktViewModel
import com.nuvio.tv.ui.screens.settings.TrackingDeviceAuthContent
import kotlinx.coroutines.delay

// Glass surface tokens: frosted translucent panel on a dark cinema backdrop.
private val GlassPanelFill = Color.White.copy(alpha = 0.10f)
private val GlassPanelBorder = Color.White.copy(alpha = 0.14f)
private val GlassFocusRing = Color.White
private val GlassPanelShape = RoundedCornerShape(28.dp)
private val GlassButtonShape = RoundedCornerShape(50)

private const val GLASS_ONBOARDING_STEP_COUNT = 2

/**
 * Glass first-launch onboarding: step 1 installs an addon (QR from a phone or a typed URL),
 * step 2 starts Trakt pairing and allows recovery if unavailable or failed.
 */
@Composable
fun GlassOnboardingScreen(
    initialStep: GlassOnboardingStep,
    hasNonDefaultAddon: Boolean,
    onFinished: () -> Unit
) {
    var step by rememberSaveable { mutableStateOf(initialStep) }
    LaunchedEffect(hasNonDefaultAddon) {
        step = currentGlassOnboardingStep(step, hasNonDefaultAddon)
    }

    // Onboarding can't be backed out of. Overlays declared later (the QR overlay, the confirm
    // dialog) register their own handlers and still get Back first.
    BackHandler(enabled = true) { }

    GlassCinemaBackdrop {
        // Keep the focused action visible on short TVs when the QR code loads above it.
        val scroll = if (step == GlassOnboardingStep.TRAKT) {
            Modifier.verticalScroll(rememberScrollState(), reverseScrolling = true)
        } else Modifier
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(scroll)
                .padding(horizontal = 72.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    R.string.glass_onboarding_step_indicator,
                    step.ordinal + 1,
                    GLASS_ONBOARDING_STEP_COUNT
                ),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(24.dp))
            when (step) {
                GlassOnboardingStep.ADDON -> GlassAddonStep()
                GlassOnboardingStep.TRAKT -> GlassTraktStep(onFinished = onFinished)
            }
        }
    }
}

@Composable
private fun GlassAddonStep(
    viewModel: AddonManagerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val qrFocusRequester = remember { FocusRequester() }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopQrMode() }
    }
    // Default focus is the QR action; it comes back there when the QR overlay closes.
    LaunchedEffect(uiState.isQrModeActive, uiState.pendingChange == null) {
        if (!uiState.isQrModeActive && uiState.pendingChange == null) {
            delay(50)
            runCatching { qrFocusRequester.requestFocus() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassStepHeader(
                title = stringResource(R.string.glass_onboarding_addon_title),
                subtitle = stringResource(R.string.glass_onboarding_addon_subtitle)
            )
            Spacer(modifier = Modifier.height(28.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 980.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                GlassPanel(modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = stringResource(R.string.glass_onboarding_scan_qr),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.glass_onboarding_scan_qr_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    GlassButton(
                        text = stringResource(R.string.glass_onboarding_scan_qr),
                        icon = Icons.Default.QrCode2,
                        primary = true,
                        onClick = { viewModel.startQrMode(AddonWebConfigMode.ADDONS_ONLY) },
                        modifier = Modifier.focusRequester(qrFocusRequester)
                    )
                }
                GlassPanel(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.glass_onboarding_url_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                    GlassUrlField(
                        value = uiState.installUrl,
                        onValueChange = viewModel::onInstallUrlChange,
                        onDone = {
                            viewModel.installAddon()
                            keyboardController?.hide()
                        }
                    )
                    GlassButton(
                        text = if (uiState.isInstalling) {
                            stringResource(R.string.addon_installing)
                        } else {
                            stringResource(R.string.addon_install_btn)
                        },
                        enabled = !uiState.isInstalling,
                        onClick = {
                            viewModel.installAddon()
                            keyboardController?.hide()
                        }
                    )
                    AnimatedVisibility(visible = uiState.error != null) {
                        Text(
                            text = uiState.error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF8A80)
                        )
                    }
                }
            }
        }

        if (uiState.isQrModeActive) {
            QrCodeOverlay(
                qrBitmap = uiState.qrCodeBitmap,
                serverUrl = uiState.serverUrl,
                instruction = stringResource(R.string.addon_qr_addons_only_scan_instruction),
                onClose = viewModel::stopQrMode,
                hasPendingChange = uiState.pendingChange != null
            )
        }
        uiState.pendingChange?.let { pending ->
            ConfirmAddonChangesDialog(
                pendingChange = pending,
                onConfirm = viewModel::confirmPendingChange,
                onReject = viewModel::rejectPendingChange
            )
        }
        AddonMessageOverlay(
            message = uiState.transientMessage,
            isError = uiState.transientMessageIsError
        )
    }
}

internal val TraktUiState.canSkipOnboarding: Boolean
    get() = mode != TraktConnectionMode.CONNECTED

@Composable
private fun GlassTraktStep(
    onFinished: () -> Unit,
    viewModel: TraktViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var finished by remember { mutableStateOf(false) }
    // Until the auto-start below has run, a blank code just means "about to start", so the
    // Get New Code button must not flash up (and grab focus) in the meantime.
    var autoStartChecked by remember { mutableStateOf(false) }
    val actionFocusRequester = remember { FocusRequester() }

    fun finishOnce() {
        if (finished) return
        finished = true
        onFinished()
    }

    // Start the device-code flow on appear. The short wait lets the stored auth state land first, so
    // a code that is still pending from before a relaunch keeps polling instead of being replaced.
    LaunchedEffect(Unit) {
        delay(400)
        if (finished) return@LaunchedEffect
        val current = viewModel.uiState.value
        if (
            current.credentialsConfigured &&
            current.mode == TraktConnectionMode.DISCONNECTED &&
            current.deviceUserCode.isNullOrBlank() &&
            !current.isLoading
        ) {
            viewModel.onConnectClick()
        }
        autoStartChecked = true
    }
    LaunchedEffect(state.mode) {
        if (state.mode == TraktConnectionMode.CONNECTED) finishOnce()
    }

    val showGetNewCode = autoStartChecked &&
        state.credentialsConfigured &&
        !state.isLoading &&
        state.mode != TraktConnectionMode.CONNECTED &&
        (state.deviceUserCode.isNullOrBlank() || (state.errorMessage != null && !state.isPolling))
    val showSkip = state.canSkipOnboarding
    LaunchedEffect(showGetNewCode, showSkip) {
        if (showGetNewCode || showSkip) {
            delay(50)
            runCatching { actionFocusRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassStepHeader(
            title = stringResource(R.string.glass_onboarding_trakt_title),
            subtitle = stringResource(R.string.glass_onboarding_trakt_subtitle)
        )
        Spacer(modifier = Modifier.height(24.dp))
        GlassPanel(modifier = Modifier.width(620.dp)) {
            val displayUrl = state.verificationUrl ?: TRAKT_ACTIVATION_URL
            val qrUrl = state.deviceUserCode?.let { "$TRAKT_ACTIVATION_URL/$it" } ?: displayUrl
            TrackingDeviceAuthContent(
                providerName = stringResource(R.string.trakt_name),
                logo = painterResource(R.drawable.trakt_logo_wordmark),
                logoContentDescription = stringResource(R.string.cd_trakt_logo),
                qrContentDescription = stringResource(R.string.cd_trakt_qr),
                instruction = stringResource(R.string.trakt_awaiting_instruction),
                userCode = state.deviceUserCode,
                displayUrl = displayUrl,
                qrUrl = qrUrl,
                expiresAtEpochMs = state.deviceCodeExpiresAtMillis,
                isLoading = state.isLoading,
                isPolling = state.isPolling,
                credentialsConfigured = state.credentialsConfigured,
                statusMessage = state.statusMessage,
                errorMessage = state.errorMessage,
                missingCredentialsMessage = stringResource(R.string.trakt_missing_credentials),
                onStartConnection = viewModel::onConnectClick,
                onRetryPolling = viewModel::onRetryPolling,
                onDismiss = {},
                showActions = false
            )
            if (showGetNewCode || showSkip) {
                Row(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (showGetNewCode) {
                        GlassButton(
                            text = stringResource(R.string.glass_onboarding_get_new_code),
                            primary = true,
                            onClick = viewModel::onConnectClick,
                            modifier = Modifier.focusRequester(actionFocusRequester)
                        )
                    }
                    if (showSkip) {
                        GlassButton(
                            text = stringResource(R.string.glass_onboarding_skip_for_now),
                            onClick = {
                                if (!finished && viewModel.uiState.value.canSkipOnboarding) {
                                    viewModel.onCancelDeviceFlow()
                                }
                                finishOnce()
                            },
                            modifier = if (showGetNewCode) Modifier else Modifier.focusRequester(actionFocusRequester)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCinemaBackdrop(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070B))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1B2433), Color(0xFF0B0F16), Color.Transparent),
                    radius = 1400f
                )
            )
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                )
            ),
        content = content
    )
}

@Composable
private fun GlassStepHeader(title: String, subtitle: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.72f),
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 760.dp)
    )
}

@Composable
private fun GlassPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .background(GlassPanelFill, GlassPanelShape)
            .border(BorderStroke(1.dp, GlassPanelBorder), GlassPanelShape)
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable
private fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = ButtonDefaults.shape(GlassButtonShape),
        colors = ButtonDefaults.colors(
            containerColor = if (primary) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.10f),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
            disabledContainerColor = Color.White.copy(alpha = 0.06f),
            disabledContentColor = Color.White.copy(alpha = 0.4f)
        ),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(1.dp, GlassPanelBorder), shape = GlassButtonShape),
            focusedBorder = Border(BorderStroke(2.dp, GlassFocusRing), shape = GlassButtonShape)
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(text = text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
    }
}

/**
 * URL entry that is TV-safe: D-pad focus lands on a clickable shell, so passing over it does not
 * pop the on-screen keyboard (Fire TV opens a full-screen IME) and Left/Right keep moving focus
 * instead of the text cursor. OK starts editing; Done or moving focus away stops it.
 */
@Composable
private fun GlassUrlField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val shellFocusRequester = remember { FocusRequester() }
    val fieldFocusRequester = remember { FocusRequester() }
    var editing by remember { mutableStateOf(false) }
    var shellFocused by remember { mutableStateOf(false) }

    LaunchedEffect(editing) {
        if (editing) {
            runCatching { fieldFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    fun stopEditing(returnFocus: Boolean) {
        if (!editing) return
        editing = false
        keyboardController?.hide()
        if (returnFocus) runCatching { shellFocusRequester.requestFocus() }
    }

    val highlighted = shellFocused || editing
    Surface(
        onClick = { editing = true },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .focusRequester(shellFocusRequester)
            .onFocusChanged { shellFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Black.copy(alpha = 0.25f),
            focusedContainerColor = Color.Black.copy(alpha = 0.25f)
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, GlassPanelBorder), shape = RoundedCornerShape(14.dp)),
            focusedBorder = Border(BorderStroke(2.dp, GlassFocusRing), shape = RoundedCornerShape(14.dp))
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (editing) {
                        Modifier.border(BorderStroke(2.dp, GlassFocusRing), RoundedCornerShape(14.dp))
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocusRequester)
                    .focusProperties { canFocus = editing }
                    .onFocusChanged { if (!it.isFocused) stopEditing(returnFocus = false) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        stopEditing(returnFocus = true)
                        onDone()
                    }
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                cursorBrush = SolidColor(if (editing) Color.White else Color.Transparent),
                decorationBox = { innerTextField ->
                    if (value.isEmpty()) {
                        Text(
                            text = stringResource(R.string.addon_install_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = if (highlighted) 0.6f else 0.45f)
                        )
                    }
                    innerTextField()
                }
            )
        }
    }
}
