package com.spacejump.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.speech.RecognizerIntent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.spacejump.app.R
import com.spacejump.app.BuildConfig
import com.spacejump.app.agent.Phase
import com.spacejump.app.data.AppSettings
import com.spacejump.app.data.SecretStore
import com.spacejump.app.service.SessionBus
import com.spacejump.app.service.SpaceJumpService
import com.spacejump.app.service.Speaker
import com.spacejump.app.model.PlayChat
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

class MainActivity : AppCompatActivity() {

    private lateinit var settings: AppSettings
    private lateinit var secrets: SecretStore

    private lateinit var idleGroup: View
    private lateinit var liveGroup: View
    private lateinit var tipsGroup: View
    private lateinit var setupCard: View
    private lateinit var setupTitle: TextView
    private lateinit var setupDetail: TextView
    private lateinit var statusLabel: TextView
    private lateinit var statusDetail: TextView
    private lateinit var timeline: LinearLayout
    private lateinit var timelineEmpty: View
    private lateinit var talk: TextView
    private lateinit var haloOuter: View
    private lateinit var haloInner: View
    private lateinit var modelsLine: TextView
    private var playJob: Job? = null
    private var playSpeaker: Speaker? = null
    private var playBusy = false
    private var playTurnActive = false

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh()
        if (granted && !BuildConfig.NEXORA_FULL_EDITION) launchPlayRecognition()
        else if (!granted) Toast.makeText(this, "Microphone permission is needed for voice chat.", Toast.LENGTH_LONG).show()
    }

    private val recognizePlay = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (heard.isNotBlank()) answerPlay(heard)
            else finishPlayTurn("I didn't hear anything. Tap Talk and try again.")
        } else finishPlayTurn("Voice input cancelled. Tap Talk to try again.")
    }
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { start() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        settings = AppSettings(this)
        secrets = SecretStore(this)

        idleGroup = findViewById(R.id.idle_group)
        liveGroup = findViewById(R.id.live_group)
        tipsGroup = findViewById(R.id.tips_group)
        setupCard = findViewById(R.id.setup_card)
        setupTitle = findViewById(R.id.setup_title)
        setupDetail = findViewById(R.id.setup_detail)
        statusLabel = findViewById(R.id.status_label)
        statusDetail = findViewById(R.id.status_detail)
        timeline = findViewById(R.id.timeline)
        timelineEmpty = findViewById(R.id.timeline_empty)
        talk = findViewById(R.id.talk)
        haloOuter = findViewById(R.id.halo_outer)
        haloInner = findViewById(R.id.halo_inner)
        modelsLine = findViewById(R.id.models_line)

        findViewById<ImageButton>(R.id.settings).setOnClickListener { openSettings() }
        setupCard.setOnClickListener { openSettings() }
        talk.setOnClickListener { onTalk() }
        findViewById<View>(R.id.payment_off).setOnClickListener {
            SpaceJumpService.instance?.turnOffAccess()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { SessionBus.running.collect { refresh() } }
                launch { SessionBus.serviceConnected.collect { refresh() } }
                launch {
                    SessionBus.status.collect { s ->
                        statusLabel.text = if (s.countdown != null) "${s.label} in ${s.countdown}" else s.label
                        statusDetail.text = s.detail
                        statusDetail.visibility = if (s.detail.isEmpty()) View.GONE else View.VISIBLE
                        statusLabel.setTextColor(
                            ContextCompat.getColor(
                                this@MainActivity,
                                when (s.phase) {
                                    Phase.ERROR -> R.color.error
                                    Phase.CONFIRMING -> R.color.amber
                                    else -> R.color.text_primary
                                }
                            )
                        )
                    }
                }
                launch { SessionBus.timeline.collect { renderTimeline(it) } }
            }
        }
    }

    override fun onDestroy() {
        playJob?.cancel()
        playSpeaker?.shutdown()
        playSpeaker = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))

    private fun onTalk() {
        if (!BuildConfig.NEXORA_FULL_EDITION) {
            if (playBusy) {
                playJob?.cancel()
                playSpeaker?.quiet()
                finishPlayTurn("Stopped.")
                return
            }
            if (!Setup.micAllowed(this)) {
                askMic.launch(Manifest.permission.RECORD_AUDIO)
                return
            }
            if (secrets.groqKey.isBlank() && secrets.openRouterKey.isBlank()) {
                Toast.makeText(this, "Add your Groq API key in Settings first.", Toast.LENGTH_LONG).show()
                openSettings()
                return
            }
            launchPlayRecognition()
            return
        }
        if (SessionBus.running.value) {
            SpaceJumpService.instance?.stopSession()
            return
        }
        val missing = Setup.missing(this, secrets)
        if (missing.isNotEmpty()) {
            Toast.makeText(this, "Finish setup first: ${missing.first()}", Toast.LENGTH_SHORT).show()
            openSettings()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Your screen and privacy")
            .setMessage(
                "During an active Nexora session, the assistant reads visible screen text and controls to understand your request. " +
                    "When a task needs it, a screenshot may also be sent with that screen information to the AI provider selected in Settings (OpenRouter). " +
                    "Do not use Nexora on screens containing private messages, passwords, OTPs, banking or payment details. " +
                    "You can stop the session at any time using the Stop button or notification."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ -> continueStarting() }
            .show()
    }


    private fun launchPlayRecognition() {
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech recognition is not available on this phone.", Toast.LENGTH_LONG).show()
            return
        }
        val language = com.spacejump.app.agent.SpeechLanguage.listenAs(settings.language)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to L.Tech Nexora")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        playTurnActive = true
        try { recognizePlay.launch(intent) }
        catch (e: Exception) {
            playTurnActive = false
            Toast.makeText(this, "Unable to start speech recognition: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun answerPlay(heard: String) {
        playTurnActive = true
        playBusy = true
        talk.text = "Stop"
        idleGroup.visibility = View.GONE
        liveGroup.visibility = View.VISIBLE
        tipsGroup.visibility = View.GONE
        haloOuter.visibility = View.INVISIBLE
        haloInner.visibility = View.INVISIBLE
        statusLabel.text = "Thinking"
        statusDetail.text = heard
        statusDetail.visibility = View.VISIBLE
        playJob = lifecycleScope.launch {
            try {
                val answer = if (secrets.groqKey.isNotBlank()) {
                    PlayChat.replyGroq(secrets.groqKey, heard)
                } else {
                    PlayChat.reply(secrets.openRouterKey, settings.primaryModel, heard)
                }
                statusLabel.text = "Nexora"
                statusDetail.text = answer
                if (playSpeaker == null) playSpeaker = Speaker(this@MainActivity, settings.language, {})
                playSpeaker?.say(answer)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                statusLabel.text = "AI request failed"
                statusDetail.text = e.message ?: "Unable to get an AI response. Check your connection, API key, model and OpenRouter credits."
                statusDetail.visibility = View.VISIBLE
            } finally {
                playBusy = false
                talk.text = "Talk"
            }
        }
    }

    private fun finishPlayTurn(message: String) {
        playTurnActive = false
        playBusy = false
        playJob = null
        statusLabel.text = message
        statusDetail.visibility = View.GONE
        liveGroup.visibility = View.GONE
        idleGroup.visibility = View.VISIBLE
        tipsGroup.visibility = View.VISIBLE
        haloOuter.visibility = View.VISIBLE
        haloInner.visibility = View.VISIBLE
        talk.text = "Talk"
    }

    private fun continueStarting() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        start()
    }

    private fun start() {
        val service = SpaceJumpService.instance ?: return openSettings()
        val problem = service.startSession()
        if (problem != null) {
            Toast.makeText(this, problem, Toast.LENGTH_LONG).show()
        } else {
            moveTaskToBack(true)
        }
        refresh()
    }

    private fun refresh() {
        findViewById<View>(R.id.payment_off).visibility =
            if (BuildConfig.NEXORA_FULL_EDITION && Setup.accessibilityOn()) View.VISIBLE else View.GONE
        if (!::talk.isInitialized) return
        if (!BuildConfig.NEXORA_FULL_EDITION && playTurnActive) {
            modelsLine.text = Names.model(settings.primaryModel) +
                if (settings.fallbackModel.isNotBlank() && settings.fallbackModel != settings.primaryModel) "  ·  backup ${Names.model(settings.fallbackModel)}" else ""
            return
        }
        val running = SessionBus.running.value
        val missing = Setup.missing(this, secrets)

        idleGroup.visibility = if (running) View.GONE else View.VISIBLE
        liveGroup.visibility = if (running) View.VISIBLE else View.GONE
        tipsGroup.visibility = if (running) View.GONE else View.VISIBLE
        haloOuter.visibility = if (running) View.INVISIBLE else View.VISIBLE
        haloInner.visibility = if (running) View.INVISIBLE else View.VISIBLE

        talk.text = if (running) "Stop" else "Talk"
        talk.setBackgroundResource(if (running) R.drawable.bg_talk_stop else R.drawable.bg_talk)
        talk.setTextColor(ContextCompat.getColor(this, if (running) R.color.stop_text else R.color.bg))

        if (missing.isEmpty() || running) {
            setupCard.visibility = View.GONE
        } else {
            setupCard.visibility = View.VISIBLE
            setupTitle.text = "Finish setup · ${Setup.total - missing.size} of ${Setup.total} done"
            setupDetail.text = "Next: ${missing.first()}"
        }

        val backup = settings.fallbackModel
        modelsLine.text = Names.model(settings.primaryModel) +
            if (backup.isNotBlank() && backup != settings.primaryModel) "  ·  backup ${Names.model(backup)}" else ""
    }

    private fun renderTimeline(steps: List<Pair<String, String>>) {
        timeline.removeAllViews()
        timelineEmpty.visibility = if (steps.isEmpty()) View.VISIBLE else View.GONE
        steps.takeLast(8).forEachIndexed { i, (what, detail) ->
            val last = i == steps.takeLast(8).size - 1
            timeline.addView(stepRow(what, detail, last))
        }
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun stepRow(what: String, detail: String, last: Boolean): View {
        val color = when (what) {
            "Heard" -> R.color.text_muted
            "Problem", "Refused" -> R.color.error
            "Your turn" -> R.color.amber
            "Done", "Answered" -> R.color.text_primary
            else -> R.color.lime
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(dp(14), LinearLayout.LayoutParams.MATCH_PARENT)
        }
        rail.addView(View(this).apply {
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_voice)?.mutate()
            backgroundTintList = ContextCompat.getColorStateList(this@MainActivity, color)
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { topMargin = dp(6) }
        })
        if (!last) {
            rail.addView(View(this).apply {
                setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.surface_line))
                layoutParams = LinearLayout.LayoutParams(dp(2), 0, 1f).apply { topMargin = dp(4) }
            })
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(12) }
            setPadding(0, 0, 0, dp(18))
        }
        texts.addView(TextView(this).apply {
            text = what
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            textSize = 14f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(dp(92), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        texts.addView(TextView(this).apply {
            text = detail
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(rail)
        row.addView(texts)
        return row
    }
}
