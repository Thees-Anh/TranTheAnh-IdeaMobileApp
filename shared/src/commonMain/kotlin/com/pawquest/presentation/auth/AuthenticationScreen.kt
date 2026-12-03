package com.pawquest.presentation.auth

import com.pawquest.localization.tr
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pawquest.domain.model.AuthenticationState
import com.pawquest.presentation.components.ButtonVariant
import com.pawquest.presentation.components.PawQuestButton
import com.pawquest.presentation.theme.PawQuestTheme
import com.pawquest.resources.Res
import com.pawquest.resources.avatar_cat_3d
import org.jetbrains.compose.resources.painterResource

/**
 * Sign in / register / reset. Designed to fit one portrait phone screen: language flag top-left, the app
 * mascot and a welcome line, the form, then the sign-up switch and privacy link together at the bottom.
 * It still scrolls when the keyboard is up or the system font is very large.
 */
@Composable
fun AuthenticationScreen(
    state: AuthenticationState,
    action: AuthActionState,
    onSubmit: (String, String, String, Boolean) -> Unit,
    onRetry: () -> Unit,
    onLogout: () -> Unit,
    onClearMessages: () -> Unit,
    onRequestReset: (String) -> Unit = {},
    onCompleteReset: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    /** Null when this build has no Google client ID: the button is hidden. */
    onGoogleSignIn: (() -> Unit)? = null,
) {
    var mode by rememberSaveable { mutableStateOf(AuthMode.SIGN_IN) }
    val registering = mode == AuthMode.REGISTER
    val resetting = mode == AuthMode.RESET
    val codeStep = resetting && action.resetCodeSent
    var code by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    // Passwords deliberately never enter SavedStateHandle, rememberSaveable or a ViewModel.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(mode) { password = ""; confirmation = ""; code = ""; visible = false }
    LaunchedEffect(action.notice) { if (action.notice != null && !codeStep) { password = ""; confirmation = ""; visible = false } }
    val submit = {
        keyboard?.hide()
        when {
            codeStep -> onCompleteReset(email, code, password, confirmation)
            resetting -> onRequestReset(email)
            else -> onSubmit(email, password, confirmation, registering)
        }
    }
    val colors = PawQuestTheme.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.primaryDark, unfocusedBorderColor = colors.outlineStrong,
        focusedLabelColor = colors.primaryDark, unfocusedLabelColor = colors.textSecondary,
        focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
        disabledContainerColor = colors.surfaceVariant,
        cursorColor = colors.primaryDark,
    )
    val fieldShape = RoundedCornerShape(16.dp)
    val fieldIcon: @Composable (ImageVector) -> Unit = { Icon(it, null, Modifier.size(20.dp), tint = colors.primaryDark) }

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        // Soft decorative shapes, like the reference's leaves but in the app's own peach and lavender.
        Box(Modifier.size(220.dp).offset(x = maxWidth - 160.dp, y = (-70).dp).clip(CircleShape).background(colors.primaryContainer))
        Box(Modifier.size(160.dp).offset(x = (-50).dp, y = maxHeight - 100.dp).clip(CircleShape).background(colors.secondary))
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            val visibleHeight = maxHeight
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = visibleHeight)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        com.pawquest.presentation.components.LanguageFlagMenu()
                        // Mascot + welcome
                        Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(shape = RoundedCornerShape(26.dp), color = colors.surface, shadowElevation = 3.dp,
                                modifier = Modifier.size(84.dp)) {
                                Image(painterResource(Res.drawable.avatar_cat_3d), tr("PawQuest icon"), Modifier.padding(6.dp))
                            }
                            Text(tr(when (mode) { AuthMode.REGISTER -> "Create your account"; AuthMode.RESET -> "Reset your password"; AuthMode.SIGN_IN -> "Welcome back!" }),
                                style = PawQuestTheme.typography.headlineLarge, color = colors.textPrimary,
                                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
                            Text(tr(when (mode) {
                                AuthMode.REGISTER -> "Start your first little quest today"
                                AuthMode.RESET -> if (codeStep) "Enter the code we emailed you" else "We'll email you a code"
                                AuthMode.SIGN_IN -> "Sign in to keep your daily habits going"
                            }), style = PawQuestTheme.typography.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
                        }
                        when (state) {
                            AuthenticationState.Restoring -> Column(Modifier.fillMaxWidth().padding(top = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(color = colors.primaryDark)
                                Text(tr("Getting your account ready…"), color = colors.textSecondary)
                            }
                            is AuthenticationState.Unavailable -> Column(Modifier.fillMaxWidth().padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(tr(state.message), color = colors.textPrimary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                action.error?.let { Text(tr(it), color = colors.error) }
                                if (state.canRetry) {
                                    PawQuestButton("Try again", onRetry, Modifier.fillMaxWidth(), loading = action.busy)
                                    PawQuestButton("Sign out", onLogout, Modifier.fillMaxWidth(), variant = ButtonVariant.Outlined, enabled = !action.busy)
                                }
                            }
                            AuthenticationState.SignedOut -> Column(Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    colors = fieldColors, shape = fieldShape,
                                    value = email,
                                    onValueChange = { email = it; onClearMessages() },
                                    label = { Text(tr("Email")) }, singleLine = true, enabled = !action.busy && !codeStep,
                                    leadingIcon = { fieldIcon(MailIcon) },
                                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email,
                                        imeAction = if (resetting && !codeStep) ImeAction.Done else ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }, onDone = { submit() }),
                                )
                                if (codeStep) OutlinedTextField(
                                    colors = fieldColors, shape = fieldShape,
                                    value = code,
                                    onValueChange = { value -> code = value.filter(Char::isDigit).take(10); onClearMessages() },
                                    label = { Text(tr("Code from email")) }, singleLine = true, enabled = !action.busy,
                                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.SmsOtpCode },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                                )
                                if (!resetting || codeStep) OutlinedTextField(
                                    colors = fieldColors, shape = fieldShape,
                                    value = password,
                                    onValueChange = { password = it; onClearMessages() },
                                    label = { Text(tr(if (codeStep) "New password" else "Password")) }, singleLine = true, enabled = !action.busy,
                                    leadingIcon = { fieldIcon(LockIcon) },
                                    modifier = Modifier.fillMaxWidth().semantics {
                                        contentType = if (registering || codeStep) ContentType.NewPassword else ContentType.Password
                                    },
                                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { visible = !visible }, enabled = !action.busy) {
                                            Icon(if (visible) EyeOffIcon else EyeIcon, tr(if (visible) "Hide password" else "Show password"),
                                                Modifier.size(20.dp), tint = colors.textSecondary)
                                        }
                                    },
                                    supportingText = if (registering || codeStep) {{ Text(tr("At least 8 characters")) }} else null,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password,
                                        imeAction = if (registering || codeStep) ImeAction.Next else ImeAction.Done),
                                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }, onDone = { submit() }),
                                )
                                if (registering || codeStep) OutlinedTextField(
                                    colors = fieldColors, shape = fieldShape,
                                    value = confirmation, onValueChange = { confirmation = it; onClearMessages() },
                                    label = { Text(tr("Confirm password")) }, singleLine = true, enabled = !action.busy,
                                    leadingIcon = { fieldIcon(LockIcon) },
                                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.NewPassword },
                                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submit() }),
                                )
                                // Forgot password sits right under the password field, aligned to the end.
                                if (mode == AuthMode.SIGN_IN || codeStep) Row(Modifier.fillMaxWidth().offset(y = (-12).dp), horizontalArrangement = Arrangement.End) {
                                    TextButton(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), onClick = {
                                        if (codeStep) onRequestReset(email) else { mode = AuthMode.RESET; onClearMessages() }
                                    }, enabled = !action.busy) {
                                        Text(tr(if (codeStep) "Send a new code" else "Forgot password?"),
                                            style = PawQuestTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.primaryDark)
                                    }
                                }
                                action.error?.let {
                                    Text(tr(it), color = colors.error, style = PawQuestTheme.typography.bodyMedium,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                                }
                                action.notice?.let {
                                    Text(tr(it), color = colors.successDark, style = PawQuestTheme.typography.bodyMedium,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                }
                                PawQuestButton(
                                    text = when {
                                        codeStep -> "Set new password"
                                        resetting -> "Send code"
                                        registering -> "Create account"
                                        else -> "Sign in"
                                    },
                                    onClick = { submit() },
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp), loading = action.busy,
                                    shape = RoundedCornerShape(18.dp),
                                )
                                if (onGoogleSignIn != null && !resetting) {
                                    OrContinueDivider()
                                    com.pawquest.presentation.components.GoogleSignInButton(
                                        onClick = { keyboard?.hide(); onGoogleSignIn() }, enabled = !action.busy)
                                }
                            }
                            is AuthenticationState.SignedIn -> Unit
                        }
                    }
                    if (state == AuthenticationState.SignedOut) Column(Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(when (mode) {
                                AuthMode.SIGN_IN -> "No account yet?"
                                AuthMode.REGISTER -> "Already have an account?"
                                AuthMode.RESET -> "Remembered it?"
                            }), style = PawQuestTheme.typography.bodyMedium, color = colors.textSecondary)
                            TextButton(onClick = {
                                mode = if (mode == AuthMode.SIGN_IN) AuthMode.REGISTER else AuthMode.SIGN_IN; onClearMessages()
                            }, enabled = !action.busy) {
                                Text(tr(if (mode == AuthMode.SIGN_IN) "Sign up" else "Sign in"),
                                    style = PawQuestTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.primaryDark)
                            }
                        }
                        // Kept right under the sign-up line, so the two footer links read as one group.
                        com.pawquest.presentation.components.PrivacyPolicyLink(Modifier.offset(y = (-8).dp), enabled = !action.busy, compact = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrContinueDivider() {
    val colors = PawQuestTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).height(1.dp).background(colors.borderLight))
        Text(tr("or continue with"), style = PawQuestTheme.typography.labelMedium, color = colors.textMuted)
        Box(Modifier.weight(1f).height(1.dp).background(colors.borderLight))
    }
}

private enum class AuthMode { SIGN_IN, REGISTER, RESET }

private fun strokeIcon(name: String, vararg paths: String): ImageVector {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    paths.forEach {
        b.addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }
    return b.build()
}

private val MailIcon by lazy { strokeIcon("Mail", "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z", "M3 7l9 6 9-6") }
private val LockIcon by lazy { strokeIcon("Lock", "M7 10h10a3 3 0 0 1 3 3v5a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3v-5a3 3 0 0 1 3-3z", "M8 10V7a4 4 0 0 1 8 0v3") }
private val EyeIcon by lazy { strokeIcon("Eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z") }
private val EyeOffIcon by lazy { strokeIcon("EyeOff", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z", "M4 4l16 16") }
