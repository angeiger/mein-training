package de.meintraining.app.workout

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the running workout on the phone, so that a minimised one is still there after
 * the app was closed. Nothing is kept once it has ended: there is no workout history.
 */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("workout", Context.MODE_PRIVATE)

    fun save(session: Session?) {
        prefs.edit().run {
            if (session == null || session.endedAt != null) remove(KEY) else putString(KEY, encode(session))
            apply()
        }
    }

    fun load(): Session? = prefs.getString(KEY, null)?.let { runCatching { decode(it) }.getOrNull() }

    private fun encode(s: Session) = JSONObject().apply {
        put("planId", s.planId)
        put("startedAt", s.startedAt)
        put("touchedAt", s.touchedAt)
        s.currentId?.let { put("currentId", it) }
        s.order?.let { put("order", JSONArray(it)) }
        put("busy", JSONArray(s.busy))
        put("swaps", JSONObject(s.swaps.mapKeys { it.key.toString() }))
        put("done", JSONObject(s.done))
    }.toString()

    private fun decode(text: String): Session {
        val o = JSONObject(text)
        fun longs(a: JSONArray) = List(a.length()) { a.getLong(it) }
        fun strings(a: JSONObject) = a.keys().asSequence().associateWith { a.getString(it) }
        return Session(
            planId = o.getLong("planId"),
            startedAt = o.getLong("startedAt"),
            touchedAt = o.getLong("touchedAt"),
            currentId = if (o.has("currentId")) o.getLong("currentId") else null,
            order = o.optJSONArray("order")?.let(::longs),
            busy = longs(o.getJSONArray("busy")),
            swaps = strings(o.getJSONObject("swaps")).mapKeys { it.key.toLong() },
            done = strings(o.getJSONObject("done")),
        )
    }

    private companion object {
        const val KEY = "session"
    }
}
