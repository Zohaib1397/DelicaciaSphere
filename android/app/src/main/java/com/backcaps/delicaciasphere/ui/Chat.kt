package com.backcaps.delicaciasphere.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*
import kotlinx.coroutines.*

@Composable fun ChatsScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    TabScreen {
        ScreenTitle("Chats")
        if (!app.isSignedIn) { SignInPrompt("Chat with shops, drivers and our support team."); return@TabScreen }
        val threads = rememberLoaded(app.user?.id, name = "chats", alwaysAsks = true) {
            try { return@rememberLoaded app.api.get<ListAnswer<ChatThread>>("chats").data.also { app.refreshUnread() } } catch (e: ApiException) { if (!e.isMissing) throw e }
            // A server without the list: the running orders are asked for theirs.
            coroutineScope {
                val support = app.api.get<SupportAnswer>("support").conversation
                val running = app.api.get<PagedAnswer<Order>>("orders").data.filter { it.isRunning }.take(5)
                val chats = running.map { async { try { app.api.get<OrderAnswer>("orders/${it.orderNumber}").chats } catch (_: ApiException) { emptyList() } } }.awaitAll().flatten().distinctBy { it.id }.sortedByDescending { it.id }
                app.refreshUnread()
                chats + ChatThread(support.id, null, support.title)
            }
        }
        threads.Show { list ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                list.forEach { t ->
                    Row(Modifier.press { go(ChatRoute(t.id, t.title)) }.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        IconCircle(when (t.kind) { "driver" -> Icons.Default.DeliveryDining; "shop" -> Icons.Default.Storefront; else -> Icons.Default.SupportAgent }, size = 46.dp)
                        Column(Modifier.weight(1f)) { Text(t.title, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold); Small(t.lastMessage ?: when (t.kind) { "driver" -> "Your driver"; "shop" -> "The shop"; else -> "We are here to help" }, lines = 1) }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) { t.lastMessageAt?.let { Text(Show.time(it), color = Grey, fontSize = 10.5.sp) }; CountBadge(t.unread) }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Grey)
                    }
                }
                Small("Chats with the shop and driver appear here while an order is running.")
            }
        }
    }
}

private class KeptChat(val messages: List<ChatMessage>, val older: Boolean, val notice: String?)

@Composable fun ChatScreen(id: Int, title: String) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val old = remember { app.kept["chat/$id"]?.value as KeptChat? }
    var messages by remember { mutableStateOf(old?.messages) }
    var older by remember { mutableStateOf(old?.older ?: false) }
    var notice by remember { mutableStateOf(old?.notice) }
    var problem by remember { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    val (work, run) = rememberWork()
    fun merge(new: List<ChatMessage>) { messages = (messages.orEmpty() + new).associateBy { it.id }.values.sortedBy { it.id } }
    suspend fun loadNew() {
        val last = messages?.lastOrNull()?.id
        val visit = app.visit
        try {
            val answer = app.api.get<MessagesAnswer>("chats/$id/messages", if (last != null) mapOf("after" to "$last") else emptyMap())
            if (last == null) older = answer.hasOlder
            merge(answer.messages)
            notice = answer.notice
            app.keep("chat/$id", KeptChat(messages.orEmpty(), older, notice), visit)
            if (last == null || answer.messages.isNotEmpty()) { app.api.call("PUT", "chats/$id/read"); app.refreshUnread() }
        } catch (e: ApiException) { if (messages == null) problem = e.message }
    }
    LaunchedEffect(id) { app.live.listen("private-conversation.$id") { scope.launch { loadNew() } } }
    LaunchedEffect(id) { while (true) { loadNew(); delay(if (app.config?.live == null) 8_000 else 45_000) } }

    Screen(title, bottom = {
        notice?.let { Small(it, Modifier.fillMaxWidth(), align = TextAlign.Center) } ?: Column {
            Problem(work.problem)
            Row(Modifier.clip(RoundedCornerShape(27.dp)).background(Canvas).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(text, { text = it.take(1000) }, Modifier.weight(1f), placeholder = { Text("Write message here") }, maxLines = 4,
                    colors = TextFieldDefaults.colors(focusedContainerColor = Canvas, unfocusedContainerColor = Canvas, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
                RoundIcon(Icons.AutoMirrored.Filled.Send, "Send", solid = true, size = 46.dp, enabled = text.isNotBlank() && !work.busy) { run { app.api.call("POST", "chats/$id/messages", mapOf("message" to text.trim())); text = ""; loadNew() } }
            }
        }
    }) { padding ->
        val list = messages
        if (list == null) { Box(Modifier.padding(padding)) { if (problem != null) Problem(problem) else Spinner() }; return@Screen }
        LazyColumn(Modifier.fillMaxSize().padding(padding), reverseLayout = true, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.isEmpty()) item { Empty(Icons.Outlined.QuestionAnswer, "Say hello", "Write a message to start.") }
            items(list.asReversed(), key = { it.id }) { m ->
                Column(Modifier.fillMaxWidth().padding(start = if (m.isMine) 50.dp else 0.dp, end = if (m.isMine) 0.dp else 50.dp), horizontalAlignment = if (m.isMine) Alignment.End else Alignment.Start) {
                    val shape = RoundedCornerShape(16.dp, 16.dp, if (m.isMine) 3.dp else 16.dp, if (m.isMine) 16.dp else 3.dp)
                    Text(m.text, (if (m.isMine) Modifier.background(accent, shape) else Modifier.background(Color.White, shape).border(1.dp, Line, shape)).padding(14.dp, 9.dp), if (m.isMine) Color.White else Ink, fontSize = 14.5.sp)
                    Text(Show.time(m.sentAt), fontSize = 11.sp, color = Grey)
                }
            }
            if (older) item { TextButton({ scope.launch { app.attempt { app.api.get<MessagesAnswer>("chats/$id/messages", mapOf("before" to "${list.first().id}")).let { older = it.hasOlder; merge(it.messages) } } } }) { Text("Earlier messages") } }
        }
    }
}
