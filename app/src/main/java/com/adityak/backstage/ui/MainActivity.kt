package com.adityak.backstage.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adityak.backstage.data.Access
import com.adityak.backstage.data.Fmt
import com.adityak.backstage.data.Probe
import com.adityak.backstage.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { BackstageTheme { App() } }
    }

    override fun onStop() {
        super.onStop()
        // Leave the widgets showing what the app last saw.
        val ctx = applicationContext
        thread(name = "widgets") { Widgets.refreshAll(ctx) }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Running("Running", Icons.Outlined.Layers),
    Apps("Apps", Icons.Outlined.Apps),
    Data("Data", Icons.Outlined.DataUsage),
    Widgets("Widgets", Icons.Outlined.Widgets),
}

@Composable
private fun App() {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.Running) }
    var access by remember { mutableStateOf(Access.hasUsage(ctx)) }
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = Access.hasUsage(ctx)
        resumes++
    }
    val snackbar = remember { SnackbarHostState() }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Header(resumes)
            if (!access && tab != Tab.Widgets) {
                AccessCard()
            } else {
                when (tab) {
                    Tab.Running -> RunningScreen(snackbar, resumes)
                    Tab.Apps -> AppsScreen(resumes)
                    Tab.Data -> DataScreen(resumes)
                    Tab.Widgets -> WidgetsScreen(snackbar)
                }
            }
        }
    }
}

@Composable
private fun Header(key: Int) {
    val ctx = LocalContext.current
    val line by produceState("", key) {
        value = withContext(Dispatchers.IO) { deviceLine(ctx) }
    }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)) {
        Text("Backstage", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun deviceLine(ctx: Context): String {
    val b = Probe.battery(ctx)
    val d = Probe.device(ctx)
    val m = Probe.memory(ctx)
    val parts = buildList {
        if (b.level >= 0) add("Battery ${b.level}%" + if (b.charging) " charging" else "")
        add("${Fmt.bytes(d.free)} free")
        add("${Fmt.bytes(m.availMem)} RAM free")
    }
    return parts.joinToString(" · ")
}

@Composable
private fun AccessCard() {
    val ctx = LocalContext.current
    Card(
        Modifier.fillMaxWidth().padding(20.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(24.dp)) {
            Text("Allow usage access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Backstage reads which apps ran recently, how much data each used and how much space each " +
                    "takes. Android keeps this behind one switch in Settings. Nothing leaves your phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = {
                try {
                    ctx.startActivity(Access.usageSettings(ctx))
                } catch (_: ActivityNotFoundException) {
                    ctx.startActivity(Access.usageSettingsPlain())
                }
            }) { Text("Open usage access settings") }
        }
    }
}
