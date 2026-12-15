package n7.fidgetwidgets

import android.content.Context
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * "How do you like this widget?": remove / redo / keep, plus what to redo, sent anonymously to the
 * owner's Google form (docs/feedback-form.md). A vote is queued first and sent in the background;
 * without a network it waits for the next [sync] (the gallery and every widget page call it).
 *
 * Nothing here may take the app down: every entry point swallows its own failures. And the owner can
 * switch the block off without an update: a closed form (Google answers "closedform") or a deleted
 * one (404) hides the buttons and drops what was queued; a form opened again brings them back at the
 * next check (at most every [CHECK_EVERY_MS]).
 */
object Feedback {
    private const val BASE = "https://docs.google.com/forms/d/e/1FAIpQLSe1E_o2gfVhFMWFMMDpVEC7FcgZwSYvrlFvMqrnHTiW0D05_Q"
    private const val F_WIDGET = "entry.93668976"
    private const val F_VOTE = "entry.1969406824"
    private const val F_TEXT = "entry.2101477613"
    private const val F_VERSION = "entry.1314323608"
    private const val MAX_TEXT = 1000
    private const val MAX_QUEUE = 50
    private const val CHECK_EVERY_MS = 12 * 60 * 60 * 1000L
    private const val TIMEOUT_MS = 15_000

    /** Index = what the segmented bar returns. */
    val VOTES = listOf("Убрать", "Переделать", "Оставить")
    private const val REDO = 1

    private enum class Answer { OK, CLOSED, LATER }

    private val busy = AtomicBoolean(false)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("feedback", Context.MODE_PRIVATE)

    private fun queue(context: Context): JSONArray =
        runCatching { JSONArray(prefs(context).getString("queue", "[]")) }.getOrElse { JSONArray() }

    /** False once the form was found closed or gone: then the page shows no buttons. */
    fun enabled(context: Context): Boolean = runCatching { !prefs(context).getBoolean("off", false) }.getOrDefault(false)

    /** This phone's last vote for the widget, or -1. */
    private fun vote(context: Context, widget: String): Int =
        runCatching { prefs(context).getInt("vote_$widget", -1) }.getOrDefault(-1).takeIf { it in VOTES.indices } ?: -1

    /**
     * Not a person: Google's checks of a new build (a Test Lab phone, the monkey) press every button, and votes that look
     * like theirs were nearly half of the form (15.12.2026: 130 of 290). The block works as usual, nothing is sent.
     */
    private fun robot(context: Context): Boolean = runCatching {
        android.provider.Settings.System.getString(context.contentResolver, "firebase.test.lab") == "true" ||
            android.app.ActivityManager.isUserAMonkey() || android.app.ActivityManager.isRunningInUserTestHarness()
    }.getOrDefault(false)

    private fun send(context: Context, widget: String, vote: Int, text: String) {
        if (robot(context)) { prefs(context).edit().putInt("vote_$widget", vote).apply(); return }
        try {
            val queue = queue(context)
            queue.put(JSONObject().apply {
                put(F_WIDGET, widget)
                put(F_VOTE, VOTES[vote])
                put(F_TEXT, text.trim().take(MAX_TEXT))
                put(F_VERSION, version(context))
            })
            // A phone that is never online must not grow the queue without end: keep the newest.
            val kept = JSONArray()
            for (i in maxOf(0, queue.length() - MAX_QUEUE) until queue.length()) kept.put(queue.get(i))
            prefs(context).edit().putInt("vote_$widget", vote).putString("queue", kept.toString()).apply()
            sync(context)
        } catch (e: Exception) {
            Log.w("Feedback", "vote not saved", e)
        }
    }

    /**
     * In the background: checks now and then whether the form still takes answers, then sends what
     * is waiting. Stops at the first failure and keeps the rest for next time.
     */
    fun sync(context: Context) {
        val app = context.applicationContext
        val due = runCatching { System.currentTimeMillis() - prefs(app).getLong("checked_at", 0) > CHECK_EVERY_MS }.getOrDefault(false)
        if (!due && (!enabled(app) || queue(app).length() == 0)) return
        if (!busy.compareAndSet(false, true)) return
        try {
            Thread {
                try {
                    if (due) check(app)
                    while (enabled(app)) {
                        val queue = queue(app)
                        if (queue.length() == 0) break
                        when (post(queue.getJSONObject(0))) {
                            Answer.OK -> drop(app, 1)
                            Answer.CLOSED -> switchOff(app)
                            Answer.LATER -> break
                        }
                    }
                } catch (e: Exception) {
                    Log.w("Feedback", "sync stopped", e)
                } finally {
                    busy.set(false)
                }
            }.start()
        } catch (e: Exception) {
            busy.set(false)
        }
    }

