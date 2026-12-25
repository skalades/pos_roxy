package id.biz.skalades.roxy.feature.auth

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.R
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.data.model.LoginResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    repo: RoxyRepository,
    onLoginSuccess: (LoginResponseDto) -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Staggered entrance animations
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val logoScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.7f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "loginLogoScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 480, delayMillis = 120),
        label = "loginContentAlpha"
    )
    val cardOffsetY by animateDpAsState(
        targetValue = if (entered) 0.dp else 28.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "loginCardOffset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RoxyColors.Canvas)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .scale(logoScale)
                    .clip(RoundedCornerShape(24.dp))
                    .background(RoxyColors.Primary)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.roxy_logo),
                    contentDescription = "Logo Roxy POS",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = repo.sessionStore.getAppSettings()?.appName ?: "Roxy POS",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.alpha(contentAlpha)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Aplikasi Mobile Operasional & Kasir",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.alpha(contentAlpha)
            )
            Spacer(Modifier.height(28.dp))

            RoxyCard(
                padding = PaddingValues(20.dp),
                modifier = Modifier
                    .offset(y = cardOffsetY)
                    .alpha(contentAlpha)
            ) {
                if (errorMsg != null) {
                    RoxyBanner(message = errorMsg!!, isError = true, onDismiss = { errorMsg = null })
                }

                RoxyTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Email",
                    placeholder = "admin@roxybarber.com",
                    keyboardType = KeyboardType.Email,
                    leadingIcon = { Icon(Icons.Rounded.Email, null, tint = RoxyColors.TextSubtle) }
                )
                Spacer(Modifier.height(12.dp))
                RoxyTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Password",
                    keyboardType = KeyboardType.Password,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = RoxyColors.TextSubtle) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Tampilkan password",
                                tint = RoxyColors.TextSubtle
                            )
                        }
                    }
                )
                Spacer(Modifier.height(20.dp))
                RoxyPrimaryButton(
                    text = "Masuk",
                    loading = loading,
                    enabled = email.isNotBlank() && password.isNotBlank(),
                    icon = Icons.AutoMirrored.Rounded.Login,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        errorMsg = null
                        loading = true
                        scope.launch {
                            when (val res = repo.login(email.trim(), password)) {
                                is ApiResult.Success -> {
                                    repo.sessionStore.token = res.data.token
                                    repo.sessionStore.saveUser(res.data.user)
                                    repo.sessionStore.saveNavigation(res.data.navigation)
                                    repo.sessionStore.saveAppSettings(res.data.appSettings)
                                    onLoginSuccess(res.data)
                                }
                                is ApiResult.Error -> errorMsg = res.message
                            }
                            loading = false
                        }
                    }
                )
            }
        }
    }
}
