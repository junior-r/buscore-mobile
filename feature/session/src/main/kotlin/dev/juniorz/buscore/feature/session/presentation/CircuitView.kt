package dev.juniorz.buscore.feature.session.presentation

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BusCore
import dev.juniorz.buscore.core.model.CircuitGraph
import dev.juniorz.buscore.feature.session.R
import org.json.JSONArray
import org.json.JSONObject

/** What the offline circuit viewer shows (assets/circuit/circuit.js). */
sealed interface CircuitScene {
    /** Inline card: the schematic scaled to fit, no controls. */
    data class Preview(
        val graph: CircuitGraph,
    ) : CircuitScene

    /** Full viewer: schematic with real symbols and the 3D board; a piece opens its part in 3D. */
    data class Circuit(
        val graph: CircuitGraph,
    ) : CircuitScene

    /** One physical package in 3D: rotate, explode, X-ray, what each part is. */
    data class Part(
        val pkg: String?,
        val symbol: String?,
        val label: String,
    ) : CircuitScene
}

private fun Color.hex() = "#%06X".format(0xFFFFFF and toArgb())

internal fun CircuitGraph.toJson(): JSONObject =
    JSONObject()
        .put("topDown", topDown)
        .put(
            "nodes",
            JSONArray(
                nodes.map {
                    JSONObject()
                        .put("id", it.id)
                        .put("label", it.label)
                        .put("type", it.type)
                        .put("symbol", it.symbol ?: JSONObject.NULL)
                        .put("pkg", it.pkg ?: JSONObject.NULL)
                        .put("voltage", it.voltage ?: JSONObject.NULL)
                },
            ),
        ).put("edges", JSONArray(edges.map { JSONObject().put("from", it.from).put("to", it.to).put("type", it.type) }))

@Composable
private fun viewerOptions(
    scene: CircuitScene,
    heightDp: Int,
): JSONObject {
    val cs = MaterialTheme.colorScheme
    val st = BusCore.status
    val colors =
        JSONObject()
            .put("ink", cs.onSurface.hex())
            .put("muted", cs.onSurfaceVariant.hex())
            .put("surface", cs.surface.hex())
            .put("surface2", cs.surfaceContainer.hex())
            .put("line", cs.outlineVariant.hex())
            .put("accent", cs.primary.hex())
            .put("onAccent", cs.onPrimary.hex())
            .put("warn", st.warn.hex())
            .put("warnSoft", st.warnSoft.hex())
            .put("info", st.info.hex())
            .put("infoSoft", st.infoSoft.hex())
            .put("success", st.success.hex())
    val wire =
        JSONObject()
            .put("POWERS", stringResource(R.string.circuit_wire_powers))
            .put("SIGNAL", stringResource(R.string.circuit_wire_signal))
            .put("ENABLES", stringResource(R.string.circuit_wire_enables))
            .put("FEEDS", stringResource(R.string.circuit_wire_feeds))
            .put("PART_OF", stringResource(R.string.circuit_wire_part_of))
    val type =
        JSONObject()
            .put("RAIL", stringResource(R.string.circuit_type_rail))
            .put("SIGNAL", stringResource(R.string.circuit_type_signal))
            .put("IC", stringResource(R.string.circuit_type_ic))
            .put("COMPONENT", stringResource(R.string.circuit_type_component))
            .put("CONNECTOR", stringResource(R.string.circuit_type_connector))
            .put("STAGE", stringResource(R.string.circuit_type_stage))
            .put("BLOCK", stringResource(R.string.circuit_type_block))
    val text =
        JSONObject()
            .put("schematic", stringResource(R.string.circuit_schematic))
            .put("board", stringResource(R.string.circuit_board))
            .put("back", stringResource(R.string.circuit_back))
            .put("open3d", stringResource(R.string.circuit_open_3d))
            .put("explode", stringResource(R.string.circuit_explode))
            .put("xray", stringResource(R.string.circuit_xray))
            .put("inside", stringResource(R.string.circuit_inside))
            .put("pickHint", stringResource(R.string.circuit_pick_hint))
            .put("boardHint", stringResource(R.string.circuit_board_hint))
            .put("rotate", stringResource(R.string.circuit_rotate))
            .put("resetPieces", stringResource(R.string.circuit_reset_pieces))
            .put("noWebgl", stringResource(R.string.circuit_no_webgl))
            .put("wire", wire)
            .put("type", type)
    val locale = LocalConfiguration.current.locales[0].language
    // WebView CSS px = dp; `vh` is unreliable in a WebView measured after load, so the page gets its height.
    val o =
        JSONObject()
            .put("colors", colors)
            .put("text", text)
            .put("locale", if (locale == "es") "es" else "en")
            .put("height", heightDp)
    return when (scene) {
        is CircuitScene.Preview -> o.put("mode", "preview").put("graph", scene.graph.toJson())
        is CircuitScene.Circuit -> o.put("mode", "circuit").put("graph", scene.graph.toJson())
        is CircuitScene.Part ->
            o
                .put("mode", "part")
                .put("pkg", scene.pkg ?: JSONObject.NULL)
                .put("symbol", scene.symbol ?: JSONObject.NULL)
                .put("label", scene.label)
    }
}

