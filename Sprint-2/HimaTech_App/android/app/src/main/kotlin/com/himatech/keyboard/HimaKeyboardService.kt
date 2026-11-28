package com.himatech.keyboard

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import com.himatech.keyboard.analysis.AlertPolicy
import com.himatech.keyboard.analysis.AnalysisPipeline
import com.himatech.keyboard.analysis.ChildProfile
import com.himatech.keyboard.analysis.EventSink
import com.himatech.keyboard.analysis.MessageTracker
import com.himatech.keyboard.onnx.OnnxClassifier
import com.himatech.keyboard.onnx.ExperimentalClassifier
import com.himatech.keyboard.onnx.RiskConfigLoader
import com.himatech.keyboard.analysis.DemoRiskHistory
import com.himatech.keyboard.analysis.DynamicRiskScore
import com.himatech.keyboard.analysis.RiskMemory
import com.himatech.keyboard.analysis.RiskEvent
import com.himatech.keyboard.analysis.RiskResult
import com.himatech.keyboard.analysis.Role
import java.time.Instant
import java.util.Locale
import java.util.concurrent.Executors

class HimaKeyboardService : InputMethodService() {


    private lateinit var keyboard: KeyboardView
    private lateinit var pipeline: AnalysisPipeline
    private lateinit var classifier: ExperimentalClassifier
    private var developerReceiver: BroadcastReceiver? = null
    private val main = Handler(Looper.getMainLooper())

    private var page = Page.ARABIC
    private var letters = Page.ARABIC   // which letters page ABC / 🌐 go back to

    /** Package of the app being typed in; context is kept per app. */
    private var currentApp = ""
    private var analyzing = false

    /** Suggestion strip allowed in this field (not passwords, not inside HimaTech). */
    private var suggesting = false

    /** Last finished Arabic message was classified Normal (set on the analysis worker before learning). */
    @Volatile private var lastMessageNormal = false

    /** Dynamic Risk Score history (no text). Null if the risk config is missing or outdated. */
    @Volatile private var riskMemory: RiskMemory? = null

    /** Which message raises a parent alert (last result of a sent message, harmful, p >= 0.80). */
    private val alertPolicy = AlertPolicy()

    /** Child profile written by the app at pairing. Re-read when a field opens, so a new age applies. */
    @Volatile private var child: ChildSettings = ChildSettings(false, "c_unpaired", "", ChildSettings.DEFAULT_AGE)

    private val tracker = MessageTracker { pending ->
        Log.d(TAG, "analyzing: final=${pending.isFinal} chars=${pending.message.length}") // length only
        if (analyzing && TextBoundary.containsArabic(pending.message)) {
            Log.d(AI_TAG, "Arabic boundary submitted; final=${pending.isFinal} duplicate=${pending.alreadyAnalyzed}")
            pipeline.submit(currentApp, pending) // learned after its result, in onFinalMessage, only if Normal
        } else if (analyzing && pending.isFinal) {
            // Not Arabic, so the model doesn't analyze it: learn its words (blocklist still applies).
            LearnedWords.learn(applicationContext, pending.message)
        }
    }
    private val idleCheck = Runnable { tracker.onIdle() }

