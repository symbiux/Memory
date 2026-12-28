package com.symbiux.memory.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
import com.symbiux.memory.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

// Short message shown after every user action, with optional Undo button.
@Immutable
data class MemoryMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val durationMillis: Long = 4000L
)

// Holds the currently visible message and replaces it cleanly when a new action runs.
class MemoryMessageState {
    var current by mutableStateOf<MemoryMessage?>(null)
        private set

    fun show(
        text: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        durationMillis: Long = 4000L
    ) {
        current = MemoryMessage(
            text = text,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMillis = durationMillis
        )
    }

    fun dismiss() {
        current = null
    }
}

@Composable
fun rememberMemoryMessageState(): MemoryMessageState = remember { MemoryMessageState() }

// Shared dark pill message with check icon and soft-blue Undo action (matches 25-Message-with-Undo).
@Composable
fun MemoryMessageBanner(
    state: MemoryMessageState,
    modifier: Modifier = Modifier
) {
    val message = state.current
    val reduceMotion = LocalReduceMotion.current
    val isDark = LocalIsDarkTheme.current

    LaunchedEffect(message?.id) {
        if (message != null) {
            delay(message.durationMillis)
            if (state.current?.id == message.id) {
                state.dismiss()
            }
        }
    }

    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = if (reduceMotion) {
            EnterTransition.None
        } else {
            fadeIn(spring()) + slideInVertically(spring()) { it / 2 }
        },
        exit = if (reduceMotion) {
            ExitTransition.None
        } else {
            fadeOut(spring()) + slideOutVertically(spring()) { it / 2 }
        }
    ) {
        val visibleMsg = message ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isDark) FloatingPillDark else FloatingPillLight,
            contentColor = Color.White,
            shadowElevation = 10.dp,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("memory_message_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(start = 18.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = visibleMsg.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                )
                if (visibleMsg.actionLabel != null && visibleMsg.onAction != null) {
                    TextButton(
                        onClick = {
                            visibleMsg.onAction.invoke()
                            state.dismiss()
                        },
                        modifier = Modifier.testTag("memory_message_action")
                    ) {
                        Text(
                            text = visibleMsg.actionLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF8CA7FF)
                        )
                    }
                }
            }
        }
    }
}
