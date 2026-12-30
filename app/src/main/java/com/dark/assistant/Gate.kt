package com.dark.assistant

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun Gate(content: @Composable () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var signedIn by remember { mutableStateOf(Token.load(c) != null) }
    var state by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    fun logout() { Token.clear(c); signedIn = false; state = null }
    suspend fun load(path: String, body: JSONObject? = null) {
        try { state = api(c, path, body); error = "" }
        catch (e: Exception) {
            error = e.message ?: "Network error"
            if (e is ApiError && e.code == 401) logout()
            if (e is ApiError && e.code == 403) state = null
        }
    }
    fun auth(path: String) = scope.launch {
        busy = true
        try {
            val body = deviceInfo(c).put("name", name).put("email", email).put("password", pass)
            Token.save(c, api(c, path, body).getString("token"))
            pass = ""; error = ""; signedIn = true
        } catch (e: Exception) { error = e.message ?: "Network error" }
        busy = false
    }
    // Recheck with the server every minute, so expiry and blocking take effect
    LaunchedEffect(signedIn) { while (signedIn) { load("status"); delay(60_000) } }

    val s = state
    if (signedIn && s?.optBoolean("allowed") == true) { content(); return }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("DARK AI", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        if (!signedIn) {
            OutlinedTextField(name, { name = it }, label = { Text("Name (for new account)") })
            OutlinedTextField(email, { email = it }, label = { Text("Email") })
            OutlinedTextField(pass, { pass = it }, label = { Text("Password (8+)") },
                visualTransformation = PasswordVisualTransformation())
            Button({ auth("login") }, enabled = !busy) { Text("Log in") }
            OutlinedButton({ auth("register") }, enabled = !busy) { Text("Create account") }
        } else {
            val status = s?.optString("status")
            if (status == "expired") {
                Text("Your DARK AI free trial or license has expired. Enter an activation code to continue.")
                OutlinedTextField(code, { code = it }, label = { Text("Activation code") })
                Button({ scope.launch { load("activate", JSONObject().put("code", code)) } }) { Text("Activate") }
            } else if (s != null) {
                Text("DARK AI is under maintenance. Please try again later.")
            } else if (error.isEmpty()) CircularProgressIndicator()
            Button({ scope.launch { load("status") } }) { Text("Check again") }
            TextButton({ logout() }) { Text("Log out") }
        }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}
