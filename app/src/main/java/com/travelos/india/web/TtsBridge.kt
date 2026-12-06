package com.travelos.india.web

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.travelos.india.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Read-aloud for the website (Saathi's replies, "Talk to me", City Planner "Play").
 * A WebView has no `speechSynthesis`, so the page's one is replaced (assets/native/shim.js) by a version that
 * speaks through Android's own text-to-speech engine. The page code does not change.
 */
class TtsBridge(private val activity: MainActivity, private val page: PageReply) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false

    /** Work waiting for the engine to finish starting. Each item knows which page request it belongs to. */
    private class Waiting(val speakId: Int?, val run: (TextToSpeech) -> Unit)
    private val waiting = ArrayList<Waiting>()

    /** True when the phone has a text-to-speech engine installed. */
    @Suppress("DEPRECATION")
    val available: Boolean
        get() = activity.packageManager
            .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0).isNotEmpty()

    fun sendVoices() = withEngine(null) { t ->
        val list = JSONArray()
        try {
            val default = t.defaultVoice?.name
            t.voices.orEmpty()
                .filterNot { it.name.endsWith("-language") }   // placeholder entries, not real voices
                .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))   // offline voices first
                .forEach { v ->
                    list.put(
                        JSONObject()
                            .put("name", v.name)
                            .put("lang", v.locale.toLanguageTag())
                            .put("local", !v.isNetworkConnectionRequired)
                            .put("def", v.name == default),
                    )
                }
        } catch (e: Exception) {
            Log.w(TAG, "could not list voices", e)
        }
        page.send(JSONObject().put("t", "tts").put("e", "voices").put("voices", list))
    }

    fun speak(id: Int, text: String, lang: String, voice: String, rate: Float, pitch: Float, volume: Float) =
        withEngine(id) { t ->
            t.setSpeechRate(rate.coerceIn(0.1f, 4f))
            t.setPitch(pitch.coerceIn(0.1f, 2f))
            val chosen = if (voice.isNotEmpty()) t.voices.orEmpty().firstOrNull { it.name == voice } else null
            if (chosen != null) {
                t.voice = chosen
            } else if (lang.isNotEmpty()) {
                val r = t.setLanguage(Locale.forLanguageTag(lang))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.i(TAG, "no voice installed for $lang, using the phone's default voice")
                }
            }
            val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f)) }
            val chunks = chunk(text, minOf(TextToSpeech.getMaxSpeechInputLength(), 3500))
            chunks.forEachIndexed { i, piece ->
                val uid = "$id:$i:${if (i == chunks.lastIndex) 1 else 0}"
                val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                if (t.speak(piece, mode, params, uid) == TextToSpeech.ERROR) {
                    page.send(JSONObject().put("t", "tts").put("e", "error").put("id", id).put("code", "synthesis-failed"))
                    return@withEngine
                }
            }
        }

    fun cancel() {
        if (ready) tts?.stop()
    }

    fun release() {
        tts?.shutdown()
        tts = null
        ready = false
        waiting.clear()
    }

    private fun withEngine(speakId: Int?, block: (TextToSpeech) -> Unit) {
        val t = tts
        if (t != null && ready) { block(t); return }
        if (failed) { reportFailure(speakId); return }
        waiting.add(Waiting(speakId, block))
        if (t == null) {
            tts = TextToSpeech(activity.applicationContext) { status -> onInit(status) }
        }
    }

    private fun onInit(status: Int) {
        val t = tts
        if (status != TextToSpeech.SUCCESS || t == null) {
            failed = true
            waiting.forEach { reportFailure(it.speakId) }
            waiting.clear()
            return
        }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val p = parse(utteranceId) ?: return
                if (p.index == 0) event("start", p.id)
            }

            override fun onDone(utteranceId: String?) {
                val p = parse(utteranceId) ?: return
                if (p.last) event("end", p.id)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val p = parse(utteranceId) ?: return
                event("error", p.id, "synthesis-failed")
            }

            // Cancelled by the page's own cancel(); the page already knows, so nothing to report.
            override fun onStop(utteranceId: String?, interrupted: Boolean) {}
        })
        ready = true
        val todo = ArrayList(waiting)
        waiting.clear()
        todo.forEach { it.run(t) }
    }

    private fun reportFailure(speakId: Int?) {
        if (speakId != null) event("error", speakId, "synthesis-unavailable")
    }

    private fun event(name: String, id: Int, code: String? = null) {
        val o = JSONObject().put("t", "tts").put("e", name).put("id", id)
        if (code != null) o.put("code", code)
        page.send(o)
    }

    private class Utterance(val id: Int, val index: Int, val last: Boolean)

    private fun parse(uid: String?): Utterance? {
        val p = uid?.split(':') ?: return null
        if (p.size != 3) return null
        return Utterance(p[0].toIntOrNull() ?: return null, p[1].toIntOrNull() ?: return null, p[2] == "1")
    }

    /** The engine refuses very long text, so split on spaces into pieces below its limit. */
    private fun chunk(text: String, max: Int): List<String> {
        if (text.length <= max) return listOf(text.ifBlank { " " })
        val out = ArrayList<String>()
        var rest = text
        while (rest.length > max) {
            var cut = rest.lastIndexOf(' ', max)
            if (cut < max / 2) cut = max
            out.add(rest.substring(0, cut))
            rest = rest.substring(cut).trimStart()
        }
        if (rest.isNotEmpty()) out.add(rest)
        return out
    }

    private companion object {
        const val TAG = "TravelOS"
    }
}
