package com.familytodo.spike.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.familytodo.spike.R
import com.familytodo.spike.data.Graph
import com.familytodo.spike.data.ListName
import com.familytodo.spike.data.WidgetData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One widget class, configured PER INSTANCE as Today or Priority (see WidgetConfigActivity).
 * Everything it shows is read from Room at render time; every button writes to Room (or starts the app
 * with an explicit intent). It never calls into the WebView or JavaScript.
 */
class TaskWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState<Preferences>(context, id)
        val list = prefs[WidgetKeys.LIST] ?: ListName.TODAY
        val repo = Graph.repo(context)
        val fontScale = context.resources.configuration.fontScale
        val first = withContext(Dispatchers.IO) { repo.widgetData(list) }
        provideContent {
            // The list is read from per-instance Glance state INSIDE the composition: the launcher may bind
            // the widget (first render with the default) before the configuration screen saves the choice,
            // and an open session never re-runs provideGlance().
            val chosen = currentState<Preferences>()[WidgetKeys.LIST] ?: ListName.TODAY
            // Reload whenever the refresh signal or the chosen list changes (see WidgetSignals).
            val tick by WidgetSignals.tick.collectAsState()
            val data by produceState(initialValue = first, tick, chosen) {
                value = withContext(Dispatchers.IO) {
                    repo.widgetData(chosen).also { repo.log("RENDER", "list=$chosen tasks=${it.tasks.size} undo=${it.undos.size} tick=$tick") }
                }
            }
            WidgetContent(chosen, data, fontScale)
        }
    }
}

private val ink = ColorProvider(day = Color(0xFF1B1B1F), night = Color(0xFFE6E6EB))
private val faint = ColorProvider(day = Color(0xFF5B5B63), night = Color(0xFFB0B0B8))
private val surface = ColorProvider(day = Color(0xFFF6F4EF), night = Color(0xFF232326))
private val accent = ColorProvider(day = Color(0xFF2F6F5E), night = Color(0xFF7FD1B9))

@Composable
private fun WidgetContent(list: String, data: WidgetData, fontScale: Float) {
    val context = LocalContext.current
    val size = LocalSize.current
    val label = if (list == ListName.PRIORITY) "Priority" else "Today"
    val rowDp = WidgetFit.rowDp(fontScale)
    val items = data.undos.size + data.tasks.size
    val fit = WidgetFit.compute(size.height.value, rowDp, items)

    Column(GlanceModifier.fillMaxSize().background(surface).cornerRadius(16.dp).padding(8.dp)) {
        // Header: tapping the title opens the list; Add always captures into Backlog.
        Row(GlanceModifier.fillMaxWidth().height(WidgetFit.HEADER_DP.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                GlanceModifier.defaultWeight().height(WidgetFit.HEADER_DP.dp).clickable(actionStartActivity(LaunchIntents.openList(context, list))),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(label, style = TextStyle(color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp), maxLines = 1)
            }
            Box(
                GlanceModifier.height(WidgetFit.HEADER_DP.dp).clickable(actionStartActivity(LaunchIntents.capture(context))),
                contentAlignment = Alignment.Center,
            ) {
                Text("+ Add", style = TextStyle(color = accent, fontWeight = FontWeight.Bold, fontSize = 14.sp), maxLines = 1)
            }
        }

        // Rows are drawn in order and simply stop when they no longer fit. No scrolling.
        var remaining = fit.visible
        for (u in data.undos) {
            if (remaining-- <= 0) break
            Row(GlanceModifier.fillMaxWidth().height(rowDp.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Completed · ${u.title}",
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = faint, fontSize = 14.sp),
                    maxLines = 1,
                )
                Box(
                    GlanceModifier.height(rowDp.dp).padding(horizontal = 12.dp).clickable(
                        actionRunCallback<UndoAction>(actionParametersOf(WidgetKeys.TASK_ID to u.taskId, WidgetKeys.VERSION to u.resultingVersion)),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("UNDO", style = TextStyle(color = accent, fontWeight = FontWeight.Bold, fontSize = 14.sp), maxLines = 1)
                }
            }
        }
        for (t in data.tasks) {
            if (remaining-- <= 0) break
            Row(GlanceModifier.fillMaxWidth().height(rowDp.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    GlanceModifier.size(48.dp).clickable(actionRunCallback<CompleteAction>(actionParametersOf(WidgetKeys.TASK_ID to t.id))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(ImageProvider(R.drawable.ic_circle), contentDescription = "Complete ${t.title}", modifier = GlanceModifier.size(24.dp))
                }
                // The tap target is the full row height, not just the height of the letters.
                Box(
                    GlanceModifier.defaultWeight().height(rowDp.dp).clickable(actionStartActivity(LaunchIntents.details(context, t.id))),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(t.title, style = TextStyle(color = ink, fontSize = 16.sp), maxLines = 1)
                }
            }
        }

        if (fit.showOpenList) {
            Box(
                GlanceModifier.fillMaxWidth().height(WidgetFit.FOOTER_DP.dp).clickable(actionStartActivity(LaunchIntents.openList(context, list))),
                contentAlignment = Alignment.Center,
            ) {
                Text("Open $label · +${fit.hidden} more", style = TextStyle(color = accent, fontWeight = FontWeight.Bold, fontSize = 14.sp), maxLines = 1)
            }
        }
    }
}
