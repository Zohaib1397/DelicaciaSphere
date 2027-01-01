package com.backcaps.delicaciasphere.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.core.*
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable fun UserPicture(user: AccountUser, size: Dp) =
    if (user.avatarUrl != null) RemoteImage(user.avatarUrl, Modifier.size(size).clip(CircleShape), name = user.fullName) else InitialAvatar(user.fullName, size)

/** Says plainly when the server does not have an endpoint yet. */
private suspend fun <T> account(work: suspend () -> T): T = try { work() } catch (e: ApiException) {
    if (e.isMissing) throw ApiException(0, "This is not ready on the server yet. Please write to our support team in Chats.") else throw e
}

@Composable fun PersonalInfoScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    val user = app.user
    var name by rememberSaveable { mutableStateOf(user?.fullName.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(Show.localPhone(user?.phoneNumber.orEmpty()).drop(1)) }
    var form by remember { mutableStateOf<String?>(null) }
    val (work, run) = rememberWork()
    val (picture, runPicture) = rememberWork()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runPicture { app.user = account { app.api.upload<UserAnswer>("account/avatar", "image", squareJpeg(context, uri)) }.user }
    }
    val changed = user != null && (name.trim() != user.fullName || Show.localPhone(phone) != Show.localPhone(user.phoneNumber.orEmpty()))

    Screen("Personal info", bottom = {
        Problem(work.problem ?: picture.problem)
        PrimaryButton("Save changes", busy = work.busy, enabled = changed) {
            run {
                app.user = account { app.api.put<UserAnswer>("account/profile", mapOf("full_name" to name.trim(), "phone_number" to Show.localPhone(phone))) }.user
                app.notice = "Your changes are saved."
            }
        }
    }) { padding ->
        Scroll(padding) {
            if (user == null) return@Scroll
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                Box(Modifier.press(!picture.busy) { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.semantics { contentDescription = "Change my picture" }) {
                    UserPicture(user, 104.dp)
                    if (picture.busy) Box(Modifier.size(104.dp).background(Color(0x59000000), CircleShape), Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), Color.White, 3.dp) }
                    Icon(Icons.Default.PhotoCamera, null, Modifier.align(Alignment.BottomEnd).size(36.dp).background(Color.White, CircleShape).padding(2.5.dp).background(accent, CircleShape).padding(7.dp), Color.White)
                }
                if (user.avatarUrl != null) ChipButton("Remove picture", soft = true, enabled = !picture.busy) { runPicture { app.user = account { app.api.delete<UserAnswer>("account/avatar") }.user } }
            }
            Field(name, { name = it }, "Full name", Icons.Outlined.Person, prompt = "Ayesha Khan")
            Field(phone, { phone = it }, "Phone number", type = KeyboardType.Phone, prefix = "+92", prompt = "3XX XXXXXXX")
            Row(Modifier.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { IconCircle(Icons.Default.Email, size = 40.dp); Column { Small("Email address"); Text(user.email, fontWeight = FontWeight.Medium) } }
            if (app.needsEmailVerification) SoftButton("Correct my email", icon = Icons.Outlined.Edit) { form = "email" }
            SoftButton("Change password", icon = Icons.Outlined.Lock) { form = "password" }
            // Shops and drivers ask our team, because money may still be owed.
            if (!app.isPartner) SoftButton("Delete my account", icon = Icons.Outlined.Delete, red = true) { form = "delete" }
        }
    }
    form?.let { kind -> AccountDialog(kind) { form = null } }
}

@Composable private fun AccountDialog(kind: String, onClose: () -> Unit) {
    val app = LocalApp.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    val (work, run) = rememberWork()
    val (title, text, button) = when (kind) {
        "delete" -> Triple("Delete account?", "Your login, addresses, favorites and chats are removed for good. This cannot be undone.", "Delete for good")
        "email" -> Triple("Correct my email", "We will send a new link to this address.", "Send the link")
        else -> Triple("Change password", "Your other phones and browsers will have to sign in again.", "Save password")
    }
    val ready = password.isNotEmpty() && (kind != "email" || email.isNotBlank()) && (kind != "password" || new.isNotEmpty())
    AlertDialog(onClose, title = { Text(title) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text)
            if (kind == "email") Field(email, { email = it }, "Email address", Icons.Outlined.Email, type = KeyboardType.Email, prompt = "you@example.com")
            Field(password, { password = it }, if (kind == "password") "Password now" else "Your password", Icons.Outlined.Lock, type = KeyboardType.Password)
            if (kind == "password") Field(new, { new = it }, "New password", Icons.Outlined.LockReset, type = KeyboardType.Password, prompt = "8 letters and numbers")
            Problem(work.problem)
        }
    }, dismissButton = { TextButton(onClose) { Text("Close") } }, confirmButton = {
        TextButton({
            run {
                when (kind) {
                    "delete" -> app.deleteAccount(password)
                    "email" -> {
                        app.notice = app.api.put<MessageAnswer>("auth/email", mapOf("email" to email.trim(), "current_password" to password)).message
                        app.attempt { app.user = app.api.get<MeAnswer>("auth/me").user }
                        onClose()
                    }
                    else -> {
                        account { app.api.call("PUT", "account/password", mapOf("current_password" to password, "password" to new)) }
                        app.notice = "Your password is changed."
                        onClose()
                    }
                }
            }
        }, enabled = ready && !work.busy) { Text(button, color = if (kind == "delete") Red else accent) }
    })
}

