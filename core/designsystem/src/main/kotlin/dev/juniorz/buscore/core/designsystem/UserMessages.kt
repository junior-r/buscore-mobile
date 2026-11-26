package dev.juniorz.buscore.core.designsystem

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

enum class MessageKind { ERROR, WARN, SUCCESS, INFO }

data class UiAction(
    val label: UiText,
    val onClick: () -> Unit,
)

data class UiMessage(
    val text: UiText,
    val kind: MessageKind = MessageKind.ERROR,
    val action: UiAction? = null,
)

data class ShownMessage(
    val id: Long,
    val message: UiMessage,
)

/**
 * App-wide message queue (one per app, bound in Koin). ViewModels post, `BcMessageHost` shows:
 * at most three at once (the oldest leaves), and the same text is never stacked twice.
 */
class UserMessages {
    private val ids = AtomicLong(1)
    private val _shown = MutableStateFlow<List<ShownMessage>>(emptyList())
    val shown: StateFlow<List<ShownMessage>> = _shown.asStateFlow()

    fun show(message: UiMessage): Long {
        _shown.value.firstOrNull { it.message.text == message.text && it.message.kind == message.kind }?.let { return it.id }
        val entry = ShownMessage(ids.getAndIncrement(), message)
        _shown.update { (it + entry).takeLast(MAX_MESSAGES) }
        return entry.id
    }

    fun error(text: UiText): Long = show(UiMessage(text, MessageKind.ERROR))

    fun success(text: UiText): Long = show(UiMessage(text, MessageKind.SUCCESS))

    fun dismiss(id: Long) = _shown.update { list -> list.filterNot { it.id == id } }

    companion object {
        const val MAX_MESSAGES = 3
    }
}

private const val MIN_MS = 4_000L
private const val MAX_MS = 10_000L
private const val MIN_ERROR_MS = 6_000L

/**
 * How long a message stays: 1.5 s + 60 ms per character, between 4 and 10 s; errors at least 6 s;
 * never auto-dismissed when it has an action. Same rule as the web Toaster.
 */
fun messageDurationMs(
    text: String,
    kind: MessageKind,
    hasAction: Boolean,
): Long? {
    if (hasAction) return null
    val base = (1_500L + 60L * text.length).coerceIn(MIN_MS, MAX_MS)
    return if (kind == MessageKind.ERROR) maxOf(MIN_ERROR_MS, base) else base
}
