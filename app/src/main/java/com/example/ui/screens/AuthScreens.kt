package com.example.ui.screens

import android.util.Patterns
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthManager
import com.example.model.AudioQuality
import com.example.ui.components.LegalDocumentDialog
import com.example.ui.components.ZingBrandLogo
import com.example.ui.components.ZingLegalCopy
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingGoldBright
import com.example.ui.theme.ZingObsidian
import com.example.ui.theme.ZingSurface
import com.example.ui.theme.ZingSurfaceElevated
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.8f) }
    val alpha = remember { Animatable(0f) }

    val pulse = rememberInfiniteTransition(label = "splash_glow")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(420))
        scale.animateTo(1f, animationSpec = tween(520, easing = FastOutSlowInEasing))
        // Session check relies purely on Firebase's persisted session without silently creating/authenticating users
        delay(520L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZingObsidian)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(260.dp)
                .scale(scale.value * 1.15f)
                .alpha(glowAlpha)
                .background(
                    Brush.radialGradient(
                        listOf(ZingGold.copy(alpha = 0.30f), Color.Transparent)
                    ),
                    shape = CircleShape
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale.value)
                .alpha(alpha.value)
        ) {
            ZingBrandLogo(
                size = 132.dp,
                cornerRadius = 32.dp,
                withGoldBorder = true
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Zing Music",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onNavigateSignIn: () -> Unit,
    onNavigateSignUp: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZingObsidian)
            .testTag("welcome_screen")
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_zing_hero_wave_1796888011534),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .alpha(0.42f)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            ZingObsidian.copy(alpha = 0.72f),
                            ZingObsidian
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxSize()
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                ZingBrandLogo(
                    size = 112.dp,
                    cornerRadius = 28.dp,
                    withGoldBorder = true
                )
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "Zing Music",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                errorMessage?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                GoogleAuthButton(
                    label = "Continue with Google",
                    isLoading = isLoading,
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        AuthManager.signInWithGoogle(
                            context = context,
                            scope = scope,
                            clearPreviousSelection = true,
                            onSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onCancelled = { isLoading = false },
                            onError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            }
                        )
                    },
                    modifier = Modifier.testTag("welcome_google_signin_button")
                )

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onNavigateSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("welcome_email_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ZingSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Continue with Email", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onNavigateSignIn,
                        modifier = Modifier.testTag("welcome_signin_button")
                    ) {
                        Text("Sign In", color = MaterialTheme.colorScheme.primary)
                    }
                    Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        onClick = onNavigateSignUp,
                        modifier = Modifier.testTag("welcome_signup_button")
                    ) {
                        Text("Create Account", color = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable { showPrivacy = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("welcome_privacy_link")
                    )
                    Text("•", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "Terms & Conditions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable { showTerms = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("welcome_terms_link")
                    )
                }
            }
        }
    }

    if (showPrivacy) {
        LegalDocumentDialog(
            title = "Privacy Policy",
            bodyParagraphs = ZingLegalCopy.privacyPolicy,
            onDismiss = { showPrivacy = false }
        )
    }
    if (showTerms) {
        LegalDocumentDialog(
            title = "Terms & Conditions",
            bodyParagraphs = ZingLegalCopy.termsAndConditions,
            onDismiss = { showTerms = false }
        )
    }
}

