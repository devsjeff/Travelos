package com.travelos.india.web

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.travelos.india.MainActivity
import org.json.JSONObject

/**
 * Voice input for the website's microphone buttons.
 * A WebView does not include the browser's "Web Speech" voice recogniser, so the page's
 * `SpeechRecognition` object is replaced (assets/native/shim.js) by one that talks to Android's own
 * speech recogniser through this class. The page code does not change.
 */
class SpeechBridge(private val activity: MainActivity, private val page: PageReply) {

    private var recognizer: SpeechRecognizer? = null

    /** False on phones with no speech service installed; then the website shows its normal "use keyboard mic" hint. */
    val available: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(activity)

    fun start(lang: String, interim: Boolean) {
        if (!available) { fail("service-not-allowed"); return }
        activity.withPermission(arrayOf(Manifest.permission.RECORD_AUDIO)) { granted ->
            if (granted) listen(lang, interim) else fail("not-allowed")
        }
    }

    /** "Done speaking": the recogniser still delivers what it heard. */
    fun stop() { recognizer?.stopListening() }

    /** Cancel: nothing more is delivered, only the final "end" event. */
    fun abort() {
        if (recognizer == null) return
        release()
        event("end")
    }

    fun release() {
        recognizer?.apply { setRecognitionListener(null); cancel(); destroy() }
        recognizer = null
    }

    private fun listen(lang: String, interim: Boolean) {
        release()
        val r = SpeechRecognizer.createSpeechRecognizer(activity)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = event("start")
            override fun onBeginningOfSpeech() = event("speechstart")
            override fun onPartialResults(partialResults: Bundle?) {
                if (interim) result(partialResults, final = false)
            }
            override fun onResults(results: Bundle?) {
                result(results, final = true)
                event("end")
                release()
            }
            override fun onError(error: Int) {
                fail(codeFor(error))
                release()
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, interim)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, activity.packageName)
        }
        r.startListening(intent)
    }

    private fun result(bundle: Bundle?, final: Boolean) {
        val text = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
        val confidence = bundle.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()
        val o = JSONObject().put("t", "sr").put("e", "result").put("text", text).put("final", final)
        if (confidence != null && confidence >= 0f) o.put("conf", confidence.toDouble())
        page.send(o)
    }

    private fun event(name: String) = page.send(JSONObject().put("t", "sr").put("e", name))

    private fun fail(code: String) {
        page.send(JSONObject().put("t", "sr").put("e", "error").put("code", code))
        event("end")
    }

    /** Android error numbers -> the error words the Web Speech API (and the website) understands. */
    private fun codeFor(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "no-speech"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "network"
        SpeechRecognizer.ERROR_AUDIO -> "audio-capture"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "not-allowed"
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "language-not-supported"
        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "service-not-allowed"
        else -> "aborted"
    }
}