    /** Removes the first [count] items; re-reads, as a vote may have been queued meanwhile. */
    private fun drop(context: Context, count: Int) {
        val now = queue(context)
        val rest = JSONArray()
        for (i in count until now.length()) rest.put(now.get(i))
        prefs(context).edit().putString("queue", rest.toString()).commit()
    }

    private fun switchOff(context: Context) {
        Log.i("Feedback", "form closed or gone: buttons hidden")
        prefs(context).edit().putBoolean("off", true).putString("queue", "[]")
            .putLong("checked_at", System.currentTimeMillis()).commit()
    }

    /** Is the form there and open? Unclear answers (no network, odd codes) change nothing. */
    private fun check(context: Context) {
        val answer = request("$BASE/viewform", null)
        if (answer == Answer.LATER) return
        prefs(context).edit().putBoolean("off", answer == Answer.CLOSED)
            .putLong("checked_at", System.currentTimeMillis()).commit()
        if (answer == Answer.CLOSED) prefs(context).edit().putString("queue", "[]").commit()
    }

    private fun post(item: JSONObject): Answer {
        val body = item.keys().asSequence().joinToString("&") { key ->
            key + "=" + URLEncoder.encode(item.optString(key), "UTF-8")
        }
        return request("$BASE/formResponse", body.toByteArray(Charsets.UTF_8))
    }

    /**
     * Google's answers, checked on 29.11.2026: an open form gives 200; a closed one redirects to
     * ".../closedform"; a deleted one gives 404. Redirects are not followed, so a closed form is
     * never mistaken for a sent vote.
     */
    private fun request(url: String, body: ByteArray?): Answer = try {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                connection.outputStream.use { it.write(body) }
            }
            val code = connection.responseCode
            val location = connection.getHeaderField("Location").orEmpty()
            when {
                code == 200 -> Answer.OK
                code in 300..399 && location.contains("closedform") -> Answer.CLOSED
                code == 404 || code == 410 -> Answer.CLOSED
                else -> Answer.LATER
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        Log.w("Feedback", "no answer from the form: $e")
        Answer.LATER
    }

    private fun version(context: Context): String {
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        return "${info?.versionName ?: "?"} (${info?.longVersionCode ?: 0}) · Android ${Build.VERSION.RELEASE}"
    }

    /**
     * The block on a widget's page: three choices in one bar. Remove and keep are sent at once;
     * redo opens a field for what to change and a "send" button. After a vote: thanks and "change".
     * Null when the form is switched off or the block could not be built: the page goes without it.
     */
    fun block(context: Context, widget: String): View? = try {
        if (!enabled(context)) null else LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val box = this
            fun draw(editing: Boolean, picked: Int) {
                box.removeAllViews()
                box.add(Ds.label(context, "Как вам виджет?"))
                val voted = vote(context, widget)
                if (voted >= 0 && !editing) {
                    box.add(Ds.done(context, "Спасибо! Ваш голос: «${VOTES[voted]}»"), top = 10)
                    box.add(Ds.link(context, "Изменить") { draw(editing = true, picked = -1) }, top = 2)
                    return
                }
                box.add(Ds.segmented(context, VOTES, picked) { index ->
                    if (index == REDO) draw(editing = true, picked = REDO)
                    else {
                        send(context, widget, index, "")
                        draw(editing = false, picked = -1)
                    }
                }, top = 8)
                if (picked == REDO) {
                    val field = Ds.field(context, "Что переделать? Можно не писать", MAX_TEXT)
                    box.add(field, top = 10)
                    box.add(Ds.atEnd(context, Ds.pill(context, "Отправить", filled = false) {
                        send(context, widget, REDO, field.text.toString())
                        draw(editing = false, picked = -1)
                    }), top = 10)
                }
            }
            draw(editing = false, picked = -1)
        }
    } catch (e: Exception) {
        Log.w("Feedback", "block not shown", e)
        null
    }
}