@Composable
fun SignInScreen(
    onBack: () -> Unit,
    onNavigateSignUp: () -> Unit,
    onNavigateForgotPassword: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val triggerGoogle = {
        statusNotice = null
        isLoading = true
        AuthManager.signInWithGoogle(
            context = context,
            scope = scope,
            clearPreviousSelection = true,
            onSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onCancelled = { isLoading = false },
            onError = { msg ->
                isLoading = false
                statusNotice = msg
            }
        )
    }

    AuthScaffold(
        title = "Sign In",
        subtitle = "Pick up right where you left off in Zing Music.",
        onBack = onBack,
        testTag = "signin_screen"
    ) {
        GoogleAuthButton(
            label = "Continue with Google",
            isLoading = isLoading,
            onClick = triggerGoogle,
            modifier = Modifier.testTag("signin_google_button")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
                text = "  OR SIGN IN WITH EMAIL  ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email address") },
            leadingIcon = { Icon(Icons.Rounded.Email, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("signin_email_input")
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password"
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("signin_password_input")
        )

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TextButton(
                onClick = onNavigateForgotPassword,
                modifier = Modifier.testTag("forgot_password_link")
            ) {
                Text("Forgot password?")
            }
        }

        statusNotice?.let { msg ->
            NoticeBanner(msg)
            Spacer(Modifier.height(12.dp))
        }

        OutlinedButton(
            onClick = {
                val trimmed = email.trim()
                when {
                    !Patterns.EMAIL_ADDRESS.matcher(trimmed).matches() ->
                        statusNotice = "Please enter a valid email address."
                    password.length < 6 ->
                        statusNotice = "Password must be at least 6 characters."
                    else -> {
                        statusNotice = null
                        isLoading = true
                        AuthManager.signInWithEmail(
                            email = trimmed,
                            password = password,
                            scope = scope,
                            onSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onError = { msg ->
                                isLoading = false
                                statusNotice = msg
                            }
                        )
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("signin_submit_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Sign In with Email")
        }

        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onNavigateSignUp) {
            Text("New to Zing Music? Create Account")
        }
    }
}

@Composable
fun SignUpScreen(
    onBack: () -> Unit,
    onNavigateSignIn: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    AuthScaffold(
        title = "Create Account",
        subtitle = "Build playlists, download songs offline, and sync across devices.",
        onBack = onBack,
        testTag = "signup_screen"
    ) {
        GoogleAuthButton(
            label = "Continue with Google",
            isLoading = isLoading,
            onClick = {
                statusNotice = null
                isLoading = true
                AuthManager.signInWithGoogle(
                    context = context,
                    scope = scope,
                    clearPreviousSelection = true,
                    onSuccess = {
                        isLoading = false
                        onAuthSuccess()
                    },
                    onCancelled = { isLoading = false },
                    onError = { msg ->
                        isLoading = false
                        statusNotice = msg
                    }
                )
            },
            modifier = Modifier.testTag("signup_google_button")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
                text = "  OR REGISTER WITH EMAIL  ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Display name") },
            leadingIcon = { Icon(Icons.Rounded.Person, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("signup_name_input")
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email address") },
            leadingIcon = { Icon(Icons.Rounded.Email, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("signup_email_input")
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (8+ characters)") },
            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password"
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("signup_password_input")
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("Confirm password") },
            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("signup_confirm_password_input")
        )

        Spacer(Modifier.height(14.dp))
        statusNotice?.let { msg ->
            NoticeBanner(msg)
            Spacer(Modifier.height(12.dp))
        }

        OutlinedButton(
            onClick = {
                val trimmedName = fullName.trim()
                val trimmedEmail = email.trim()
                val hasLetter = password.any { it.isLetter() }
                val hasDigit = password.any { it.isDigit() }
                when {
                    trimmedName.length < 2 ->
                        statusNotice = "Please enter a display name (at least 2 characters)."
                    !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() ->
                        statusNotice = "Please enter a valid email address."
                    password.length < 8 || !hasLetter || !hasDigit ->
                        statusNotice = "Use at least 8 characters including both letters and numbers."
                    password != confirmPassword ->
                        statusNotice = "Passwords do not match. Check both fields and try again."
                    else -> {
                        statusNotice = null
                        isLoading = true
                        AuthManager.signUpWithEmail(
                            displayName = trimmedName,
                            email = trimmedEmail,
                            password = password,
                            scope = scope,
                            onSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onError = { msg ->
                                isLoading = false
                                statusNotice = msg
                            }
                        )
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("signup_submit_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Create Account with Email")
        }

        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onNavigateSignIn) {
            Text("Already have an account? Sign In")
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    AuthScaffold(
        title = "Reset Password",
        subtitle = "Recover access to your Zing Music account.",
        onBack = onBack,
        testTag = "forgot_password_screen"
    ) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Registered email address") },
            leadingIcon = { Icon(Icons.Rounded.Email, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reset_email_input")
        )
        Spacer(Modifier.height(16.dp))
        notice?.let {
            NoticeBanner(it)
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = {
                val trimmed = email.trim()
                if (!Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                    notice = "Please enter a valid email address."
                } else {
                    isSending = true
                    notice = null
                    AuthManager.sendPasswordReset(
                        email = trimmed,
                        scope = scope,
                        onSuccess = {
                            isSending = false
                            notice = "If an email account exists for $trimmed, password reset instructions have been sent. Google Sign-In accounts can continue directly with Google."
                        },
                        onError = { msg ->
                            isSending = false
                            notice = msg
                        }
                    )
                }
            },
            enabled = !isSending,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("reset_submit_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (isSending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("Send Recovery Instructions")
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    initialDisplayName: String,
    email: String,
    onCompleteOnboarding: (displayName: String, quality: AudioQuality, downloadOnWifiOnly: Boolean) -> Unit
) {
    var displayName by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var selectedQuality by remember { mutableStateOf(AudioQuality.HIGH) }
    var downloadWifiOnly by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZingObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
            .testTag("onboarding_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ZingBrandLogo(size = 76.dp, cornerRadius = 20.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Welcome to Zing Music",
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (email.isNotBlank()) "Setting up your listening studio for $email" else "Personalize your studio profile before diving in.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(26.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 80) displayName = it },
                label = { Text("Your display name") },
                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input")
            )

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.HighQuality, null, tint = ZingGold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Preferred Streaming Quality", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioQuality.entries.forEach { q ->
                    val selected = selectedQuality == q
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedQuality = q },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else ZingSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) ZingGold else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(q.label, style = MaterialTheme.typography.titleSmall)
                                Text(q.bitrateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = ZingGold)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ZingSurface,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Wifi, null, tint = ZingGold)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Download on Wi-Fi only", style = MaterialTheme.typography.titleSmall)
                        Text("Save mobile data when downloading tracks offline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = downloadWifiOnly, onCheckedChange = { downloadWifiOnly = it })
                }
            }

            Spacer(Modifier.height(28.dp))

            Button(
                onClick = {
                    val clean = displayName.trim().ifBlank { "Zing Listener" }
                    onCompleteOnboarding(clean, selectedQuality, downloadWifiOnly)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_continue_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Start Listening", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AuthScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(8.dp))
            ZingBrandLogo(size = 34.dp, cornerRadius = 9.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Zing Music",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(28.dp))
            content()
        }
    }
}

@Composable
fun GoogleAuthButton(
    label: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0xFFDADCE0)),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF1F1F1F),
            disabledContainerColor = Color.White.copy(alpha = 0.72f),
            disabledContentColor = Color(0xFF1F1F1F).copy(alpha = 0.6f)
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = Color(0xFF4285F4)
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.ic_google_logo),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F1F1F)
            )
        }
    }
}

@Composable
private fun NoticeBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(0.75.dp, ZingGold.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(14.dp)
        )
    }
}
