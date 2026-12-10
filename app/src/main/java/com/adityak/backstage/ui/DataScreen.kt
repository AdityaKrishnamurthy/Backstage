package com.adityak.backstage.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adityak.backstage.data.AppUsage
import com.adityak.backstage.data.Fmt
import com.adityak.backstage.data.NetReport
import com.adityak.backstage.data.Report
import com.adityak.backstage.data.Span
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DataScreen(resumes: Int) {
    val ctx = LocalContext.current
    var span by rememberSaveable { mutableStateOf(Span.H24) }
    var focus by remember { mutableStateOf<AppUsage?>(null) }
    var picked by remember { mutableStateOf(-1) }
    val report by produceState<NetReport?>(null, span, resumes) {
        value = null
        value = withContext(Dispatchers.IO) { Report.build(ctx, span) }
    }

    Column(Modifier.fillMaxSize()) {
        SpanChips(span, {
            span = it
            picked = -1
        })
        val r = report
        if (r == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(20.dp))
            return@Column
        }
        val bins = remember(r, focus) { r.binsFor(focus?.uid) }
        LazyColumn(Modifier.weight(1f)) {
            item {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat(Fmt.bytes(r.total), "Total, ${span.label}", Modifier.weight(1f))
                    Stat(Fmt.bytes(r.wifi), "Wi-Fi", Modifier.weight(1f))
                    Stat(Fmt.bytes(r.mobile), "Mobile", Modifier.weight(1f))
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val headline = if (picked in bins.indices) {
                            "${Fmt.bytes(bins[picked])} · ${binLabel(span, r.edges[picked], long = true)}"
                        } else {
                            "Tap a bar for its total"
                        }
                        Text(headline, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        focus?.let { f ->
                            InputChip(
                                selected = true,
                                onClick = { focus = null },
                                label = { Text(f.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Show all apps") },
                                modifier = Modifier.width(150.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Chart(bins, picked) { picked = if (picked == it) -1 else it }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        val style = MaterialTheme.typography.labelSmall
                        val c = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(binLabel(span, r.edges.first()), style = style, color = c)
                        Spacer(Modifier.weight(1f))
                        Text(binLabel(span, r.edges[r.edges.size / 2]), style = style, color = c)
                        Spacer(Modifier.weight(1f))
                        Text(binLabel(span, r.edges[r.edges.size - 2]), style = style, color = c)
                    }
                }
            }
            item {
                Text(
                    "By app",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            val apps = r.apps.filter { it.data > 0 }
            if (apps.isEmpty()) item { Empty("No traffic", "Nothing used the network in this range.") }
            items(apps, key = { (it.pkg ?: "") + it.uid }) { a ->
                val on = focus?.uid == a.uid
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { focus = if (on) null else a }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(a.pkg)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(
                                a.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(Fmt.bytes(a.data), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            "Wi-Fi ${Fmt.bytes(a.wifi)} · mobile ${Fmt.bytes(a.mobile)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        ShareBar((a.data.toDouble() / apps.first().data).toFloat())
                    }
                }
            }
        }
    }
}

@Composable
private fun Chart(bins: LongArray, picked: Int, onPick: (Int) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(160.dp)
            .pointerInput(bins.size) {
                detectTapGestures { o -> onPick((o.x / size.width * bins.size).toInt().coerceIn(0, bins.size - 1)) }
            },
    ) {
        if (bins.isEmpty()) return@Canvas
        val max = bins.max().coerceAtLeast(1)
        val slot = size.width / bins.size
        val gap = (slot * 0.28f).coerceIn(1.dp.toPx(), 8.dp.toPx())
        val w = slot - gap
        val r = (w / 2).coerceAtMost(6.dp.toPx())
        val floor = 3.dp.toPx()
        bins.forEachIndexed { i, v ->
            val h = if (v == 0L) floor else (v.toFloat() / max * size.height).coerceAtLeast(floor)
            val color = when {
                v == 0L -> track
                picked >= 0 && i != picked -> accent.copy(alpha = 0.35f)
                else -> accent
            }
            drawRoundRect(color, Offset(i * slot + gap / 2, size.height - h), Size(w, h), CornerRadius(r, r))
        }
    }
}

private fun binLabel(span: Span, t: Long, long: Boolean = false): String {
    val pattern = when (span) {
        Span.H24 -> if (long) "EEE HH:00" else "HH:00"
        Span.D7 -> if (long) "EEEE, MMM d" else "EEE"
        Span.D30 -> if (long) "EEEE, MMM d" else "MMM d"
        Span.M12 -> if (long) "MMMM yyyy" else "MMM"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(t))
}
