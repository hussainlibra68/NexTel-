package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.AiTaskState
import com.example.ui.ChatMessage
import com.example.ui.NexvueMainViewModel
import com.example.ui.theme.ClinicalWhite
import com.example.ui.theme.NexvueCyanAccent
import com.example.ui.theme.NexvueDeepNavy

@Composable
fun AiAssistantScreen(
    viewModel: NexvueMainViewModel,
    messages: List<ChatMessage>,
    streamingState: AiTaskState<String>
) {
    var inputText by remember { mutableStateOf("") }
    var useDeepThinking by remember { mutableStateOf(false) }

    val quickPrompts = listOf(
        "Compare NexVue UV HD Prime 1.56 vs Tri-Shield 3-in-1 coatings",
        "When is 1.67 or 1.74 recommended over 1.60 for -5.50D myopia?",
        "Explain Abbe value chromatic dispersion in high-index lenses",
        "Check Dual Vue Drive Plus features on nexvuelenses.uk"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header + Mode Toggle
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("NEXVUE OPTICAL AI ASSISTANT", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
                        Text(
                            if (useDeepThinking) "Deep Optical Reasoning (Gemini 4 Carbon)"
                            else "Search-Grounded Specs (Gemini 4 Hydrogen)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (useDeepThinking) Icons.Default.Psychology else Icons.Default.Search,
                            contentDescription = null,
                            tint = NexvueCyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = useDeepThinking,
                            onCheckedChange = { useDeepThinking = it }
                        )
                    }
                }
                Text(
                    "Educational & product specification support only. Not autonomous clinical diagnosis.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Quick Prompts
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.clickable {
                        viewModel.sendAssistantQuery(prompt, useDeepThinking)
                    }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Conversation List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { msg ->
                val isUser = msg.isUser
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) NexvueDeepNavy else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth(0.92f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (msg.modeLabel.isNotBlank()) {
                                Text(
                                    msg.modeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUser) NexvueCyanAccent else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isUser) ClinicalWhite else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            when (streamingState) {
                is AiTaskState.Loading -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Consulting optical intelligence...")
                        }
                    }
                }
                is AiTaskState.Streaming -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(0.92f)
                        ) {
                            Text(
                                text = streamingState.text,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is AiTaskState.Error -> {
                    item {
                        Text(streamingState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                else -> Unit
            }
        }

        // Message Composer
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask about Nexvue lenses, indices, or optical math...") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_input"),
                    maxLines = 3
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val q = inputText
                        inputText = ""
                        viewModel.sendAssistantQuery(q, useDeepThinking)
                    },
                    enabled = inputText.isNotBlank() && streamingState !is AiTaskState.Loading && streamingState !is AiTaskState.Streaming,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("assistant_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = NexvueCyanAccent)
                }
            }
        }
    }
}
