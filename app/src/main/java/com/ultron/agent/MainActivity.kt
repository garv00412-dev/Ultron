package com.ultron.agent

import android.content.Intent
import android.Manifest
import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UltronTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0B1020)
                ) {
                    val context = LocalContext.current
                    UltronScreen(
                        onAccessibility = {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        onOverlay = {
                            startActivity(Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package=$packageName")
                            ))
                        },
                        onMicrophone = {
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package=$packageName")
                            })
                        },
                        onLaunchApp = ::launchApp,
                        onSystemAction = ::runSystemAction
                    )
                }
            }
        }
    }

    private fun launchApp(query: String): Boolean {
        val launcher = packageManager
            .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .firstOrNull { resolve ->
                resolve.loadLabel(packageManager).toString().contains(query, ignoreCase = true)
            }
        val launchIntent = launcher?.activityInfo?.packageName?.let {
            packageManager.getLaunchIntentForPackage(it)
        }
        if (launchIntent == null) return false
        return try {
            startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun runSystemAction(action: Int): Boolean {
        return UltronAccessibilityService.instance?.performGlobalAction(action) == true
    }
}

data class ChatMessage(val text: String, val fromUser: Boolean)

@Composable
fun UltronTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = Color(0xFF8B5CF6),
            secondary = Color(0xFF22D3EE),
            surface = Color(0xFF111827),
            onSurface = Color(0xFFF8FAFC)
        ),
        content = content
    )
}

@Composable
fun UltronScreen(
    onAccessibility: () -> Unit,
    onOverlay: () -> Unit,
    onMicrophone: () -> Unit,
    onLaunchApp: (String) -> Boolean,
    onSystemAction: (Int) -> Boolean
) {
    val messages = remember {
        mutableStateListOf(
            ChatMessage("Hello. I’m Ultron. I can open apps and control approved system actions.", false)
        )
    }
    var input by remember { mutableStateOf("") }

    fun sendMessage(message: String) {
        if (message.isBlank()) return
        messages += ChatMessage(message.trim(), true)
        val reply = processCommand(message, onLaunchApp, onSystemAction)
        messages += ChatMessage(reply, false)
        input = ""
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val speech = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!speech.isNullOrBlank()) sendMessage(speech)
    }
    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            messages += ChatMessage("Microphone permission is required for voice commands.", false)
            return@rememberLauncherForActivityResult
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Give Ultron a command")
        }
        try {
            if (intent.resolveActivity(context.packageManager) == null) {
                messages += ChatMessage("No speech recognizer is available on this device.", false)
            } else {
                speechLauncher.launch(intent)
            }
        } catch (_: ActivityNotFoundException) {
            messages += ChatMessage("No speech recognizer is available on this device.", false)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Color(0xFF7C4DFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("U", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("ULTRON", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Personal phone agent", color = Color(0xFF94A3B8))
            }
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                PermissionCard(
                    "Accessibility",
                    "Required for Back, Home and on-screen actions",
                    onAccessibility
                )
            }
            item {
                PermissionCard(
                    "Overlay",
                    "Required for the floating assistant",
                    onOverlay
                )
            }
            item {
                PermissionCard(
                    "Microphone",
                    "Required for voice commands",
                    onMicrophone
                )
            }
            items(messages) { message ->
                ChatBubble(message)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask Ultron...") },
                shape = RoundedCornerShape(24.dp),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                modifier = Modifier.size(48.dp).background(Color(0xFF7C4DFF), CircleShape)
            ) {
                Icon(Icons.Default.Mic, contentDescription = "Voice command", tint = Color.White)
            }
            IconButton(onClick = { sendMessage(input) }) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = Color(0xFF22D3EE))
            }
        }
    }
}

@Composable
private fun PermissionCard(title: String, subtitle: String, onEnable: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Medium)
                Text(subtitle, color = Color(0xFF94A3B8))
            }
            Button(onClick = onEnable) { Text("Enable") }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (message.fromUser) Color(0xFF7C4DFF) else Color(0xFF1E293B)
            ),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.fromUser) 18.dp else 4.dp,
                bottomEnd = if (message.fromUser) 4.dp else 18.dp
            )
        ) {
            Text(
                message.text,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                color = Color.White
            )
        }
    }
}
