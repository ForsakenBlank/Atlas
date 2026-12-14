package com.forsakenblank.atlas.extras

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import com.forsakenblank.atlas.AtlasApp
import com.forsakenblank.atlas.AtlasApplication
import com.forsakenblank.atlas.MainActivity
import com.forsakenblank.atlas.R
import com.forsakenblank.atlas.ui.track.todaySummaries
import com.forsakenblank.atlas.util.Score
import com.forsakenblank.atlas.util.occursOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

// the three smaller widgets share one layout: a title, a few lines and a button
private fun openAtlas(context: Context, action: String?, code: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
        .setAction(action ?: Intent.ACTION_MAIN)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

private fun simpleViews(context: Context, title: String, body: String, button: String, action: String?, code: Int) =
    RemoteViews(context.packageName, R.layout.widget_simple).apply {
        setTextViewText(R.id.widget_title, title)
        setTextViewText(R.id.widget_body, body)
        setTextViewText(R.id.widget_button, button)
        setOnClickPendingIntent(R.id.widget_root, openAtlas(context, action, code))
        setOnClickPendingIntent(R.id.widget_button, openAtlas(context, action, code + 1))
    }

private fun redraw(context: Context, provider: Class<*>, build: suspend (AtlasApp) -> RemoteViews) {
    val manager = AppWidgetManager.getInstance(context)
    val component = ComponentName(context, provider)
    if (manager.getAppWidgetIds(component).isEmpty()) return
    val atlas = (context.applicationContext as AtlasApplication).atlas
    atlas.appScope.launch(Dispatchers.IO) { runCatching { manager.updateAppWidget(component, build(atlas)) } }
}

// the score counter game played last, top of the table first
class ScoreWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    companion object {
        fun refresh(context: Context) = redraw(context, ScoreWidget::class.java) { atlas ->
            val games = atlas.repository.scoreGames().first()
            val lastId = atlas.settingsStore.settings.first().lastScoreGame
            val game = games.firstOrNull { it.id == lastId } ?: games.maxByOrNull { it.updated }
            if (game == null) {
                simpleViews(context, "Score counter", "No game yet", "New game", MainActivity.ACTION_SCORE, 20)
            } else {
                val state = Score.decode(game.json)
                val lines = state.ranked().take(4).mapIndexed { i, p ->
                    (if (i == 0) "👑 " else "${i + 1}. ") + "${p.name}  " + "%,d".format(state.score(p.id))
                }.joinToString("\n")
                simpleViews(context, game.name, lines.ifEmpty { "No players" }, "Open", MainActivity.ACTION_SCORE, 20)
            }
        }
    }
}

// today's trackers with how far each has got
class TrackersWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    companion object {
        fun refresh(context: Context) = redraw(context, TrackersWidget::class.java) { atlas ->
            val summaries = todaySummaries(atlas.repository).first().filter { it.tracker.showOnHome }
            val done = summaries.count { it.goalMet }
            val lines = summaries.take(5).joinToString("\n") { (if (it.goalMet) "✓ " else "• ") + it.item.name + "  " + it.todayLabel() }
            simpleViews(
                context,
                if (summaries.isEmpty()) "Trackers" else "Trackers, $done of ${summaries.size} done",
                lines.ifEmpty { "No trackers on Home yet" },
                "Quick log",
                MainActivity.ACTION_QUICK_LOG,
                30,
            )
        }
    }
}

// the next birthday or big date
class CountdownWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    companion object {
        fun refresh(context: Context) = redraw(context, CountdownWidget::class.java) { atlas ->
            val today = LocalDate.now()
            val next = atlas.repository.countdowns().first()
                .filter { !it.countUp }
                .mapNotNull { c -> (0L..366L).firstOrNull { c.occursOn(today.plusDays(it)) }?.let { c to it } }
                .sortedBy { it.second }
                .take(3)
            val body = if (next.isEmpty()) {
                "Nothing coming up"
            } else {
                next.joinToString("\n") { (c, days) ->
                    val title = listOfNotNull(c.emoji?.takeIf { it.isNotBlank() }, c.title).joinToString(" ")
                    "$title  " + when (days) {
                        0L -> "today"
                        1L -> "tomorrow"
                        else -> "in $days days"
                    }
                }
            }
            simpleViews(context, "Coming up", body, "Open", null, 40)
        }
    }
}

// quick settings tile that opens the quick log popup
class QuickLogTile : TileService() {
    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(MainActivity.ACTION_QUICK_LOG)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 50, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}

fun refreshAllWidgets(context: Context) {
    TodayWidget.refresh(context)
    ScoreWidget.refresh(context)
    TrackersWidget.refresh(context)
    CountdownWidget.refresh(context)
}

