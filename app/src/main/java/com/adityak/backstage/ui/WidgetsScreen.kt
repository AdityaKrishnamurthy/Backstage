package com.adityak.backstage.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adityak.backstage.widget.Kind
import com.adityak.backstage.widget.WAccent
import com.adityak.backstage.widget.WStyle
import com.adityak.backstage.widget.WTheme
import com.adityak.backstage.widget.WidgetPrefs
import com.adityak.backstage.widget.Widgets
import com.adityak.backstage.widget.palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WidgetsScreen(snackbar: SnackbarHostState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var style by remember { mutableStateOf(WidgetPrefs.default(ctx)) }
    val mgr = remember { AppWidgetManager.getInstance(ctx) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        StyleEditor(style) { style = it }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = {
                WidgetPrefs.setDefault(ctx, style)
                scope.launch { snackbar.showSnackbar("New widgets will use this style") }
            }, modifier = Modifier.weight(1f)) { Text("Use for new") }
            Button(onClick = {
                WidgetPrefs.setDefault(ctx, style)
                scope.launch {
                    val n = withContext(Dispatchers.IO) {
                        var count = 0
                        for (k in Kind.entries) {
                            for (id in mgr.getAppWidgetIds(ComponentName(ctx, k.cls))) {
                                WidgetPrefs.set(ctx, id, style)
                                count++
                            }
                        }
                        Widgets.refreshAll(ctx)
                        count
                    }
                    snackbar.showSnackbar(if (n == 0) "No widgets on the home screen yet" else "Restyled $n widgets")
                }
            }, modifier = Modifier.weight(1f)) { Text("Apply to all") }
        }

        Text(
            "Add to home screen",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 20.dp, top = 28.dp, bottom = 8.dp),
        )
        val sizes = listOf(
            Kind.Small to ("Count · 2×1" to "Background count with a clear button"),
            Kind.Medium to ("List · 4×2" to "Background apps, clear one or all"),
            Kind.Large to ("Overview · 4×4" to "Apps plus storage, battery and today's data"),
            Kind.Net to ("Data · 4×2" to "Network use over 24h, 7d, 30d or 12 months"),
        )
        sizes.forEach { (kind, text) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        WidgetPrefs.setDefault(ctx, style)
                        val ok = mgr.isRequestPinAppWidgetSupported &&
                            mgr.requestPinAppWidget(ComponentName(ctx, kind.cls), null, null)
                        if (!ok) {
                            scope.launch {
                                snackbar.showSnackbar("Long-press your home screen, tap Widgets and find Backstage")
                            }
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(text.first, style = MaterialTheme.typography.bodyLarge)
                    Text(text.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Add", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }
        }
        Text(
            "Widgets refresh every 30 minutes, when you open Backstage and when you tap them. " +
                "Long-press a widget and choose its settings to restyle just that one.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

/** Theme, accent and opacity pickers above a live preview. Shared with the widget config screen. */
@Composable
fun StyleEditor(style: WStyle, onChange: (WStyle) -> Unit) {
    Column {
        Preview(style)
        Text("Theme", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        Chips(WTheme.entries, style.theme, { it.label }) { onChange(style.copy(theme = it)) }
        Text("Accent", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp))
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WAccent.entries.forEach { a ->
                val on = a == style.accent
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(a.onDark))
                        .border(if (on) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        .clickable { onChange(style.copy(accent = a)) }
                        .semantics { contentDescription = a.label + if (on) ", selected" else "" },
                )
            }
        }
        Text(
            "Background ${style.opacity}%",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp),
        )
        Slider(
            value = style.opacity.toFloat(),
            onValueChange = { onChange(style.copy(opacity = it.toInt())) },
            valueRange = 0f..100f,
            steps = 9,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

/** A Compose stand-in for the medium widget, drawn from the same palette. */
@Composable
private fun Preview(style: WStyle) {
    val ctx = LocalContext.current
    val p = style.palette(ctx)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3B4C6B), Color(0xFF7A5C8E), Color(0xFFD08A6A))))
            .padding(22.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(p.bg).copy(alpha = p.bgAlpha / 255f))
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Backstage", color = Color(p.text), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text("3 in background", color = Color(p.dim), style = MaterialTheme.typography.labelMedium)
            }
            listOf("Music" to "Running a service · used 40m ago", "Maps" to "Used 12m ago", "Browser" to "Used 1h ago")
                .forEachIndexed { i, (name, detail) ->
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(Color(p.surface)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, color = Color(p.text), style = MaterialTheme.typography.bodySmall)
                            Text(
                                detail,
                                color = if (i == 0) Color(p.accent) else Color(p.dim),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text("✕", color = Color(p.dim))
                    }
                }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Data today 412 MB", color = Color(p.dim), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(p.accent)).padding(horizontal = 14.dp, vertical = 6.dp),
                ) { Text("Clear all", color = Color(p.onAccent), style = MaterialTheme.typography.labelLarge) }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
