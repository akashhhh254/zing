package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthManager
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingObsidian
import com.example.ui.theme.ZingSurface
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scale = remember { Animatable(0.78f) }
    val alpha = remember { Animatable(0f) }

    val pulse = rememberInfiniteTransition(label = "splash_glow")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(420))
        scale.animateTo(1f, animationSpec = tween(500, easing = FastOutSlowInEasing))
        AuthManager.attemptAutoSignIn(context)
        delay(450L)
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
                .size(210.dp)
                .scale(scale.value * 1.15f)
                .alpha(glowAlpha)
                .background(
                    Brush.radialGradient(
                        listOf(ZingGold.copy(alpha = 0.28f), Color.Transparent)
                    ),
                    shape = CircleShape
                )
        )
        Image(
            painter = painterResource(id = R.drawable.img_zing_logo_1796882249518),
            contentDescription = "Zing Music logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(136.dp)
                .scale(scale.value)
                .alpha(alpha.value)
                .clip(RoundedCornerShape(28.dp))
        )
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ZingObsidian, Color(0xFF141A26), ZingObsidian)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp)
            .testTag("welcome_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(16.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(id = R.drawable.img_zing_logo_1796882249518),
                    contentDescription = "Zing Music logo",
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Zing Music",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Curated studio releases, high-fidelity offline listening, and your personal audio library in one timeless space.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

                Button(
                    onClick = onNavigateSignUp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("welcome_signup_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZingSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("Create Account", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(8.dp))

                TextButton(
                    onClick = onNavigateSignIn,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("welcome_signin_button")
                ) {
                    Text("Already have an account? Sign In", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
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
    var isLoading by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    AuthScaffold(
        title = "Sign In",
        subtitle = "Welcome back to your music library.",
        onBack = onBack,
        testTag = "signin_screen"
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
                text = "  OR  ",
                style = MaterialTheme.typography.labelMedium,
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
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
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
                statusNotice = if (email.isBlank() || password.isBlank()) {
                    "Enter your email and password, or tap Continue with Google above for instant access."
                } else {
                    "Email & password sign-in is not yet activated on this server. Please tap Continue with Google above to sign in."
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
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
    var isLoading by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    AuthScaffold(
        title = "Create Account",
        subtitle = "Start listening to Zing Music in seconds.",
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
                text = "  OR  ",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Display name") },
            leadingIcon = { Icon(Icons.Rounded.AccountCircle, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email address") },
            leadingIcon = { Icon(Icons.Rounded.Email, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        statusNotice?.let { msg ->
            NoticeBanner(msg)
            Spacer(Modifier.height(12.dp))
        }

        OutlinedButton(
            onClick = {
                statusNotice = if (fullName.isBlank() || email.isBlank() || password.length < 6) {
                    "Complete all fields (6+ character password), or tap Continue with Google above."
                } else {
                    "Email registration requires enabling the Email/Password provider. Please use Continue with Google above for immediate access."
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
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
    var email by remember { mutableStateOf("") }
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
                notice = if (email.isBlank() || !email.contains("@")) {
                    "Please enter a valid email address."
                } else {
                    "Password reset is managed through your Google Account security settings when signing in with Google."
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("reset_submit_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Send Recovery Info")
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
            Image(
                painter = painterResource(id = R.drawable.img_zing_logo_1796882249518),
                contentDescription = "Zing Music logo",
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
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
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Icon(Icons.Rounded.AccountCircle, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun NoticeBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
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
