// Travel Saathi chat: live AI when the server has a key, built-in guide otherwise.
package com.travelos.india.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.travelos.india.data.ChatMessage
import com.travelos.india.data.SaathiGuide
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.components.ChipRow
import com.travelos.india.ui.components.Field
import com.travelos.india.ui.components.GhostButton
import com.travelos.india.ui.components.Note
import com.travelos.india.ui.components.PrimaryButton
import com.travelos.india.ui.components.Tag
import com.travelos.india.ui.theme.Tos

@Composable
private fun Bubble(message: ChatMessage) {
    val mine = message.role == "user"
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        SelectionContainer {
            Text(
                message.content, style = MaterialTheme.typography.bodyLarge, color = if (mine) Tos.c.onAccent else Tos.c.text,
                modifier = Modifier.widthIn(max = 320.dp).clip(shape)
                    .then(if (mine) Modifier.background(Tos.c.gradient) else Modifier.background(Tos.c.panel).border(1.dp, Tos.c.line, shape))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
fun SaathiScreen(viewModel: AppViewModel) {
    val state = viewModel.state
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val greeting = ChatMessage("assistant", "Namaste! 🙏 I am your Travel Saathi. Ask me about places, stays, food, visas, safety or how to book.")
    val messages = listOf(greeting) + state.chat

    LaunchedEffect(messages.size) { list.animateScrollToItem(messages.size - 1) }

    fun send(text: String) {
        viewModel.sendChat(text)
        input = ""
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🤖 Travel Saathi", style = MaterialTheme.typography.titleLarge, color = Tos.c.text)
                Tag(if (state.liveAi) "LIVE AI" else "GUIDE MODE")
            }
            if (state.chat.isNotEmpty()) GhostButton("✏️ New chat") { viewModel.clearChat() }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f), list, PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages) { Bubble(it) }
            if (state.chatBusy) item { Note("Saathi is typing…") }
        }
        Box(Modifier.padding(horizontal = 16.dp)) { ChipRow(SaathiGuide.chips, null, { it }) { send(it) } }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Field(input, { input = it }, "Ask your Saathi", Modifier.weight(1f))
            PrimaryButton("Send", Modifier, enabled = input.isNotBlank() && !state.chatBusy) { send(input) }
        }
    }
}
