package com.mycinema.app

import android.app.*
import android.app.job.*
import android.content.*
import android.graphics.*
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.URL
import kotlin.concurrent.thread

// ১৫ মিনিট পরপর notify ঘর দেখে নোটিফিকেশন দেখায়
class NotifyJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        thread { Notifier.check(applicationContext); jobFinished(p, false) }
        return true
    }
    override fun onStopJob(p: JobParameters) = true
}

object Notifier {
    private const val DB = "https://movielover-64024-default-rtdb.firebaseio.com"
    private const val CHANNEL = "new"

    fun start(c: Context) {
        val js = c.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        if (js.getPendingJob(1) == null) js.schedule(
            JobInfo.Builder(1, ComponentName(c, NotifyJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L).setPersisted(true).build())
        thread { check(c.applicationContext) }
    }

    @Synchronized
    fun check(c: Context) {
        val store = c.getSharedPreferences("notify", Context.MODE_PRIVATE)
        try {
            // শুধু অ্যাডমিন থেকে পাঠানো শেষের ৮টা নোট
            val con = URL("$DB/notify.json?orderBy=%22%24key%22&limitToLast=8").openConnection()
            con.connectTimeout = 15000
            con.readTimeout = 15000
            val text = con.getInputStream().bufferedReader().use { it.readText() }
            val all = if (text.trim() == "null") JSONObject() else JSONObject(text)
            val old = store.getStringSet("notify", null)
            val keys = all.keys().asSequence().toList()
            // প্রথমবার পুরোনোগুলো দেখানো হয় না
            if (old != null) keys.filter { it !in old }.sorted().takeLast(3)
                .forEach { show(c, it, all.getJSONObject(it)) }
            store.edit().putStringSet("notify", HashSet(keys + (old ?: emptySet()))).apply()
        } catch (e: Exception) {
            android.util.Log.w("Notifier", e)
        }
    }

    private fun poster(url: String): Bitmap? = try {
        val con = URL(url).openConnection()
        con.connectTimeout = 15000
        con.readTimeout = 15000
        val src = con.getInputStream().use { BitmapFactory.decodeStream(it) }
        val out = Bitmap.createBitmap(220, 324, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        cv.drawRoundRect(RectF(0f, 0f, 220f, 324f), 24f, 24f, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val k = maxOf(220f / src.width, 324f / src.height)
        val w = src.width * k
        val h = src.height * k
        cv.drawBitmap(src, null, RectF((220 - w) / 2, (324 - h) / 2, (220 + w) / 2, (324 + h) / 2), paint)
        out
    } catch (e: Exception) { null }

    private fun show(c: Context, key: String, m: JSONObject) {
        val nm = c.getSystemService(NotificationManager::class.java)
        val title = m.optString("title")
        if (title.isEmpty()) return
        val series = m.optString("type") == "series"
        val parts = mutableListOf(m.optString("language"), if (series) "Series" else "Movie")
        if (m.optString("season").isNotEmpty()) parts.add("S" + m.optString("season"))
        if (m.optString("episode").isNotEmpty()) parts.add("Episode " + m.optString("episode"))
        val info = parts.filter { it.isNotEmpty() }.joinToString(" · ")
        val open = Intent(c, MainActivity::class.java).putExtra("movie", title)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(c, key.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val image = poster(m.optString("poster"))
        val big = RemoteViews(c.packageName, R.layout.notif_big)
        big.setTextViewText(R.id.nTitle, title)
        big.setTextViewText(R.id.nInfo, info)
        val quality = m.optString("quality").split(",")[0].trim()
        if (quality.isNotEmpty()) {
            big.setTextViewText(R.id.nQuality, quality)
            big.setViewVisibility(R.id.nQuality, android.view.View.VISIBLE)
        }
        if (image != null) big.setImageViewBitmap(R.id.nPoster, image)
        big.setOnClickPendingIntent(R.id.nWatch, tap)
        // ছোট অবস্থায় শুধু ছোট পোস্টার
        val small = RemoteViews(c.packageName, R.layout.notif_small)
        small.setTextViewText(R.id.sTitle, title)
        small.setTextViewText(R.id.sInfo, info)
        if (image != null) small.setImageViewBitmap(R.id.sPoster, image)
        val b = if (android.os.Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "নতুন মুভি", NotificationManager.IMPORTANCE_DEFAULT))
            Notification.Builder(c, CHANNEL)
        } else @Suppress("DEPRECATION") Notification.Builder(c)
        nm.notify(key.hashCode(), b.setSmallIcon(R.drawable.ic_stat).setColor(0xFF0A8F9E.toInt())
            .setSubText("New for you").setContentTitle(title).setContentText(info)
            .setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big)
            .setContentIntent(tap).setAutoCancel(true).build())
    }
}