/**
 * Page of the offline viewer. Data goes in as a JSON string literal ([jsString]) and is parsed,
 * never evaluated; the scripts are bundled assets and the WebView blocks network loads.
 */
private fun circuitPage(
    options: JSONObject,
    c: JSONObject,
): String =
    """
    <!doctype html><html><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no">
    <style>
    html,body{margin:0;height:100%;background:${c.getString("surface")};color:${c.getString("ink")};font:14px sans-serif;}
    #app{display:flex;flex-direction:column;gap:10px;padding:12px;box-sizing:border-box;min-height:100%;position:relative}
    #app.fit{padding:6px}#app.fit .schem{overflow:hidden}#app.fit svg{width:100%;height:auto;max-height:300px}
    .schem{overflow:auto;border:1px solid ${c.getString("line")};border-radius:10px}
    .legend{display:flex;flex-wrap:wrap;gap:4px 14px;font-size:11px;color:${c.getString("muted")}}
    .tabs{display:inline-flex;align-self:flex-start;border:1px solid ${c.getString(
        "line",
    )};border-radius:99px;padding:2px;background:${c.getString("surface2")}}
    button{font:inherit;color:inherit;border:1px solid ${c.getString(
        "line",
    )};background:${c.getString("surface")};border-radius:99px;padding:8px 14px;min-height:40px}
    .tabs button{border:0;background:transparent;color:${c.getString("muted")}}
    button[aria-pressed=true]{background:${c.getString("accent")};color:${c.getString("onAccent")};border-color:${c.getString("accent")}}
    .body{display:flex;flex-direction:column;gap:10px;position:relative;flex:1}
    .gl{width:100%;height:340px;border-radius:10px;touch-action:none;display:block}
    .stage{position:relative}
    .ov{position:absolute;left:0;top:0;width:100%;height:100%;pointer-events:none}
    .labels{position:absolute;left:0;top:0;width:100%;height:0;pointer-events:none}
    .tag{position:absolute;left:0;top:0;pointer-events:auto;padding:1px 6px;min-height:0;font:10px monospace;white-space:nowrap;opacity:.92;touch-action:none;user-select:none}
    .tag.call{font:11px sans-serif;max-width:42%;overflow:hidden;text-overflow:ellipsis;opacity:.95}
    .tools{position:absolute;left:6px;top:6px;display:flex;gap:6px;flex-wrap:wrap}.tools button{min-height:32px;padding:4px 10px;font-size:12px}
    .bar{display:flex;align-items:center;gap:10px}.bar input{flex:1;accent-color:${c.getString("accent")}}
    .chips{display:flex;flex-wrap:wrap;gap:6px}.chips button{padding:6px 10px;min-height:36px;font-size:13px}
    .card,.about{background:${c.getString("surface2")};border-radius:10px;padding:12px;margin:0}
    .card p{margin:6px 0 10px}.primary{background:${c.getString(
        "accent",
    )};color:${c.getString("onAccent")};border-color:${c.getString("accent")}}
    .muted{color:${c.getString("muted")}}.mono{font-family:monospace;font-size:12px;margin:0}
    .note{font-size:12px;color:${c.getString("muted")};margin:0}h2{font-size:16px;margin:0}.back{align-self:flex-start}
    </style>
    <script src="three.min.js"></script><script src="dagre.min.js"></script><script src="parts.js"></script><script src="circuit.js"></script>
    </head><body><div id="app"></div><script>BusCircuit.mount(JSON.parse(${jsString(options.toString())}));</script></body></html>
    """.trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CircuitView(
    scene: CircuitScene,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier) {
    val options = viewerOptions(scene, if (constraints.hasBoundedHeight) maxHeight.value.toInt() else 0)
    val page = circuitPage(options, options.getJSONObject("colors"))
    val background = MaterialTheme.colorScheme.surface.toArgb()
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                settings.allowContentAccess = false
                settings.setSupportZoom(false)
                setBackgroundColor(background)
            }
        },
        update = { web ->
            if (web.tag != page) {
                web.tag = page
                web.loadDataWithBaseURL(CIRCUIT_BASE, page, "text/html", "utf-8", null)
            }
        },
    )
}

/** Full-screen viewer (circuit or one part), with a title bar and close. */
@Composable
fun CircuitDialog(
    title: String,
    scene: CircuitScene,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.circuit_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onClose) { Icon(BcIcons.Close, contentDescription = stringResource(R.string.visuals_close)) }
            }
            CircuitView(scene, Modifier.fillMaxSize())
        }
    }
}

private const val CIRCUIT_BASE = "file:///android_asset/circuit/"
