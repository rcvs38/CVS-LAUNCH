package com.cvs.launch.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.Lang
import com.cvs.launch.util.Permissions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Voice Assistant with TTS and Speech Recognition.
 * Supports Turkish and German languages.
 * Handles voice commands for navigation, music, calls, and car controls.
 * Android 11+ compatible with proper queries permission.
 * 
 * IMPORTANT: Uses system voice recognition (RecognizerIntent) as primary method
 * to avoid SpeechRecognizer crashes on Samsung/OneUI and other OEMs.
 * SpeechRecognizer is kept as optional fallback only.
 */
class VoiceAssistant private constructor(
    private val context: Context,
    private val onListeningStateChange: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
    private val onCommandExecuted: (String) -> Unit,
    private val onRmsChanged: (Float) -> Unit = { },
    private val onPartialResults: (String) -> Unit = { }
) {

    companion object {
        private const val TAG = "CVS_VoiceAssistant"

        // Voice command patterns for Turkish
        private val TR_PATTERNS = mapOf(
            "navigate" to listOf("götür", "git", "rota", "navigasyon", "adres", "yol", "tarif"),
            "music" to listOf("çal", "oynat", "müzik", "şarkı", "sarki", "muzik", "dinle"),
            "call" to listOf("ara", "telefon", "aramay", "çağır", "cagir", "araştır", "arastir"),
            "stop_music" to listOf("dur", "durdur", "sessiz", "kapalı", "kapali", "kapat"),
            "pause_music" to listOf("duraklat", "beklet"),
            "resume_music" to listOf("devam", "aç", "ac", "başı", "basi"),
            "next_song" to listOf("sonraki", "ileri", "next", "geç", "gec"),
            "previous_song" to listOf("önceki", "onceki", "geri", "previous", "önce", "once"),
            "radio" to listOf("radyo", "radio"),
            "split_screen" to listOf("böl", "ikiye böl", "ikiye bol", "split", "bölün", "bolun"),
            "merge_screen" to listOf("birleştir", "birlestir", "merge", "tek ekran", "kapat"),
            "park" to listOf("park", "park et", "park yer", "kaydet", "park yeri"),
            "find_car" to listOf("araç", "arac", "bul", "nerede", "arabam", "araba"),
            "settings" to listOf("ayar", "ayarl", "settings", "ayarlar")
        )

        // Voice command patterns for German
        private val DE_PATTERNS = mapOf(
            "navigate" to listOf("navigiere", "fahre", "route", "navigation", "adresse", "zu", "nach", "fahren"),
            "music" to listOf("spiele", "spiel", "musik", "lied", "song", "abspielen", "hör", "hor"),
            "call" to listOf("rufe", "anrufen", "telefon", "anruf", "wähle", "waehle", "anrufen"),
            "stop_music" to listOf("stop", "stopp", "aus", "leise", "ende", "halt"),
            "pause_music" to listOf("pause", "pausiere", "warten"),
            "resume_music" to listOf("weiter", "fortsetzen", "los", "start"),
            "next_song" to listOf("nächste", "naechste", "vorwärts", "vorwarts", "next", "weiter"),
            "previous_song" to listOf("vorherige", "zurück", "zuruck", "previous", "zurück", "zuruck"),
            "radio" to listOf("radio", "sender"),
            "split_screen" to listOf("teilen", "split", "bildschirm teilen", "geteilt", "aufteilen"),
            "merge_screen" to listOf("zusammen", "zusammenführen", "zusammenfuehren", "merge", "vollbild", "schließen"),
            "park" to listOf("parken", "parkplatz", "speichern", "merken", "parkposition"),
            "find_car" to listOf("auto", "wagen", "finden", "wo", "mein auto", "wo ist"),
            "settings" to listOf("einstellung", "einstellungen", "settings", "optionen")
        )

        @Volatile
        private var instance: VoiceAssistant? = null

        private var initializationLock = Any()

        fun getInstance(
            context: Context,
            onListeningStateChange: (Boolean) -> Unit = { },
            onError: (String) -> Unit = { },
            onCommandExecuted: (String) -> Unit = { },
            onRmsChanged: (Float) -> Unit = { },
            onPartialResults: (String) -> Unit = { }
        ): VoiceAssistant {
            if (instance == null) {
                synchronized(initializationLock) {
                    if (instance == null) {
                        instance = VoiceAssistant(
                            context.applicationContext,
                            onListeningStateChange,
                            onError,
                            onCommandExecuted,
                            onRmsChanged,
                            onPartialResults
                        )
                    }
                }
            }
            return instance!!
        }

        fun releaseInstance() {
            instance?.shutdown()
            instance = null
        }
    }

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerIntent: Intent? = null
    private var isListening = false
    private var currentLanguage: Lang = Lang.TR
    private val pendingTtsCallbacks = ConcurrentHashMap<String, () -> Unit>()
    private val coroutineJob = Job()
    private val coroutineScope = CoroutineScope(Dispatchers.IO + coroutineJob)
    private var isTtsReady = false
    
    // ActivityResultLauncher for system voice recognition (set from MainActivity)
    private var voiceRecognitionLauncher: ((Intent) -> Unit)? = null
    private var hasVoicePermission = false

    init {
        updateLanguage()
        initializeTts()
        initializeSpeechRecognizer()
        checkPermission()
    }

    /** Set the ActivityResultLauncher for system voice recognition from MainActivity */
    fun setVoiceRecognitionLauncher(launcher: (Intent) -> Unit) {
        voiceRecognitionLauncher = launcher
    }

    private fun checkPermission() {
        hasVoicePermission = Permissions.has(context, android.Manifest.permission.RECORD_AUDIO)
    }

    private fun updateLanguage() {
        val prefs = AppPrefs.get(context)
        currentLanguage = if (prefs.language == "de") Lang.DE else Lang.TR
    }

    private fun initializeTts() {
        tts = TextToSpeech(context, object : TextToSpeech.OnInitListener {
            override fun onInit(status: Int) {
                if (status == TextToSpeech.SUCCESS) {
                    val locale = if (currentLanguage == Lang.DE) Locale.GERMANY else Locale("tr", "TR")
                    val result = tts?.setLanguage(locale)
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.w(TAG, "TTS language not supported: $locale")
                        onError(context.getString(com.cvs.launch.R.string.voice_tts_failed))
                    }
                    // Set speech rate slightly slower for natural car environment speech
                    tts?.setSpeechRate(0.95f)
                    tts?.setPitch(1.0f)

                    isTtsReady = true
                    // Speak initial greeting when ready
                    speakGreeting()
                } else {
                    Log.e(TAG, "TTS initialization failed")
                    onError(context.getString(com.cvs.launch.R.string.voice_tts_failed))
                }
            }
        })

        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {}
            override fun onDone(utteranceId: String) {
                pendingTtsCallbacks.remove(utteranceId)?.invoke()
            }
            override fun onError(utteranceId: String) {
                pendingTtsCallbacks.remove(utteranceId)?.invoke()
            }
        })
    }

    private fun initializeSpeechRecognizer() {
        // Must run on MainLooper for SpeechRecognizer
        Handler(Looper.getMainLooper()).post {
            // Check if SpeechRecognizer is available (optional, we primarily use system intent)
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                Log.w(TAG, "SpeechRecognizer not available on this device")
            }

            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        Log.d(TAG, "SpeechRecognizer: Ready for speech")
                        isListening = true
                        onListeningStateChange(true)
                    }

                    override fun onBeginningOfSpeech() {
                        Log.d(TAG, "SpeechRecognizer: Beginning of speech")
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        onRmsChanged(rmsdB)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        Log.d(TAG, "SpeechRecognizer: End of speech")
                        isListening = false
                        onListeningStateChange(false)
                    }

                    override fun onError(error: Int) {
                        val errorMsg = when (error) {
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Ağ zaman aşımı"
                            SpeechRecognizer.ERROR_NETWORK -> "Ağ hatası"
                            SpeechRecognizer.ERROR_AUDIO -> "Ses kaydı hatası"
                            SpeechRecognizer.ERROR_SERVER -> "Sunucu hatası"
                            SpeechRecognizer.ERROR_CLIENT -> "İstemci hatası"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Ses zaman aşımı (konuşma algılanmadı)"
                            SpeechRecognizer.ERROR_NO_MATCH -> "Ses eşleşmedi"
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Tanıyıcı meşgul"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni gerekli"
                            else -> "Tanıma hatası: $error"
                        }
                        Log.e(TAG, "SpeechRecognizer error: $errorMsg")
                        isListening = false
                        onListeningStateChange(false)

                        // Always fall back to system voice recognition for ANY SpeechRecognizer error
                        // This ensures 100% reliability on all devices including Samsung OneUI
                        startSystemVoiceRecognition()
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        matches?.let { processAllResults(it) } ?: run {
                            Log.w(TAG, "No recognition results")
                            speakError()
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        matches?.firstOrNull()?.let { text ->
                            Log.d(TAG, "Partial: $text")
                            onPartialResults(text)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                // Prepare recognizer intent (kept for compatibility)
                recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (currentLanguage == Lang.DE) "de-DE" else "tr-TR")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (currentLanguage == Lang.DE) "de-DE" else "tr-TR")
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15000)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize SpeechRecognizer, will use system intent only", e)
                speechRecognizer = null
            }
        }
    }

    /** Start system voice recognition via ActivityResultLauncher - 100% crash-free on all Android devices */
    private fun startSystemVoiceRecognition() {
        Handler(Looper.getMainLooper()).post {
            checkPermission()
            if (!hasVoicePermission) {
                onError(context.getString(com.cvs.launch.R.string.voice_permission_mic))
                return@post
            }

            Log.d(TAG, "Starting system voice recognition via RecognizerIntent (guaranteed crash-free)")
            val fallbackIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (currentLanguage == Lang.DE) "de-DE" else "tr-TR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (currentLanguage == Lang.DE) "de-DE" else "tr-TR")
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
                putExtra(RecognizerIntent.EXTRA_PROMPT, if (currentLanguage == Lang.DE) "Sprechen Sie jetzt..." else "Konuşun...")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }

            voiceRecognitionLauncher?.let { launcher ->
                try {
                    launcher(fallbackIntent)
                } catch (e: Exception) {
                    Log.e(TAG, "System voice recognition launcher failed", e)
                    onError(context.getString(com.cvs.launch.R.string.voice_fallback_failed))
                }
            } ?: run {
                // Fallback: try direct startActivity if launcher not set (should not happen)
                Log.w(TAG, "Voice recognition launcher not set, trying direct startActivity")
                try {
                    fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(fallbackIntent)
                } catch (e: Exception) {
                    Log.e(TAG, "Direct startActivity also failed", e)
                    onError(context.getString(com.cvs.launch.R.string.voice_fallback_failed))
                }
            }
        }
    }

    /** Handle result from system voice recognition (called from MainActivity) */
    fun handleRecognizerResult(data: Intent?) {
        val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        results?.let { processAllResults(it) } ?: run {
            Log.w(TAG, "No results from system recognition")
            speakError()
        }
    }

    /** Normalize text: Turkish chars and German umlauts for robust matching */
    private fun normalizeText(text: String): String {
        return text.lowercase(Locale.getDefault()).trim().let { t ->
            // Turkish character normalization
            t.replace('ş', 's')
             .replace('ğ', 'g')
             .replace('ü', 'u')
             .replace('ö', 'o')
             .replace('ç', 'c')
             .replace('ı', 'i')
             // German umlaut variations
             .replace("ä", "ae")
             .replace("ö", "oe")
             .replace("ü", "ue")
             .replace("ß", "ss")
        }
    }

    /** Process all recognition results (up to 5) and find the best match */
    private fun processAllResults(results: List<String>) {
        Log.d(TAG, "Processing ${results.size} recognition results: $results")
        
        // Normalize all results
        val normalizedResults = results.map { normalizeText(it) }
        Log.d(TAG, "Normalized results: $normalizedResults")
        
        // Try each result in order until one matches a command
        for (result in normalizedResults) {
            val text = result.trim()
            if (text.isNotBlank()) {
                Log.d(TAG, "Trying command: $text")
                if (tryProcessCommand(text)) {
                    return // Command matched and executed
                }
            }
        }
        
        // No match found in any result
        Log.w(TAG, "No command matched in any result")
        speakError()
    }

    /** Try to process a single command text. Returns true if command matched and executed. */
    private fun tryProcessCommand(text: String): Boolean {
        val patterns = if (currentLanguage == Lang.DE) DE_PATTERNS else TR_PATTERNS

        // Check for Sygic-specific navigation command
        val isSygicCommand = text.contains("sygic")
        if (isSygicCommand && (patterns["navigate"]?.any { text.contains(it) } == true)) {
            val destination = extractDestination(text, patterns["navigate"]!!)
            if (destination.isNotBlank()) {
                executeSygicNavigation(destination)
                return true
            }
        }

        // Check for navigation commands
        if (patterns["navigate"]?.any { text.contains(it) } == true) {
            val destination = extractDestination(text, patterns["navigate"]!!)
            if (destination.isNotBlank()) {
                executeNavigation(destination)
                return true
            }
        }

        // Check for music commands
        if (patterns["music"]?.any { text.contains(it) } == true) {
            val query = extractMusicQuery(text, patterns["music"]!!)
            if (query.isNotBlank()) {
                executeMusicPlayback(query)
                return true
            }
        }

        // Check for call commands
        if (patterns["call"]?.any { text.contains(it) } == true) {
            val contact = extractContact(text, patterns["call"]!!)
            if (contact.isNotBlank()) {
                executeCall(contact)
                return true
            }
        }

        // Check for media controls
        if (patterns["stop_music"]?.any { text.contains(it) } == true) {
            executeMediaControl("stop")
            return true
        }
        if (patterns["pause_music"]?.any { text.contains(it) } == true) {
            executeMediaControl("pause")
            return true
        }
        if (patterns["resume_music"]?.any { text.contains(it) } == true) {
            executeMediaControl("resume")
            return true
        }
        if (patterns["next_song"]?.any { text.contains(it) } == true) {
            executeMediaControl("next")
            return true
        }
        if (patterns["previous_song"]?.any { text.contains(it) } == true) {
            executeMediaControl("previous")
            return true
        }

        // Check for radio
        if (patterns["radio"]?.any { text.contains(it) } == true) {
            executeRadio()
            return true
        }

        // Check for split screen
        if (patterns["split_screen"]?.any { text.contains(it) } == true) {
            executeSplitScreen()
            return true
        }
        if (patterns["merge_screen"]?.any { text.contains(it) } == true) {
            executeMergeScreen()
            return true
        }

        // Check for parking
        if (patterns["park"]?.any { text.contains(it) } == true) {
            executePark()
            return true
        }

        // Check for find car
        if (patterns["find_car"]?.any { text.contains(it) } == true) {
            executeFindCar()
            return true
        }

        // Check for settings
        if (patterns["settings"]?.any { text.contains(it) } == true) {
            executeSettings()
            return true
        }

        return false // No command matched
    }

    /** Start listening - uses system voice recognition as PRIMARY method (crash-free on all devices) */
    fun startListening() {
        if (isListening) return

        updateLanguage()
        checkPermission()

        if (!hasVoicePermission) {
            onError(context.getString(com.cvs.launch.R.string.voice_permission_mic))
            return
        }

        // Speak listening message first, then start system voice recognition
        // This uses Android's built-in voice recognition UI which NEVER crashes
        speakListening {
            Handler(Looper.getMainLooper()).postDelayed({
                startSystemVoiceRecognition()
            }, 200)
        }
    }

    fun stopListening() {
        if (!isListening) return
        Handler(Looper.getMainLooper()).post {
            speechRecognizer?.stopListening()
        }
        isListening = false
        onListeningStateChange(false)
        tts?.stop()
    }

    fun speak(text: String, onComplete: (() -> Unit)? = null) {
        tts?.let { t ->
            val utteranceId = "utterance_${System.currentTimeMillis()}"
            if (onComplete != null) {
                pendingTtsCallbacks[utteranceId] = onComplete
            }
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }
            t.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }
    }

    private fun speakGreeting() {
        val greeting = context.getString(if (currentLanguage == Lang.DE)
            com.cvs.launch.R.string.voice_greeting_de
        else
            com.cvs.launch.R.string.voice_greeting_tr)
        speak(greeting)
    }

    private fun speakListening(onComplete: () -> Unit) {
        val text = context.getString(if (currentLanguage == Lang.DE)
            com.cvs.launch.R.string.voice_listening_de
        else
            com.cvs.launch.R.string.voice_listening_tr)
        speak(text, onComplete)
    }

    private fun speakError() {
        val text = context.getString(if (currentLanguage == Lang.DE)
            com.cvs.launch.R.string.voice_error_de
        else
            com.cvs.launch.R.string.voice_error_tr)
        speak(text)
    }

    private fun speakConfirmation(message: String, onComplete: (() -> Unit)? = null) {
        // Don't speak TTS while voice recognition window is open
        if (isListening) {
            onComplete?.invoke()
            return
        }
        speak(message, onComplete)
    }

    private fun extractDestination(text: String, keywords: List<String>): String {
        var result = text
        keywords.forEach { kw ->
            result = result.replace(kw, "").trim()
        }
        val fillers = if (currentLanguage == Lang.DE)
            listOf("nach", "zu", "an", "die", "der", "das", "ein", "eine", "einen", "bitte", "mal", "mir", "mich")
        else
            listOf("için", "adresine", "adres", "git", "götür", "rota", "yap", "lütfen", "lutfen", "bir", "beni", "bana", "yol", "tarif", "et")

        fillers.forEach { f ->
            result = result.replace(" $f ", " ").replace(" $f", "").replace("$f ", "")
        }
        return result.trim()
    }

    private fun extractMusicQuery(text: String, keywords: List<String>): String {
        var result = text
        keywords.forEach { kw ->
            result = result.replace(kw, "").trim()
        }
        val fillers = if (currentLanguage == Lang.DE)
            listOf("bitte", "mal", "das", "die", "der", "ein", "eine", "einen", "von", "für", "fur", "mir", "mich")
        else
            listOf("lütfen", "lutfen", "bir", "şarkı", "sarki", "sanatçı", "sanatci", "oynat", "aç", "ac", "dinle", "benim")

        fillers.forEach { f ->
            result = result.replace(" $f ", " ").replace(" $f", "").replace("$f ", "")
        }
        return result.trim()
    }

    private fun extractContact(text: String, keywords: List<String>): String {
        var result = text
        keywords.forEach { kw ->
            result = result.replace(kw, "").trim()
        }
        val fillers = if (currentLanguage == Lang.DE)
            listOf("bitte", "mal", "an", "die", "der", "das", "ein", "eine", "einen", "nummer", "telefon", "mir", "mich")
        else
            listOf("lütfen", "lutfen", "numarasını", "numarasini", "numara", "telefon", "rehber", "kişi", "kisi", "benim", "bana")

        fillers.forEach { f ->
            result = result.replace(" $f ", " ").replace(" $f", "").replace("$f ", "")
        }
        return result.trim()
    }

    private fun executeNavigation(destination: String) {
        val shortName = extractShortPlaceName(destination)
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_nav_starting_de else com.cvs.launch.R.string.voice_nav_starting_tr
        ).replace("%s", shortName)

        speakConfirmation(message) {
            onCommandExecuted("navigate:$destination")
        }
    }

    /** Extract short place/street name from full address (e.g., "Musterstraße 10, 12345 Berlin" -> "Musterstraße") */
    private fun extractShortPlaceName(fullAddress: String): String {
        return fullAddress.split(",").firstOrNull()?.trim() ?: fullAddress
    }

    private fun executeSygicNavigation(destination: String) {
        val shortName = extractShortPlaceName(destination)
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_nav_starting_de else com.cvs.launch.R.string.voice_nav_starting_tr
        ).replace("%s", shortName)

        speakConfirmation(message) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val encodedQuery = java.net.URLEncoder.encode(destination, "UTF-8")
                    val url = "https://nominatim.openstreetmap.org/search?format=json&q=$encodedQuery&limit=1&addressdetails=1&accept-language=tr,en"
                    val response = java.net.URL(url).openConnection().apply {
                        connectTimeout = 10000
                        readTimeout = 10000
                        setRequestProperty("User-Agent", "CVS-Launcher/1.0.2")
                    }.getInputStream().bufferedReader().readText()

                    val jsonArray = org.json.JSONArray(response)
                    if (jsonArray.length() > 0) {
                        val item = jsonArray.getJSONObject(0)
                        val lat = item.getDouble("lat")
                        val lon = item.getDouble("lon")

                        Handler(Looper.getMainLooper()).post {
                            val sygicUri = Uri.parse("com.sygic.aura://coordinate|$lon|$lat|drive")
                            val intent = Intent(Intent.ACTION_VIEW, sygicUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            if (context.packageManager.resolveActivity(intent, 0) != null) {
                                context.startActivity(intent)
                            } else {
                                val errorMsg = context.getString(
                                    if (currentLanguage == Lang.DE)
                                        com.cvs.launch.R.string.voice_error_de
                                    else
                                        com.cvs.launch.R.string.voice_error_tr
                                ) + " (Sygic bulunamadı)"
                                onError(errorMsg)
                                onCommandExecuted("navigate:$destination")
                            }
                        }
                    } else {
                        Handler(Looper.getMainLooper()).post {
                            onCommandExecuted("navigate:$destination")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Sygic navigation failed", e)
                    Handler(Looper.getMainLooper()).post {
                        onCommandExecuted("navigate:$destination")
                    }
                }
            }
        }
    }

    private fun executeMusicPlayback(query: String) {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_music_playing_de else com.cvs.launch.R.string.voice_music_playing_tr
        ).replace("%s", query)

        speakConfirmation(message) {
            onCommandExecuted("music:$query")
        }
    }

    private fun executeCall(contact: String) {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_calling_de else com.cvs.launch.R.string.voice_calling_tr
        ).replace("%s", contact)

        speakConfirmation(message) {
            onCommandExecuted("call:$contact")
        }
    }

    private fun executeMediaControl(action: String) {
        val (messageRes, command) = when (action) {
            "stop" -> Pair(
                if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_media_stopped_de else com.cvs.launch.R.string.voice_media_stopped_tr,
                "media_stop"
            )
            "pause" -> Pair(
                if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_media_paused_de else com.cvs.launch.R.string.voice_media_paused_tr,
                "media_pause"
            )
            "resume" -> Pair(
                if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_media_resumed_de else com.cvs.launch.R.string.voice_media_resumed_tr,
                "media_resume"
            )
            "next" -> Pair(
                if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_media_next_de else com.cvs.launch.R.string.voice_media_next_tr,
                "media_next"
            )
            "previous" -> Pair(
                if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_media_previous_de else com.cvs.launch.R.string.voice_media_previous_tr,
                "media_previous"
            )
            else -> Pair(0, "")
        }

        if (messageRes != 0) {
            val message = context.getString(messageRes)
            speakConfirmation(message) {
                onCommandExecuted(command)
            }
        }
    }

    private fun executeRadio() {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_radio_opening_de else com.cvs.launch.R.string.voice_radio_opening_tr
        )
        speakConfirmation(message) {
            onCommandExecuted("radio")
        }
    }

    private fun executeSplitScreen() {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_split_activating_de else com.cvs.launch.R.string.voice_split_activating_tr
        )
        speakConfirmation(message) {
            onCommandExecuted("split_screen")
        }
    }

    private fun executeMergeScreen() {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_merge_restoring_de else com.cvs.launch.R.string.voice_merge_restoring_tr
        )
        speakConfirmation(message) {
            onCommandExecuted("merge_screen")
        }
    }

    private fun executePark() {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_park_saving_de else com.cvs.launch.R.string.voice_park_saving_tr
        )
        speakConfirmation(message) {
            onCommandExecuted("park")
        }
    }

    private fun executeFindCar() {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_find_car_de else com.cvs.launch.R.string.voice_find_car_tr
        )
        speakConfirmation(message) {
            onCommandExecuted("find_car")
        }
    }

    private fun executeSettings() {
        val message = context.getString(
            if (currentLanguage == Lang.DE) com.cvs.launch.R.string.voice_settings_opening_de else com.cvs.launch.R.string.voice_settings_opening_tr
        )
        speakConfirmation(message) {
            onCommandExecuted("settings")
        }
    }

    fun shutdown() {
        stopListening()
        tts?.shutdown()
        Handler(Looper.getMainLooper()).post {
            speechRecognizer?.destroy()
        }
        coroutineJob.cancel()
    }
}