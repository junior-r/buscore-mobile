package dev.juniorz.buscore.feature.session.presentation

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.feature.session.R

/** Theme colours handed to Mermaid so diagrams follow light/dark like the rest of the app. */
private data class DiagramColors(
    val background: Color,
    val node: Color,
    val border: Color,
    val text: Color,
    val line: Color,
    val cluster: Color,
)

@Composable
private fun diagramColors() =
    MaterialTheme.colorScheme.let {
        DiagramColors(
            background = it.surface,
            node = it.primaryContainer,
            border = it.primary,
            text = it.onSurface,
            line = it.onSurfaceVariant,
            cluster = it.surfaceContainer,
        )
    }

private fun Color.hex() = "#%06X".format(0xFFFFFF and toArgb())

/**
 * Mermaid text → page rendered by the bundled mermaid.min.js (assets/mermaid, offline). The source
 * goes in as a JSON string literal and Mermaid runs with securityLevel "strict"; the WebView blocks
 * network loads, so server text can never fetch or run anything.
 */
private fun mermaidPage(
    source: String,
    c: DiagramColors,
    zoomable: Boolean,
): String {
    val viewport =
        if (zoomable) {
            "width=device-width, initial-scale=1, minimum-scale=0.25, maximum-scale=8, user-scalable=yes"
        } else {
            "width=device-width, initial-scale=1, user-scalable=no"
        }
    val fit = if (zoomable) "max-width:none;" else "max-width:100%;height:auto;"
    return """
        <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="$viewport">
        <style>html,body{margin:0;background:${c.background.hex()};}#d{display:flex;justify-content:center;padding:12px;}#d svg{$fit}</style>
        <script src="mermaid.min.js"></script></head><body><div id="d"></div><script>
        mermaid.initialize({startOnLoad:false,securityLevel:'strict',theme:'base',
          flowchart:{curve:'basis',nodeSpacing:34,rankSpacing:48,padding:12,wrappingWidth:240,useMaxWidth:${!zoomable}},
          mindmap:{padding:12,useMaxWidth:${!zoomable}},
          themeVariables:{fontFamily:'sans-serif',fontSize:'15px',background:'${c.background.hex()}',mainBkg:'${c.node.hex()}',
            primaryColor:'${c.node.hex()}',primaryTextColor:'${c.text.hex()}',primaryBorderColor:'${c.border.hex()}',nodeBorder:'${c.border.hex()}',
            lineColor:'${c.line.hex()}',textColor:'${c.text.hex()}',clusterBkg:'${c.cluster.hex()}',edgeLabelBackground:'${c.background.hex()}'}});
        mermaid.render('m', ${jsString(source)}).then(function(r){document.getElementById('d').innerHTML=r.svg;})
          .catch(function(){document.getElementById('d').textContent='';});
        </script></body></html>
        """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MermaidView(
    source: String,
    modifier: Modifier = Modifier,
    zoomable: Boolean = false,
) {
    val colors = diagramColors()
    val page = mermaidPage(source, colors, zoomable)
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                settings.allowContentAccess = false
                settings.setSupportZoom(zoomable)
                settings.builtInZoomControls = zoomable
                settings.displayZoomControls = false
                settings.useWideViewPort = zoomable
                settings.loadWithOverviewMode = zoomable
                setBackgroundColor(colors.background.toArgb())
                isVerticalScrollBarEnabled = zoomable
                isHorizontalScrollBarEnabled = zoomable
            }
        },
        update = { web ->
            if (web.tag != page) {
                web.tag = page
                web.loadDataWithBaseURL(ASSET_BASE, page, "text/html", "utf-8", null)
            }
        },
    )
}

/** Full-screen diagram like a photo: pinch to zoom, drag to move. */
@Composable
fun FullscreenDiagram(
    title: String,
    source: String,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.visuals_zoom_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onClose) { Icon(BcIcons.Close, contentDescription = stringResource(R.string.visuals_close)) }
            }
            MermaidView(source, Modifier.fillMaxSize(), zoomable = true)
        }
    }
}

/** A JavaScript string literal that cannot close the string or the <script> element. */
internal fun jsString(s: String): String =
    buildString {
        append('"')
        for (ch in s) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '<' -> append("\\u003c")
                '\u2028' -> append("\\u2028")
                '\u2029' -> append("\\u2029")
                else -> if (ch < ' ') append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
        append('"')
    }

private const val ASSET_BASE = "file:///android_asset/mermaid/"
