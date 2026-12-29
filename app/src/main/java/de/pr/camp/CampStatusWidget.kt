package de.pr.camp
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray
import java.util.Locale
class CampStatusWidget : AppWidgetProvider() {
override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
for (id in appWidgetIds) {
updateWidget(context, appWidgetManager, id)
}
}
companion object {
fun updateAll(context: Context) {
val mgr = AppWidgetManager.getInstance(context)
val ids = mgr.getAppWidgetIds(ComponentName(context, CampStatusWidget::class.java))
for (id in ids) updateWidget(context, mgr, id)
}
private fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
val views = RemoteViews(context.packageName, R.layout.widget_camp_status)
val config = CockpitConfigStore.load(context)
val (mode, _) = CampModeStore.current(context)
val modeLabel = when (mode.name) {
"HOME" -> "Zuhause"
"NIGHT" -> "Nacht"
else -> "Abwesend"
}
val cachedTemp = CockpitConfigStore.loadCachedTemperature(context, config.tempDeviceName)
val tempText = cachedTemp?.let { String.format(Locale.GERMANY, "%.1f °C", it.temperatureCelsius) } ?: "--,- °C"
val rawRows = context.getSharedPreferences("camp_power_meter", Context.MODE_PRIVATE).getString("cached_rows", null)
var powerText = "-- W"
if (!rawRows.isNullOrBlank()) {
runCatching {
val arr = JSONArray(rawRows)
for (i in 0 until arr.length()) {
val o = arr.getJSONObject(i)
val code = o.optString("code")
if (code == "cur_power1" || code == "cur_power" || code == "power") {
val disp = o.optString("display")
if (disp.isNotBlank()) powerText = "$disp W"
break
}
}
}
}
views.setTextViewText(R.id.widget_mode, modeLabel)
views.setTextViewText(R.id.widget_temp, tempText)
views.setTextViewText(R.id.widget_power, powerText)
val launch = Intent(context, MainActivity::class.java)
val pi = PendingIntent.getActivity(context, 7701, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
views.setOnClickPendingIntent(R.id.widget_root, pi)
mgr.updateAppWidget(widgetId, views)
}
}
}