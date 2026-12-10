package com.adityak.backstage.ui

import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adityak.backstage.data.Access
import com.adityak.backstage.data.AppUsage
import com.adityak.backstage.data.Fmt
import com.adityak.backstage.data.Report
import com.adityak.backstage.data.Span
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class Sort(val label: String) { Data("Data"), Battery("Battery"), Screen("Screen time"), Storage("Storage") }

@Composable
fun AppsScreen(resumes: Int) {
    val ctx = LocalContext.current
    var span by rememberSaveable { mutableStateOf(Span.D7) }
    var sort by rememberSaveable { mutableStateOf(Sort.Data) }
    val rows by produceState<List<AppUsage>?>(null, span, sort == Sort.Storage, resumes) {
        value = null
        value = withContext(Dispatchers.IO) {
            val r = Report.build(ctx, span)
            if (sort == Sort.Storage) {
                Report.withInstalled(ctx, r).also { Report.fillStorage(ctx, it) }
            } else {
                r.apps
            }
        }
    }
    fun metric(a: AppUsage): Double = when (sort) {
        Sort.Data -> a.data.toDouble()
        Sort.Battery -> a.battery
        Sort.Screen -> a.screenMs.toDouble()
        Sort.Storage -> (a.storage?.total ?: 0L).toDouble()
    }
    fun value(a: AppUsage): String = when (sort) {
        Sort.Data -> Fmt.bytes(a.data)
        Sort.Battery -> "~" + Fmt.percent(a.battery)
        Sort.Screen -> Fmt.duration(a.screenMs)
        Sort.Storage -> a.storage?.let { Fmt.bytes(it.total) } ?: "–"
    }
    fun detail(a: AppUsage): String = when (sort) {
        Sort.Storage -> a.storage?.let { "App ${Fmt.bytes(it.app)} · data ${Fmt.bytes(it.data)} · cache ${Fmt.bytes(it.cache)}" }
            ?: "Size not available"
        else -> buildList {
            if (a.screenMs > 0) add("screen ${Fmt.duration(a.screenMs)}")
            if (a.serviceMs > 0) add("service ${Fmt.duration(a.serviceMs)}")
            if (a.wifi > 0) add("Wi-Fi ${Fmt.bytes(a.wifi)}")
            if (a.mobile > 0) add("mobile ${Fmt.bytes(a.mobile)}")
        }.joinToString(" · ").replaceFirstChar { it.uppercase() }.ifEmpty { "No activity" }
    }

    Column(Modifier.fillMaxSize()) {
        Chips(Sort.entries, sort, { it.label }) { sort = it }
        if (sort != Sort.Storage) SpanChips(span, { span = it })
        val list = rows
        if (list == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(20.dp))
            return@Column
        }
        val sorted = list.filter { metric(it) > 0 }.sortedByDescending { metric(it) }
        val max = sorted.firstOrNull()?.let { metric(it) } ?: 1.0
        LazyColumn(Modifier.weight(1f)) {
            if (sort == Sort.Battery) {
                item {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
                        Text(
                            "Estimated from screen time, service time and data. Android keeps exact per-app " +
                                "battery use to itself.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                        ) { Text("Open battery usage in Settings") }
                    }
                }
            }
            if (sorted.isEmpty()) item { Empty("Nothing to show", "No app used any ${sort.label.lowercase()} in this range.") }
            items(sorted, key = { (it.pkg ?: "") + it.uid }) { a ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = a.pkg != null) { a.pkg?.let { ctx.startActivity(Access.appDetails(it)) } }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(a.pkg)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                a.label,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(value(a), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            detail(a),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        ShareBar((metric(a) / max).toFloat())
                    }
                }
            }
        }
    }
}
