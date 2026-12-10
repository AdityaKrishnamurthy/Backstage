package com.adityak.backstage.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adityak.backstage.ui.BackstageTheme
import com.adityak.backstage.ui.StyleEditor
import kotlin.concurrent.thread

/** Opens when a widget is added (optional on Android 12+) or reconfigured. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        val start = WidgetPrefs.get(this, id)
        setContent {
            BackstageTheme {
                var style by remember { mutableStateOf(start) }
                Scaffold { pad ->
                    Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())) {
                        Text(
                            "Widget style",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(20.dp),
                        )
                        StyleEditor(style) { style = it }
                        Button(
                            onClick = { save(id, style) },
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                        ) { Text("Done") }
                    }
                }
            }
        }
    }

    private fun save(id: Int, style: WStyle) {
        WidgetPrefs.set(this, id, style)
        val ctx = applicationContext
        thread(name = "widget-config") {
            Widgets.kindOf(ctx, id)?.let { Widgets.render(ctx, it, intArrayOf(id)) }
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }
}