    override fun onCreate() {
        super.onCreate()
        letters = if (prefs().getString(PREF_LANG, "ar") == "en") Page.ENGLISH else Page.ARABIC
        page = letters
        val executor = Executors.newSingleThreadExecutor()
        classifier = ExperimentalClassifier(
            load = {
                OnnxClassifier(applicationContext, onScores = { result, scores, typeProbabilities ->
                    if (classifier.enabled) Log.d(AI_TAG,
                        "model=${result.modelVersion} Type=${result.type} Role=${result.role} p=${result.confidence} " +
                        "Type_p=${typeProbabilities.map { String.format(Locale.US, "%.4f", it) }} " +
                        "Role_sigmoids=${scores.drop(13)}")
                }).also { Log.d(AI_TAG, "decoder: role_threshold=${it.roleThreshold} temperature=${it.temperature}") }
            },
            resourcesAvailable = { loading ->
                val memory = ActivityManager.MemoryInfo()
                getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
                !memory.lowMemory && memory.availMem >= (if (loading) 1200L else 256L) * 1024 * 1024
            },
            onStatus = { Log.d(AI_TAG, it) },
        )
        classifier.setEnabled(true) // FP32 is active; load lazily at the first permitted text boundary.
        Log.i(AI_TAG, "keyboard analysis ready: FP32=true debug=${BuildConfig.DEBUG} ArabicOnly=true")
        child = ChildSettings.load(applicationContext)
        riskMemory = createRiskMemory(child.ageBand)
        pipeline = AnalysisPipeline(
            classifier = classifier,
            // Unused in diagnostic mode: alerts are raised in endRiskMessage() through AlertPolicy.
            sink = EventSink { },
            profile = ChildProfile(childId = child.childId, ageBand = child.ageBand),
            executor = executor,
            diagnosticOnly = true,
            onResult = { result ->
                if (BuildConfig.DEBUG && (classifier.enabled || result.modelVersion == "fake-v0")) {
                    if (result.modelVersion == "fake-v0") Log.d(AI_TAG, "fallback=FakeClassifier; FP32 result unavailable")
                }
                alertPolicy.onResult(result)
                logRisk(result)
            },
            onError = { Log.w(AI_TAG, "analysis failed: ${it.javaClass.simpleName}") },
            onMessageEnd = { app -> endRiskMessage(app) },
            // On-phone word learning: only from messages the model found Normal.
            onFinalMessage = { pending -> if (lastMessageNormal) LearnedWords.learn(applicationContext, pending.message) },
        )
        WordSuggestions.preload(applicationContext)
        if (BuildConfig.DEBUG) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action != FP32_ACTION) return
                    classifier.setEnabled(intent.getBooleanExtra("enabled", false))
                    pipeline.clearPending()
                    tracker.reset()
                    pipeline.executeControl { alertPolicy.reset(); classifier.releaseIfDisabled() }
                    Log.d(AI_TAG, "FP32 enabled=${classifier.enabled}")
                }
            }
            // Shell has DUMP permission; ordinary apps cannot toggle this developer control.
            val filter = IntentFilter(FP32_ACTION)
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(receiver, filter, "android.permission.DUMP", null, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(receiver, filter, "android.permission.DUMP", null)
            }
            developerReceiver = receiver
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        val memory = ActivityManager.MemoryInfo()
        getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        Log.d(AI_TAG, "memory trim: level=$level lowMemory=${memory.lowMemory} availableMiB=${memory.availMem / (1024 * 1024)}")
        if (MemoryPressurePolicy.shouldPause(level, memory.lowMemory, memory.availMem)) pauseFp32ForMemory()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        pauseFp32ForMemory()
    }

    private fun pauseFp32ForMemory() {
        if (!::classifier.isInitialized || !::pipeline.isInitialized) return
        pipeline.clearPending()
        tracker.reset()
        pipeline.executeControl { alertPolicy.reset(); classifier.pauseForMemory() }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Dark/light changed while the keyboard is on screen.
        if (::keyboard.isInitialized && keyboard.isDark != KeyboardView.isNight(this)) {
            setInputView(onCreateInputView())
            updateSuggestions()
        }
    }

    override fun onCreateInputView(): View {
        keyboard = KeyboardView(this, ::onKey, ::onSuggestionPicked)
        keyboard.show(page)
        return keyboard
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        if (!restarting) closeField()
        currentApp = attribute?.packageName.orEmpty()
        // Never analyze what is typed inside HimaTech itself (parent PIN, pairing code, child name).
        analyzing = currentApp != packageName && InputPolicy.mayAnalyze(attribute)
        suggesting = currentApp != packageName && InputPolicy.maySuggest(attribute)
        refreshChild()
        if (BuildConfig.DEBUG) Log.d(TAG, "field opened: analyzing=$analyzing") // no text, ever
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // The phone switched dark/light since the keyboard was built: rebuild it in the new colours.
        if (keyboard.isDark != KeyboardView.isNight(this)) setInputView(onCreateInputView())
        page = letters
        keyboard.show(page)
        updateSuggestions()
    }

    override fun onFinishInput() {
        closeField()
        super.onFinishInput()
    }

    override fun onDestroy() {
        main.removeCallbacks(idleCheck)
        developerReceiver?.let { unregisterReceiver(it) }
        classifier.setEnabled(false)
        pipeline.shutdown()
        super.onDestroy()
    }

    /** Called after every edit, including the app clearing the field after "send". */
    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        updateSuggestions()
        if (!analyzing) return
        val text = readField() ?: return
        // Only restart the idle timer when the text really changed. Android often sends a second
        // update for the same text; cancelling on that one meant idle analysis never ran.
        if (tracker.onText(text)) {
            main.removeCallbacks(idleCheck)
            main.postDelayed(idleCheck, if (TextBoundary.isBoundary(text)) BOUNDARY_MS else IDLE_MS)
        }
    }

    /** Keyboard hidden (back button) while the field keeps focus: the child stopped typing. */
    override fun onFinishInputView(finishingInput: Boolean) {
        main.removeCallbacks(idleCheck)
        if (analyzing) tracker.onIdle()
        super.onFinishInputView(finishingInput)
    }

    private fun closeField() {
        main.removeCallbacks(idleCheck)
        if (analyzing) tracker.onFieldClosed() else tracker.reset()
    }

    /** Only what is in the child's own input field. Never the conversation on screen. */
    private fun readField(): String? {
        val ic = currentInputConnection ?: return null
        val before = ic.getTextBeforeCursor(MAX_FIELD_CHARS, 0) ?: return null
        val after = ic.getTextAfterCursor(MAX_FIELD_CHARS, 0) ?: ""
        return before.toString() + after.toString()
    }

    private fun onKey(key: Key, output: String) {
        val ic = currentInputConnection ?: return
        when (key.type) {
            KeyType.CHAR -> {
                ic.commitText(output, 1)
                if (keyboard.shifted) keyboard.show(page, shifted = false)
            }
            KeyType.SPACE -> ic.commitText(" ", 1)
            KeyType.DELETE -> {
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) ic.commitText("", 1)
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) // lets the app delete whole emoji
            }
            KeyType.ENTER -> onEnter()
            KeyType.SHIFT -> keyboard.show(page, shifted = !keyboard.shifted)
            KeyType.LANG -> {
                letters = if (letters == Page.ARABIC) Page.ENGLISH else Page.ARABIC
                prefs().edit().putString(PREF_LANG, if (letters == Page.ENGLISH) "en" else "ar").apply()
                switchTo(letters)
            }
            KeyType.SYMBOLS -> switchTo(Page.SYMBOLS)
            KeyType.EMOJI -> switchTo(Page.EMOJI)
            KeyType.LETTERS -> switchTo(letters)
        }
    }

    private fun onEnter() {
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnterAction = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val hasAction = !noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED
        if (hasAction) {
            if (analyzing && action == EditorInfo.IME_ACTION_SEND) tracker.onSend()
            currentInputConnection?.performEditorAction(action)
        } else {
            currentInputConnection?.commitText("\n", 1)
        }
    }

    private fun switchTo(p: Page) {
        page = p
        keyboard.show(p)
        updateSuggestions()
    }

    // ---------------- Suggestion strip ----------------

    /** The letters right before the cursor (the word being typed); empty after a space. */
    private fun currentPrefix(): String {
        val before = currentInputConnection?.getTextBeforeCursor(MAX_WORD_CHARS, 0)?.toString() ?: return ""
        var i = before.length
        while (i > 0) {
            val c = before[i - 1]
            if (Character.isLetter(c) || c == '\'' || c in 'ً'..'ٟ') i-- else break
        }
        return before.substring(i)
    }

    private fun updateSuggestions() {
        if (!::keyboard.isInitialized) return
        if (!suggesting || (page != Page.ARABIC && page != Page.ENGLISH)) {
            keyboard.setSuggestions(emptyList())
            return
        }
        keyboard.setSuggestions(WordSuggestions.suggest(applicationContext, currentPrefix()))
    }

    /** Replaces the word being typed with [word] and a space. Goes through the normal edit path, so analysis sees it. */
    private fun onSuggestionPicked(word: String) {
        val ic = currentInputConnection ?: return
        val prefix = currentPrefix()
        ic.beginBatchEdit()
        if (prefix.isNotEmpty()) ic.deleteSurroundingText(prefix.length, 0)
        ic.commitText("$word ", 1)
        ic.endBatchEdit()
    }

    private fun prefs() = getSharedPreferences("keyboard", MODE_PRIVATE)

    private fun today() = System.currentTimeMillis() / 86_400_000.0

    /** Scores as if the message being typed were sent now. Never logs text. */
    private fun logRisk(result: RiskResult) {
        val memory = riskMemory ?: return
        if (result.modelVersion == "fake-v0" || !classifier.enabled) return
        logSnapshot("message", memory, memory.onResult(result, today()))
    }

    private fun endRiskMessage(app: String) {
        val last = alertPolicy.lastResult()
        lastMessageNormal = last != null && last.modelVersion != AlertPolicy.FAKE_MODEL && !last.isRisk
        val memory = riskMemory
        val alertOn = alertPolicy.onMessageEnd()
        if (alertOn != null) raiseAlert(alertOn, memory, app)
        if (memory == null) return
        val added = memory.onMessageEnd(today())
        Log.d(AI_TAG, "risk: message ended; added_to_history=$added history=${memory.historySize()}")
    }

    /**
     * Stores a text-free alert for the parent screens (phase 1: on this phone).
     * Called on the analysis worker before the message joins the risk history, so the snapshot
     * already includes this message as its draft.
     */
    private fun raiseAlert(result: RiskResult, memory: RiskMemory?, app: String) {
        val profile = child
        val event = RiskEvent.from(result, ChildProfile(profile.childId, profile.ageBand), Instant.now())
        val snapshot = memory?.snapshot(today())
        val drs = when (result.track) {
            Role.VICTIM -> snapshot?.victim
            Role.AGGRESSOR -> snapshot?.aggressor
            else -> null
        }
        try {
            // The app name is shown to the parent (team decision, 2026-11-20). Never the text.
            AlertStore.add(applicationContext, event, drs?.drs, drs?.level, app, appLabel(app))
            Log.i(AI_TAG, "alert: type=${event.type} role=${event.role} p=${event.confidence} " +
                "drs=${drs?.let { String.format(Locale.US, "%.1f %s", it.drs, it.level) } ?: "n/a"}")
        } catch (e: Exception) {
            Log.w(AI_TAG, "alert: not stored (${e.javaClass.simpleName})")
        }
    }

    /** "WhatsApp", "Snapchat"... from the package; the package itself if Android won't say. */
    private fun appLabel(pkg: String): String = try {
        if (pkg.isEmpty()) "" else packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    private fun createRiskMemory(ageBand: String): RiskMemory? = try {
        val (params, info) = RiskConfigLoader.load(applicationContext)
        if (params == null) { Log.w(AI_TAG, "risk: disabled ($info)"); null } else {
            val seed = if (DEMO_RISK_HISTORY) DemoRiskHistory.seed(today()) else emptyList()
            RiskMemory(DynamicRiskScore(params), ageBand, seed).also {
                Log.d(AI_TAG, "risk: ready age=$ageBand $info history=${seed.size}" +
                    if (DEMO_RISK_HISTORY) " (DEMO: assumed events, not real data)" else "")
                logSnapshot("start", it, it.snapshot(today()))
            }
        }
    } catch (e: Exception) {
        Log.w(AI_TAG, "risk: disabled (${e.javaClass.simpleName}: ${e.message})"); null
    }

    /** Picks up a new pairing or age from the app. A new age band starts a new risk memory. */
    private fun refreshChild() {
        val latest = ChildSettings.load(applicationContext)
        if (latest == child) return
        val bandChanged = latest.ageBand != child.ageBand
        child = latest
        Log.d(AI_TAG, "child profile updated: paired=${latest.paired} age=${latest.ageBand}")
        if (bandChanged) pipeline.executeControl { riskMemory = createRiskMemory(latest.ageBand) }
    }

    private fun logSnapshot(stage: String, memory: RiskMemory, s: RiskMemory.Snapshot) {
        val draft = s.draft?.let { "${it.type} track=${it.track} p=${String.format(Locale.US, "%.4f", it.p)}" } ?: "not counted"
        fun fmt(r: com.himatech.keyboard.analysis.DrsResult) =
            String.format(Locale.US, "DRS=%.1f %s S=%.3f stages=%d G=%.1f", r.drs, r.level, r.s, r.stages, r.g)
        Log.d(AI_TAG, "risk[$stage]: age=${memory.ageBand} this=$draft | Victim ${fmt(s.victim)} | " +
            "Aggressor ${fmt(s.aggressor)} | history=${s.historySize}")
    }

    companion object {
        private const val TAG = "HimaKeyboard"
        private const val AI_TAG = "HimaTechAI"
        private const val FP32_ACTION = "com.himatech.keyboard.DEBUG_FP32"
        private const val PREF_LANG = "lang"
        private const val IDLE_MS = 4000L
        private const val BOUNDARY_MS = 300L
        private const val MAX_FIELD_CHARS = 2000
        private const val MAX_WORD_CHARS = 40

        /**
         * Seed the risk history with ASSUMED demo events (DemoRiskHistory). Off now that real alerts
         * reach the parent screens: invented history would inflate the score a parent sees.
         */
        private const val DEMO_RISK_HISTORY = false

    }
}
