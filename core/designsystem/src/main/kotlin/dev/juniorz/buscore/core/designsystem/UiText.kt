package dev.juniorz.buscore.core.designsystem

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Text a ViewModel hands to the UI without knowing the language: a string resource (with
 * arguments), a plural, or raw text that comes from the server (transcripts, concept names).
 * Resolved in composables, so it follows the per-app language.
 */
sealed interface UiText {
    data class Res(
        @param:StringRes val id: Int,
        val args: List<Any> = emptyList(),
    ) : UiText

    data class Plural(
        @param:PluralsRes val id: Int,
        val count: Int,
        val args: List<Any> = listOf(count),
    ) : UiText

    data class Raw(
        val value: String,
    ) : UiText

    companion object {
        fun res(
            @StringRes id: Int,
            vararg args: Any,
        ): UiText = Res(id, args.toList())
    }
}

fun UiText.resolve(resources: Resources): String =
    when (this) {
        is UiText.Res -> resources.getString(id, *args.map { if (it is UiText) it.resolve(resources) else it }.toTypedArray())
        is UiText.Plural -> resources.getQuantityString(id, count, *args.toTypedArray())
        is UiText.Raw -> value
    }

@Composable
fun UiText.asString(): String = resolve(LocalContext.current.resources)
