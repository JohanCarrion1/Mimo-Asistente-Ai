package com.kai.app.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kai.app.ui.components.buildMimoBlobPath
import com.kai.app.ui.theme.KaiBlue

/** Root overlay UI: either the tiny draggable bubble or the full panel. */
@Composable
fun OverlayRoot(
    controller: OverlayController,
    onDragBy: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val isOpen by controller.isOpen.collectAsState()
    Box(Modifier.fillMaxSize()) {
        if (isOpen) {
            OverlayPanel(controller = controller, onClose = { controller.setOpen(false) })
        } else {
            OverlayBubble(
                onDragBy = onDragBy,
                onDragEnd = onDragEnd,
                onTap = { controller.setOpen(true) },
            )
        }
    }
}

@Composable
private fun OverlayBubble(
    onDragBy: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
    onTap: () -> Unit,
) {
    var totalDrag by remember { mutableStateOf(Offset.Zero) }
    var dragged by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        totalDrag = Offset.Zero
                        dragged = false
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragged = true
                        totalDrag += amount
                        onDragBy(amount.x, amount.y)
                    },
                    onDragEnd = {
                        if (dragged) onDragEnd() else onTap()
                    },
                    onDragCancel = { dragged = false },
                )
            },
    ) {
        BubbleFace()
    }
}

/** The red→gold gradient bubble with the organic Mimo silhouette. */
@Composable
private fun BubbleFace(size: Dp = Dp.Unspecified) {
    val base = if (size != Dp.Unspecified) Modifier.size(size) else Modifier.fillMaxSize()
    Box(
        modifier = base
            .shadow(6.dp, CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFE53935), Color(0xFFF57C00), Color(0xFFFFC400)),
                ),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(9.dp)) {
            val scale = this.size.minDimension / 108f
            drawPath(
                buildMimoBlobPath(scale),
                color = Color(0xFF0B0B0D).copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun OverlayPanel(
    controller: OverlayController,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize().shadow(14.dp, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF1B1B1E),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Column(Modifier.fillMaxSize()) {
            PanelHeader(onClose = onClose)
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            MessagesList(controller, Modifier.weight(1f))
            InputRow(controller)
        }
    }
}

@Composable
private fun PanelHeader(onClose: () -> Unit) {
    val wakeStatus by com.kai.app.voice.WakeWordService.status.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BubbleFace(26.dp)
        Column {
            Text("Mimo", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                if (wakeStatus.startsWith("Dime")) "Escuchando…" else "¿En qué te ayudo?",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f),
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onClose) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Cerrar",
                tint = Color.White.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun MessagesList(controller: OverlayController, modifier: Modifier = Modifier) {
    val messages by controller.messages.collectAsState()
    val isThinking by controller.isThinking.collectAsState()

    Column(modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 12.dp,
                vertical = 10.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(messages) { index, msg ->
                MessageBubble(fromUser = msg.fromUser, text = msg.text)
            }
            if (isThinking) {
                item(key = "thinking") {
                    ThinkingBubble()
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(fromUser: Boolean, text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .background(
                    color = if (fromUser) KaiBlue else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (fromUser) 16.dp else 4.dp,
                        bottomEnd = if (fromUser) 4.dp else 16.dp,
                    ),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = text,
                color = if (fromUser) Color.White else Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ThinkingBubble() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Box(
            modifier = Modifier
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                "Mimo está pensando…",
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun InputRow(controller: OverlayController) {
    val input by controller.input.collectAsState()
    val isListening by controller.isListening.collectAsState()
    val isThinking by controller.isThinking.collectAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = controller::setInput,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Pídele algo a Mimo…", color = Color.White.copy(alpha = 0.4f)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
        )
        IconButton(onClick = controller::toggleMic, enabled = !isThinking) {
            Icon(
                Icons.Filled.Mic,
                contentDescription = "Hablar",
                tint = if (isListening) Color(0xFFE53935) else Color.White.copy(alpha = 0.8f),
            )
        }
        IconButton(onClick = controller::submit, enabled = input.isNotBlank() && !isThinking) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "Enviar",
                tint = if (input.isBlank() || isThinking) {
                    Color.White.copy(alpha = 0.3f)
                } else {
                    Color.White
                },
            )
        }
    }
}
