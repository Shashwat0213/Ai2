package com.nexusai.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusai.app.NexusUiState
import com.nexusai.app.R
import com.nexusai.app.ui.theme.Nexus

@Composable
fun AuthScreen(
    state: NexusUiState,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String, String) -> Unit,
    onGoogleSignIn: (android.content.Context) -> Unit,
    onForgotPassword: (String) -> Unit,
    onToggleMode: () -> Unit
) {
    val colors = Nexus.colors
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.cyan,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedLabelColor = colors.cyan,
        unfocusedLabelColor = colors.muted,
        cursorColor = colors.cyan,
        focusedContainerColor = colors.bg,
        unfocusedContainerColor = colors.bg
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E2044), colors.bg, colors.bg)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                    painter = painterResource(R.drawable.nexus_logo),
                    contentDescription = "NEXUS AI logo",
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                )
                Column {
                    Text("NEXUS AI", color = colors.text, fontWeight = FontWeight.Black, fontSize = 19.sp, letterSpacing = 0.8.sp)
                    Text("YOUR PERSONAL AI ASSISTANT", color = colors.muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                }
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = if (state.authModeSignup) "Create your account" else "Welcome back",
                color = colors.text,
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (state.authModeSignup) "Create your private NEXUS AI workspace." else "Sign in to continue to your AI workspace.",
                color = colors.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))
            if (state.authModeSignup) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full name") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!state.authModeSignup) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onForgotPassword(email) }, enabled = !state.authBusy) {
                        Text("Forgot password?", color = colors.cyan, fontSize = 11.sp)
                    }
                }
            } else {
                Spacer(Modifier.height(14.dp))
            }

            Button(
                onClick = {
                    if (state.authModeSignup) onSignUp(name, email, password)
                    else onSignIn(email, password)
                },
                enabled = !state.authBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Brush.horizontalGradient(listOf(colors.violet, colors.blue)), RoundedCornerShape(12.dp))
            ) {
                if (state.authBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text(
                        if (state.authModeSignup) "Create account" else "Sign in",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = colors.border)
                Text("  OR  ", color = colors.muted, fontSize = 10.sp)
                HorizontalDivider(modifier = Modifier.weight(1f), color = colors.border)
            }
            Spacer(Modifier.height(14.dp))

            OutlinedButton(
                onClick = { onGoogleSignIn(context) },
                enabled = !state.authBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("G", color = Color(0xFF55A5FF), fontWeight = FontWeight.Black, fontSize = 16.sp)
                Spacer(Modifier.size(8.dp))
                Text("Continue with Google", color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (state.authModeSignup) "Already have an account?" else "New to NEXUS AI?",
                    color = colors.muted,
                    fontSize = 12.sp
                )
                TextButton(onClick = onToggleMode) {
                    Text(
                        if (state.authModeSignup) "Sign in" else "Create account",
                        color = colors.cyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            if (state.authMessage.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.authMessage,
                    color = if (state.authIsError) colors.danger else colors.green,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "Your account and cloud history are private to you.",
                color = colors.muted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
