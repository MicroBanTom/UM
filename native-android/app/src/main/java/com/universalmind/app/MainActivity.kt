package com.universalmind.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private val Violet = Color(0xFF9B7BFF)
private val DarkBackground = Color(0xFF111116)
private val DarkSurface = Color(0xFF1B1B23)

class MainActivity : ComponentActivity() {
    private val database by lazy { ChatDatabase.create(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UniversalMindApp(database) }
    }
}

@Composable
private fun UniversalMindApp(database: ChatDatabase) {
    var darkTheme by rememberSaveable { mutableStateOf(true) }
    MaterialTheme(
        colorScheme = if (darkTheme) {
            androidx.compose.material3.darkColorScheme(
                primary = Violet,
                background = DarkBackground,
                surface = DarkSurface,
            )
        } else {
            androidx.compose.material3.lightColorScheme(primary = Color(0xFF6941C6))
        },
    ) {
        ChatScreen(database, darkTheme) { darkTheme = !darkTheme }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScreen(database: ChatDatabase, darkTheme: Boolean, onToggleTheme: () -> Unit) {
    val dao = remember(database) { database.chatDao() }
    val chatsFlow = remember(dao) { dao.observeChats() }
    val chats by chatsFlow.collectAsState(initial = emptyList())
    var chatsInitialized by rememberSaveable { mutableStateOf(false) }
    var selectedChatId by rememberSaveable { mutableStateOf<Long?>(null) }
    var draft by rememberSaveable { mutableStateOf("") }
    var renameChat by remember { mutableStateOf<Chat?>(null) }
    var renameText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val messagesFlow = remember(selectedChatId) {
        selectedChatId?.let(dao::observeMessages) ?: flowOf(emptyList())
    }
    val messages by messagesFlow.collectAsState(initial = emptyList())

    LaunchedEffect(dao) {
        val savedChats = chatsFlow.first()
        selectedChatId = savedChats.firstOrNull()?.id
            ?: dao.createChat(Chat())
        chatsInitialized = true
    }

    LaunchedEffect(chats, chatsInitialized) {
        if (chatsInitialized && chats.isNotEmpty() &&
            (selectedChatId == null || chats.none { it.id == selectedChatId })
        ) {
            selectedChatId = chats.first().id
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("UM", color = Violet, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Universal Mind", style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(onClick = onToggleTheme) {
                        Text(if (darkTheme) "☼" else "☾", fontSize = 20.sp)
                    }
                }
                Button(
                    onClick = {
                        scope.launch {
                            selectedChatId = dao.createChat(Chat())
                            drawerState.close()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Новый чат")
                }
                Text(
                    "История",
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
                LazyColumn {
                    items(chats, key = { it.id }) { chat ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (chat.id == selectedChatId) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                                .clickable {
                                    selectedChatId = chat.id
                                    scope.launch { drawerState.close() }
                                }
                                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(chat.title, Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = {
                                renameText = chat.title
                                renameChat = chat
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Переименовать чат")
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    dao.deleteChat(chat.id)
                                    if (chats.size == 1) {
                                        selectedChatId = dao.createChat(Chat())
                                    }
                                }
                            }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Удалить чат")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(chats.firstOrNull { it.id == selectedChatId }?.title ?: "Universal Mind", maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Открыть меню")
                        }
                    },
                )
            },
            bottomBar = {
                MessageComposer(
                    value = draft,
                    onValueChange = { draft = it },
                    onSend = {
                        val chatId = selectedChatId
                        val message = draft.trim()
                        if (chatId != null && message.isNotEmpty()) {
                            draft = ""
                            scope.launch {
                                val userMessage = ChatMessage(chatId = chatId, role = "user", content = message)
                                dao.addMessage(userMessage)
                                val currentChat = chats.firstOrNull { it.id == chatId }
                                if (currentChat?.title == "Новый чат") {
                                    dao.renameChat(chatId, message.take(36), System.currentTimeMillis())
                                } else {
                                    dao.touchChat(chatId, System.currentTimeMillis())
                                }
                                val result = UmApiClient.send(
                                    conversationId = chatId.toString(),
                                    message = message,
                                    history = messages,
                                )
                                dao.addMessage(
                                    ChatMessage(
                                        chatId = chatId,
                                        role = if (result.text != null) "assistant" else "error",
                                        content = result.text
                                            ?: result.error
                                            ?: "Сервер UM вернул неизвестный ответ.",
                                    ),
                                )
                            }
                        }
                    },
                )
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (messages.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(color = Violet.copy(alpha = 0.16f), shape = CircleShape) {
                                Text("UM", Modifier.padding(horizontal = 20.dp, vertical = 13.dp), color = Violet, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                            }
                            Spacer(Modifier.height(18.dp))
                            Text("Чем могу помочь?", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(8.dp))
                            Text("Напишите сообщение, чтобы начать диалог", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Text("Получи ответы от серверной модели UM", color = Violet, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
                    ) {
                        items(messages, key = { it.id }) { message ->
                            MessageBubble(message)
                        }
                    }
                }
            }
        }
    }

    renameChat?.let { chat ->
        AlertDialog(
            onDismissRequest = { renameChat = null },
            title = { Text("Переименовать чат") },
            text = {
                BasicTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val title = renameText.trim()
                    if (title.isNotEmpty()) {
                        scope.launch { dao.renameChat(chat.id, title, System.currentTimeMillis()) }
                    }
                    renameChat = null
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { renameChat = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.88f),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) Violet.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
            ),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    when (message.role) {
                        "user" -> "Вы"
                        "error" -> "Ошибка"
                        else -> "UM"
                    },
                    color = when (message.role) {
                        "user" -> Violet
                        "error" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(message.content)
            }
        }
    }
}

@Composable
private fun MessageComposer(value: String, onValueChange: (String) -> Unit, onSend: () -> Unit) {
    Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    decorationBox = { inner ->
                        Box {
                            if (value.isEmpty()) Text("Сообщение для UM", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onSend,
                    modifier = Modifier.size(40.dp).background(Violet, CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Отправить", tint = Color.White)
                }
            }
        }
    }
}
