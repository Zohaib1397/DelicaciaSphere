package com.backcaps.delicaciasphere.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.ApiException
import com.backcaps.delicaciasphere.core.MessageAnswer
import com.backcaps.delicaciasphere.core.Show
import kotlinx.coroutines.launch

/** Runs one piece of work at a time, and keeps its problem to show. */
class Work { var busy by mutableStateOf(false); var problem by mutableStateOf<String?>(null) }
@Composable fun rememberWork(): Pair<Work, (suspend () -> Unit) -> Unit> {
    val work = remember { Work() }
    val scope = rememberCoroutineScope()
    return work to { block ->
        if (!work.busy) { work.busy = true; work.problem = null; scope.launch { try { block() } catch (e: ApiException) { work.problem = e.message } finally { work.busy = false } } }
    }
}

@Composable fun AuthFlow() {
    var signup by rememberSaveable { mutableStateOf(false) }
    Doodle(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxSize().safeDrawingPadding().scrollable().padding(16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.logo), if (LocalApp.current.isPartner) "Delicacia Partner" else "Delicacia Sphere", Modifier.width(if (signup) 120.dp else 170.dp))
            AnimatedContent(signup, label = "form") { if (it && LocalApp.current.isPartner) com.backcaps.delicaciasphere.partner.Apply { signup = false } else if (it) Signup { signup = false } else Login { signup = true } }
        }
    }
}

@Composable fun FormTitle(text: String, note: String) = Column(Modifier.padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(text, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta); Text(note, color = Grey, fontSize = 14.sp) }

@Composable private fun Login(onSignup: () -> Unit) {
    val app = LocalApp.current
    var login by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var forgot by remember { mutableStateOf(false) }
    val (work, run) = rememberWork()
    val submit = { if (login.isBlank() || password.isEmpty()) work.problem = "Enter your email or phone number, and your password." else run { app.login(login.trim(), password) } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FormTitle("Welcome back", if (app.isPartner) "Log in to your shop or your deliveries" else "Log in to order your favorites")
        Field(login, { login = it }, "Email or phone number", Icons.Outlined.Email, type = KeyboardType.Email, prompt = "you@example.com or 0300 1234567")
        Field(password, { password = it }, "Password", Icons.Outlined.Lock, type = KeyboardType.Password, prompt = "Your password", onDone = submit)
        Problem(work.problem)
        TextButton({ forgot = true }, Modifier.align(Alignment.End)) { Text("Forgot password?", color = Grey) }
        PrimaryButton("Login", busy = work.busy, onClick = submit)
        if (app.isPartner) SoftButton("Join as a shop or driver", onClick = onSignup)
        else { SoftButton("Continue as Guest") { app.continueAsGuest() }; TextButton(onSignup) { Text("Don't have an account? Signup") } }
    }
    if (forgot) ForgotPassword(login.takeIf { '@' in it }.orEmpty()) { forgot = false }
}

@Composable private fun Signup(onLogin: () -> Unit) {
    val app = LocalApp.current
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var agrees by rememberSaveable { mutableStateOf(false) }
    val (work, run) = rememberWork()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FormTitle("Create your account", "It takes less than a minute")
        Field(name, { name = it }, "Full name", Icons.Outlined.Person, prompt = "Ayesha Khan")
        Field(email, { email = it }, "Email address", Icons.Outlined.Email, type = KeyboardType.Email, prompt = "you@example.com")
        Field(phone, { phone = it }, "Phone number", type = KeyboardType.Phone, prefix = "+92", prompt = "3XX XXXXXXX")
        Field(password, { password = it }, "Password", Icons.Outlined.Lock, type = KeyboardType.Password, prompt = "Your password")
        Small("At least 8 characters, with letters and numbers.", Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(agrees, { agrees = it }); Text("I agree to the terms & conditions", color = Grey) }
        Problem(work.problem)
        PrimaryButton("Signup", busy = work.busy) {
            if (!agrees) work.problem = "Please agree to the terms & conditions." else run { app.register(name.trim(), email.trim(), Show.localPhone(phone), password) }
        }
        TextButton(onLogin) { Text("Already have an account? Login") }
    }
}

@Composable private fun ForgotPassword(start: String, onClose: () -> Unit) {
    val app = LocalApp.current
    var email by remember { mutableStateOf(start) }
    val (work, run) = rememberWork()
    AlertDialog(onClose, title = { Text("Forgot password?") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("We will email you a link to set a new one.")
            Field(email, { email = it }, "Email address", Icons.Outlined.Email, type = KeyboardType.Email, prompt = "you@example.com")
            Problem(work.problem)
        }
    }, confirmButton = { TextButton({ run { app.notice = app.api.post<MessageAnswer>("auth/forgot-password", mapOf("email" to email.trim())).message; onClose() } }, enabled = !work.busy) { Text("Send the link") } },
        dismissButton = { TextButton(onClose) { Text("Close") } })
}
