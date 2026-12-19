package com.ultron.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.tauri.PermissionState
import app.tauri.annotation.Command
import app.tauri.annotation.InvokeArg
import app.tauri.annotation.Permission
import app.tauri.annotation.PermissionCallback
import app.tauri.annotation.TauriPlugin
import app.tauri.plugin.Invoke
import app.tauri.plugin.JSObject
import app.tauri.plugin.Plugin
import java.util.Locale
import java.util.UUID

@InvokeArg
class ListenArgs {
    var lang: String? = null
}

@InvokeArg
class SpeakArgs {
    var text: String = ""
    var lang: String? = null
}

/**
 * The phone's own speech for the Ultron HUD (see frontend/src/lib/phone.ts):
 *   listen -> { text }  one sentence from Android's recognizer, "" on silence
 *   speak               resolves when the sentence has been spoken
 *   stop                stops speaking and listening at once
 */
@TauriPlugin(
    permissions = [
        Permission(strings = [Manifest.permission.RECORD_AUDIO], alias = VoicePlugin.MIC)
    ]
)
class VoicePlugin(private val activity: Activity) : Plugin(activity) {
    companion object {
        const val MIC = "microphone"
    }

    private var recognizer: SpeechRecognizer? = null
    private var listening: Invoke? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitDone = false
    private val waitingForTts = mutableListOf<() -> Unit>()
    private val speaking = mutableMapOf<String, Invoke>()

    override fun load(webView: android.webkit.WebView) {
        super.load(webView)
        tts = TextToSpeech(activity) { status ->
            activity.runOnUiThread {
                ttsReady = status == TextToSpeech.SUCCESS
                ttsInitDone = true
                val queued = waitingForTts.toList()
                waitingForTts.clear()
                queued.forEach { it() }
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finishSpeaking(utteranceId)
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finishSpeaking(utteranceId)
            override fun onStop(utteranceId: String?, interrupted: Boolean) = finishSpeaking(utteranceId)
        })
    }

    // ------------------------------------------------------------------ listen

    @Command
    fun listen(invoke: Invoke) {
        if (getPermissionState(MIC) != PermissionState.GRANTED) {
            requestPermissionForAlias(MIC, invoke, "micPermissionCallback")
            return
        }
        startListening(invoke)
    }

    @PermissionCallback
    private fun micPermissionCallback(invoke: Invoke) {
        if (getPermissionState(MIC) == PermissionState.GRANTED) {
            startListening(invoke)
        } else {
            invoke.reject("Ultron needs the microphone to hear you.")
        }
    }

    private fun startListening(invoke: Invoke) {
        val args = invoke.parseArgs(ListenArgs::class.java)
        activity.runOnUiThread {
            if (!SpeechRecognizer.isRecognitionAvailable(activity)) {
                invoke.reject("This phone has no speech recognizer. Install or enable Google speech services.")
                return@runOnUiThread
            }
            endListening("") // only one listener at a time
            val rec = SpeechRecognizer.createSpeechRecognizer(activity)
            recognizer = rec
            listening = invoke
            rec.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    endListening(text)
                }

                // Silence, no match and busy all mean "nothing heard": the HUD just listens again.
                override fun onError(error: Int) = endListening("")
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                args.lang?.takeIf { it.isNotBlank() }?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
            }
            rec.startListening(intent)
        }
    }

    /** Resolve the waiting listen call (once) and free the recognizer. Main thread. */
    private fun endListening(text: String) {
        val call = listening
        listening = null
        recognizer?.destroy()
        recognizer = null
        call?.resolve(JSObject().put("text", text))
    }

    // ------------------------------------------------------------------- speak

    @Command
    fun speak(invoke: Invoke) {
        val args = invoke.parseArgs(SpeakArgs::class.java)
        activity.runOnUiThread {
            val say = {
                val engine = tts
                if (!ttsReady || engine == null) {
                    invoke.reject("Text-to-speech is not available on this phone.")
                } else {
                    args.lang?.takeIf { it.isNotBlank() }?.let { engine.language = Locale.forLanguageTag(it) }
                    val id = UUID.randomUUID().toString()
                    speaking[id] = invoke
                    // QUEUE_ADD: the HUD sends one sentence at a time, in order.
                    if (engine.speak(args.text, TextToSpeech.QUEUE_ADD, null, id) != TextToSpeech.SUCCESS) {
                        speaking.remove(id)
                        invoke.reject("Could not speak.")
                    }
                }
            }
            if (ttsInitDone || tts == null) say() else waitingForTts.add(say)
        }
    }

    private fun finishSpeaking(id: String?) {
        activity.runOnUiThread {
            if (id != null) speaking.remove(id)?.resolve()
        }
    }

    // -------------------------------------------------------------------- stop

    @Command
    fun stop(invoke: Invoke) {
        activity.runOnUiThread {
            tts?.stop()
            val pending = speaking.values.toList()
            speaking.clear()
            pending.forEach { it.resolve() }
            recognizer?.cancel()
            endListening("")
            invoke.resolve()
        }
    }
}
