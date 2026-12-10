package com.adityak.backstage.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adityak.backstage.data.Access
import com.adityak.backstage.data.Cleaner
import com.adityak.backstage.data.Probe
import com.adityak.backstage.data.Words
import com.adityak.backstage.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RunningScreen(snackbar: SnackbarHostState, resumes: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val list by produceState<List<Probe.Running>?>(null, reload, resumes) {
        value = withContext(Dispatchers.IO) { Probe.running(ctx) }
    }
    val now = System.currentTimeMillis()

    fun clear(pkgs: List<String>) = scope.launch {
        val running = list.orEmpty()
        val n = withContext(Dispatchers.IO) {
            Cleaner.clear(ctx, pkgs).also { Widgets.refreshAll(ctx) }
        }
        val kept = running.count { it.meta.pkg in pkgs && it.act.serviceRunning }
        selected = emptySet()
        reload++
        snackbar.showSnackbar(Words.cleared(n, kept))
    }

    Column(Modifier.fillMaxSize()) {
        val items = list
        when {
            items == null -> Box(Modifier.weight(1f))
            items.isEmpty() -> Empty(
                "Nothing in the background",
                "Apps you leave show up here for three hours, and longer while they run a service.",
                Modifier.weight(1f).fillMaxWidth(),
            )
            else -> LazyColumn(Modifier.weight(1f)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${items.size} in the background",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            selected = if (selected.size == items.size) emptySet() else items.map { it.meta.pkg }.toSet()
                        }) { Text(if (selected.size == items.size) "Select none" else "Select all") }
                    }
                }
                items(items, key = { it.meta.pkg }) { r ->
                    val checked = r.meta.pkg in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selected = if (checked) selected - r.meta.pkg else selected + r.meta.pkg }
                            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                        AppIcon(r.meta.pkg)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.meta.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                Words.activity(r.act, now),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (r.act.serviceRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { ctx.startActivity(Access.appDetails(r.meta.pkg)) }) {
                            Icon(Icons.Outlined.Info, contentDescription = "App info for ${r.meta.label}")
                        }
                    }
                }
                item {
                    Text(
                        "Clearing stops an app's cached background processes. Apps running a service, such as music " +
                            "or navigation, keep going; use App info to force-stop them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
        if (!items.isNullOrEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { clear(selected.toList()) },
                    enabled = selected.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) { Text(if (selected.isEmpty()) "Clear selected" else "Clear ${selected.size}") }
                Button(onClick = { clear(items.map { it.meta.pkg }) }, modifier = Modifier.weight(1f)) {
                    Text("Clear all")
                }
            }
        }
    }
}