/** The middle of the picture, small enough to send quickly. */
suspend fun squareJpeg(context: Context, uri: Uri) = jpeg(context, uri, 800) { p -> minOf(p.width, p.height).let { Bitmap.createBitmap(p, (p.width - it) / 2, (p.height - it) / 2, it, it) } }
/** A receipt: a PDF as it is, or a picture that is still easy to read. */
suspend fun receiptFile(context: Context, uri: Uri): ByteArray {
    if (context.contentResolver.getType(uri) != "application/pdf") return jpeg(context, uri, 2000) { it }
    val file = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() } ?: throw ApiException(0, "This file could not be opened. Choose another one.")
    if (file.size > 5 * 1024 * 1024) throw ApiException(0, "The receipt can be up to 5 MB.")
    return file
}
/** The whole picture, at most this many pixels on its long side. */
suspend fun wideJpeg(context: Context, uri: Uri) = jpeg(context, uri, 1600) { it }

/** Like the whole picture, but one with a clear background keeps it. */
suspend fun clearPicture(context: Context, uri: Uri) = jpeg(context, uri, 1200, keepsClear = true) { it }

/** A JPEG has no clear parts; without this they turn black. */
private fun onWhite(p: Bitmap) = if (!p.hasAlpha()) p else Bitmap.createBitmap(p.width, p.height, Bitmap.Config.ARGB_8888).also { new -> android.graphics.Canvas(new).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(p, 0f, 0f, null) } }

private suspend fun jpeg(context: Context, uri: Uri, most: Int, keepsClear: Boolean = false, cut: (Bitmap) -> Bitmap): ByteArray = withContext(Dispatchers.IO) {
    try {
        val picture = if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize((minOf(info.size.width, info.size.height) / most).coerceAtLeast(1))
        } else @Suppress("DEPRECATION") MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        val part = cut(picture)
        val scale = most / maxOf(part.width, part.height).toFloat()
        val small = if (scale < 1) Bitmap.createScaledBitmap(part, (part.width * scale).toInt().coerceAtLeast(1), (part.height * scale).toInt().coerceAtLeast(1), true) else part
        ByteArrayOutputStream().also { if (keepsClear && small.hasAlpha()) small.compress(Bitmap.CompressFormat.PNG, 100, it) else onWhite(small).compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    } catch (e: Exception) { throw ApiException(0, "This picture could not be opened. Choose another one.").apply { initCause(e) } }
}

/** Questions the admin answers on the website, and the way to our team. */
@Composable fun HelpScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    val loaded = rememberLoaded(name = "faqs") { try { app.api.get<ListAnswer<Faq>>("faqs").data } catch (e: ApiException) { if (e.isMissing) emptyList() else throw e } }
    Screen("Help", "Answers to common questions", bottom = { SoftButton("Chat with our team", icon = Icons.Outlined.SupportAgent) { go(ChatsRoute) } }) { padding ->
        Scroll(padding) {
            loaded.Show { faqs ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (faqs.isEmpty()) Empty(Icons.AutoMirrored.Outlined.HelpOutline, "No questions here yet", "Our team is happy to help you in a chat.")
                    faqs.forEach { faq ->
                        val isOpen = open == faq.id
                        CardColumn(Modifier.press(label = if (isOpen) "Hide the answer" else "Show the answer") { open = if (isOpen) null else faq.id }, 8.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(faq.question, Modifier.weight(1f), fontWeight = FontWeight.Medium); Icon(if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, tint = Grey) }
                            if (isOpen) Text(faq.answer, color = Grey, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
