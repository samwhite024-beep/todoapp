package com.familytodo.spike.bridge

import android.content.Intent
import androidx.room.InvalidationTracker
import com.familytodo.spike.data.AppDatabase
import com.familytodo.spike.data.Graph
import com.familytodo.spike.data.OpResult
import com.familytodo.spike.widget.LaunchIntents
import com.familytodo.spike.widget.UndoExpiryWorker
import com.familytodo.spike.widget.WidgetRefresh
import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The ONE narrow bridge between the bundled web screen and the native repository. The web layer keeps no
 * task database of its own. Only the bundled app origin can reach it; external links are not loaded in this
 * WebView (no server.url / no allowNavigation hosts are configured).
 */
@CapacitorPlugin(name = "FamilyTodoBridge")
class FamilyTodoBridgePlugin : Plugin() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repo get() = Graph.repo(context)
    private var observer: InvalidationTracker.Observer? = null

    override fun load() {
        // Tell the web layer whenever native data changes - including changes made by widgets while the app is open.
        val obs = object : InvalidationTracker.Observer("tasks", "undo", "outbox") {
            override fun onInvalidated(tables: Set<String>) {
                notifyListeners("changed", JSObject())
            }
        }
        observer = obs
        AppDatabase.get(context).invalidationTracker.addObserver(obs)
    }

    override fun handleOnDestroy() {
        observer?.let { AppDatabase.get(context).invalidationTracker.removeObserver(it) }
    }

    override fun handleOnNewIntent(intent: Intent) {
        routeOf(intent)?.let { notifyListeners("route", it) }
    }

    private fun routeOf(intent: Intent?): JSObject? {
        val route = intent?.getStringExtra(LaunchIntents.EXTRA_ROUTE) ?: return null
        return JSObject().put("route", route).apply {
            intent.getStringExtra(LaunchIntents.EXTRA_TASK_ID)?.let { put("taskId", it) }
            intent.getStringExtra(LaunchIntents.EXTRA_LIST)?.let { put("list", it) }
        }
    }

    private fun run(call: PluginCall, block: suspend () -> JSObject) {
        scope.launch {
            try {
                call.resolve(block())
            } catch (e: Exception) {
                call.reject(e.message ?: "native error")
            }
        }
    }

    private fun OpResult.toJs() = JSObject().put("ok", ok).put("outcome", outcome).apply { id?.let { put("id", it) } }

    @PluginMethod
    fun snapshot(call: PluginCall) = run(call) {
        val s = repo.snapshot()
        val tasks = JSArray()
        s.tasks.forEach {
            tasks.put(
                JSObject().put("id", it.id).put("title", it.title).put("list", it.list).put("status", it.status)
                    .put("position", it.position).put("version", it.version)
                    .put("completedAt", it.completedAt ?: JSObject.NULL),
            )
        }
        val undo = JSArray()
        s.undo.forEach {
            undo.put(JSObject().put("taskId", it.taskId).put("deadlineMs", it.deadlineMs).put("resultingVersion", it.resultingVersion))
        }
        val diag = JSArray()
        repo.recentDiag(25).forEach {
            diag.put(JSObject().put("ts", it.ts).put("kind", it.kind).put("detail", it.detail))
        }
        JSObject().put("tasks", tasks).put("undo", undo).put("outboxCount", s.outboxCount).put("nowMs", s.nowMs).put("diag", diag)
    }

    @PluginMethod
    fun addTask(call: PluginCall) = run(call) {
        val r = repo.addTask(call.getString("title") ?: "")
        WidgetRefresh.all(context)
        r.toJs()
    }

    @PluginMethod
    fun completeTask(call: PluginCall) = run(call) {
        val id = call.getString("id") ?: return@run OpResult(false, "BAD_ARGS").toJs()
        val r = repo.completeTask(id)
        if (r.ok) UndoExpiryWorker.schedule(context, id)
        WidgetRefresh.all(context)
        r.toJs()
    }

    @PluginMethod
    fun undoComplete(call: PluginCall) = run(call) {
        val id = call.getString("id") ?: return@run OpResult(false, "BAD_ARGS").toJs()
        val version = call.getLong("resultingVersion") ?: return@run OpResult(false, "BAD_ARGS").toJs()
        val r = repo.undoComplete(id, version)
        WidgetRefresh.all(context)
        r.toJs()
    }

    @PluginMethod
    fun moveTask(call: PluginCall) = run(call) {
        val id = call.getString("id")
        val list = call.getString("list")
        if (id == null || list == null) return@run OpResult(false, "BAD_ARGS").toJs()
        val r = repo.moveTask(id, list)
        WidgetRefresh.all(context)
        r.toJs()
    }

    @PluginMethod
    fun seedSynthetic(call: PluginCall) = run(call) {
        val seeded = repo.seedSynthetic()
        WidgetRefresh.all(context)
        JSObject().put("seeded", seeded)
    }

    @PluginMethod
    fun resetAll(call: PluginCall) = run(call) {
        repo.resetAll()
        WidgetRefresh.all(context)
        JSObject()
    }

    /** Cold-start route from a widget tap. Consumed once so a later reload does not repeat the navigation. */
    @PluginMethod
    fun getLaunchRoute(call: PluginCall) {
        val intent = activity?.intent
        val route = routeOf(intent)
        intent?.removeExtra(LaunchIntents.EXTRA_ROUTE)
        call.resolve(route ?: JSObject().put("route", "none"))
    }
}
