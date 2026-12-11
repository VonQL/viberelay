package dev.viberbridge.logger

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var pal: Palette
    private var wide = false

    private lateinit var modeBadge: TextView
    private lateinit var accessRow: StatusRow
    private lateinit var listenerRow: StatusRow
    private lateinit var serverRow: StatusRow
    private lateinit var footerLine: TextView
    private lateinit var bridgeHeadline: TextView
    private lateinit var bridgeStats: TextView
    private lateinit var bridgeNote: TextView
    private lateinit var connectionNote: TextView
    private lateinit var activityNote: TextView
    private lateinit var advancedNote: TextView
    private lateinit var enabledSwitch: Switch
    private lateinit var dryRunSwitch: Switch
    private lateinit var allChatsSwitch: Switch
    private lateinit var chatList: LinearLayout
    private lateinit var urlField: EditText
    private lateinit var secretField: EditText
    private lateinit var selfNameField: EditText
    private lateinit var logList: LinearLayout
    private lateinit var advancedBody: LinearLayout
    private lateinit var advancedToggle: TextView
    private lateinit var advancedCard: LinearLayout
    private lateinit var advancedSpacer: View
    private lateinit var targetView: TextView
    private lateinit var replyText: EditText
    private lateinit var replyDelay: EditText

    private var shownChatsVersion = -1
    private var shownAllChats: Boolean? = null
    private val expandedLog = mutableSetOf<String>()
    private val handler = Handler(Looper.getMainLooper())
    private val onLogChanged: () -> Unit = { refresh() }
    private var updatingSwitches = false

    /** Applies the in-app Appearance choice before any resources or the theme are resolved. */
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
        val night = when (Prefs.appearance(newBase)) {
            1 -> android.content.res.Configuration.UI_MODE_NIGHT_NO
            2 -> android.content.res.Configuration.UI_MODE_NIGHT_YES
            else -> return
        }
        val base = newBase.resources.configuration.uiMode
        applyOverrideConfiguration(android.content.res.Configuration().apply {
            uiMode = (base and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.init(this)
        pal = Palette.of(this)
        val widthDp = resources.configuration.screenWidthDp
        wide = widthDp >= 720
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = vStack().apply { setBackgroundColor(pal.ground) }
        val topBar = buildTopBar()
        root.addView(topBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val sidePad = if (wide) maxOf(24, (widthDp - 1240) / 2) else 16
        val content = vStack().apply { setPadding(dp(sidePad), dp(if (wide) 24 else 16), dp(sidePad), dp(8)) }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(content)
        }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val status = buildStatusCard()
        val bridge = buildBridgeCard()
        val chats = buildChatsCard()
        val connection = buildConnectionCard()
        val activity = buildActivityCard()
        val advanced = buildAdvancedCard()

        if (wide) {
            val left = vStack()
            val right = vStack()
            listOf(status, bridge, advanced).forEach { left.addView(it) }
            listOf(chats, connection, activity).forEach { right.addView(it) }
            val columns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            columns.addView(left, LinearLayout.LayoutParams(dp(400), ViewGroup.LayoutParams.WRAP_CONTENT))
            columns.addView(space(24, 1))
            columns.addView(right, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            content.addView(columns)
        } else {
            listOf(status, bridge, chats, connection, activity, advanced).forEach { content.addView(it) }
        }

        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val h = dp(if (wide) 24 else 16)
            topBar.setPadding(h + bars.left, bars.top, h + bars.right, 0)
            scroll.setPadding(bars.left, 0, bars.right, maxOf(bars.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }
        WindowInsetsControllerCompat(window, root).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = !pal.dark
        }

        urlField.setText(BridgeConfig.webhookUrl(this))
        secretField.setText(BridgeConfig.secret(this))
        selfNameField.setText(BridgeConfig.selfName(this))

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        LogStore.addListener(onLogChanged)
        if (BridgeConfig.enabled(this) && !KeepAliveService.running) KeepAliveService.start(this)
        refresh()
    }

    override fun onPause() {
        LogStore.removeListener(onLogChanged)
        super.onPause()
    }

    // ── Building the screen ─────────────────────────────────────────────

    private fun buildTopBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(pal.shell)
        }
        val inner = hStack().apply { minimumHeight = dp(64) }
        inner.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_mark)
            contentDescription = null
        }, LinearLayout.LayoutParams(dp(22), dp(32)))
        inner.addView(space(14, 1))
        val names = vStack()
        names.addView(text("VibeRelay", 20f, pal.onShell, Type.medium))
        if (wide) names.addView(text("Auto-reply for chat notifications", 13f, pal.onShellMuted))
        inner.addView(names)
        inner.addView(grow())
        inner.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_appearance)
            contentDescription = "Appearance: ${appearanceLabels[Prefs.appearance(this@MainActivity)]}"
            scaleType = ImageView.ScaleType.CENTER
            background = ripple(null, 0x33FFFFFF, 24)
            setOnClickListener { chooseAppearance() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        inner.addView(space(12, 1))
        modeBadge = text("", 15f, Color.WHITE, Type.bold).apply {
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(9), dp(16), dp(9))
        }
        inner.addView(modeBadge)
        bar.addView(inner, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return bar
    }

    private fun card(title: String, hue: Int, vararg trailing: View, heading: TextView? = null): LinearLayout {
        val card = vStack().apply {
            background = rounded(pal.card, 12, pal.border)
            setPadding(dp(20), dp(if (trailing.isEmpty()) 18 else 8), dp(20), dp(20))
        }
        val header = hStack().apply { minimumHeight = dp(if (trailing.isEmpty()) 24 else 48) }
        header.addView(View(this).apply { setBackgroundColor(hue) }, LinearLayout.LayoutParams(dp(10), dp(10)))
        header.addView(space(10, 1))
        val titleView = heading ?: text(title.uppercase(Locale.getDefault()), 13f, pal.heading, Type.bold).apply { letterSpacing = 0.1f }
        titleView.isFocusable = true
        ViewCompat.setAccessibilityHeading(titleView, true)
        header.addView(titleView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        trailing.forEach { header.addView(it) }
        card.addView(header)
        card.addView(space(1, if (trailing.isEmpty()) 14 else 6))
        card.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { bottomMargin = dp(20) }
        return card
    }

    private fun divider(topDp: Int = 0, bottomDp: Int = 0) = View(this).apply {
        setBackgroundColor(pal.divider)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            .apply { topMargin = dp(topDp); bottomMargin = dp(bottomDp) }
    }

    private fun note(value: String) = text(value, 14f, pal.muted).apply { setLineSpacing(0f, 1.15f) }

    /** A flag, a title and a one-line answer; when the answer is no, the fix sits right under it. */
    private inner class StatusRow(title: String, first: Boolean, last: Boolean) {
        val flag = FlagView(this@MainActivity, pal).apply { this.first = first; this.last = last }
        val detail = text("", 14f, pal.muted)
        val hint = note("").apply { visibility = View.GONE }
        val actions = hStack().apply { visibility = View.GONE }
        val view = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(flag, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(space(14, 1))
            val col = vStack().apply { setPadding(0, dp(4), 0, if (last) 0 else dp(16)) }
            col.addView(text(title, 16f, pal.ink, Type.medium))
            col.addView(detail)
            col.addView(hint, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
            col.addView(actions, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
            addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }

        fun show(signal: FlagView.Signal, answer: String, hintText: String? = null, vararg buttons: Pair<String, () -> Unit>) {
            flag.signal = signal
            detail.text = answer
            hint.text = hintText ?: ""
            hint.visibility = if (hintText.isNullOrBlank()) View.GONE else View.VISIBLE
            actions.removeAllViews()
            buttons.forEachIndexed { i, (label, onClick) ->
                if (i > 0) actions.addView(space(8, 1))
                actions.addView(actionButton(label, if (i == 0) ButtonKind.FILLED else ButtonKind.OUTLINED, pal, onClick))
            }
            actions.visibility = if (buttons.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    private fun buildStatusCard(): LinearLayout {
        val c = card("Status", pal.flagYellow)
        accessRow = StatusRow("Notification access", first = true, last = false)
        listenerRow = StatusRow("Listener", first = false, last = false)
        serverRow = StatusRow("Server", first = false, last = true)
        c.addView(accessRow.view)
        c.addView(listenerRow.view)
        c.addView(serverRow.view)
        c.addView(divider(16, 12))
        footerLine = text("", 13f, pal.muted)
        c.addView(footerLine)
        return c
    }

    private fun switchRow(title: String, subtitle: String, sw: Switch, onToggle: (Boolean) -> Unit): LinearLayout {
        sw.setOnCheckedChangeListener { _, on -> if (!updatingSwitches) onToggle(on) }
        sw.contentDescription = title
        tintSwitch(sw)
        val labels = vStack()
        labels.addView(text(title, 16f, pal.ink, Type.medium))
        labels.addView(text(subtitle, 14f, pal.muted).apply { setLineSpacing(0f, 1.1f) })
        return hStack().apply {
            minimumHeight = dp(64)
            setPadding(0, dp(8), 0, dp(8))
            addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(space(16, 1))
            addView(sw)
            background = ripple(null, pressTint(), 8)
            setOnClickListener { if (sw.isEnabled) sw.toggle() }
        }
    }

    /** Press highlight tinted from the ink colour, so it shows in both themes. */
    private fun pressTint() = (pal.ink and 0x00FFFFFF) or 0x24000000

    private fun tintSwitch(sw: Switch) {
        val states = arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = android.content.res.ColorStateList(states, intArrayOf(pal.border, pal.action, pal.switchThumbOff))
        sw.trackTintList = android.content.res.ColorStateList(states, intArrayOf(pal.divider, pal.action, pal.muted))
    }

    /** Inline feedback under a card's controls, instead of a toast that vanishes. */
    private fun inlineNote() = text("", 14f, pal.muted).apply {
        visibility = View.GONE
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
    }

    private fun say(where: TextView, msg: String, error: Boolean = false) {
        where.text = msg
        where.setTextColor(if (error) pal.red else pal.green)
        where.visibility = View.VISIBLE
        where.announceForAccessibility(msg)
        val stamp = msg
        handler.postDelayed({ if (where.text == stamp && !error) where.visibility = View.GONE }, 6000)
    }

    private fun buildBridgeCard(): LinearLayout {
        bridgeHeadline = text("", 20f, pal.ink, Type.medium)
        val c = card("Bridge", pal.flagRed, heading = bridgeHeadline)
        bridgeStats = text("", 14f, pal.muted)
        c.addView(bridgeStats)
        bridgeNote = inlineNote()
        c.addView(bridgeNote)
        c.addView(divider(16, 4))
        enabledSwitch = Switch(this)
        c.addView(switchRow("Bridge on", "Send new messages from your chosen chats to your server", enabledSwitch) { setBridgeEnabled(it) })
        // Going live posts as you, so it sits apart from everything else.
        c.addView(divider(20, 20))
        dryRunSwitch = Switch(this)
        c.addView(switchRow("Dry run", "Call the server and log its reply, but don't post it in Viber", dryRunSwitch) { setDryRun(it) })
        return c
    }

    private fun buildChatsCard(): LinearLayout {
        val c = card("Chats", pal.flagBlue)
        c.addView(note("Only ticked chats are sent to your server. A chat appears here after it sends a message, unticked. Long-press a chat to remove it.").apply { maxWidth = dp(600) })
        allChatsSwitch = Switch(this)
        c.addView(switchRow("All chats", "Send every chat, including ones that message you later", allChatsSwitch) { setAllChats(it) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        c.addView(divider(4, 0))
        chatList = vStack()
        c.addView(chatList)
        return c
    }

    private fun field(label: String, helper: String, id: Int, type: Int, trailing: View? = null): Pair<LinearLayout, EditText> {
        val edit = EditText(this).apply {
            this.id = id
            setSingleLine() // must come before inputType, or it replaces the password transformation
            inputType = type
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(pal.ink)
            setHintTextColor(pal.muted)
            minHeight = dp(52)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), rounded(pal.card, 8, pal.action, 2f))
                addState(intArrayOf(), rounded(pal.card, 8, pal.border, 1.5f))
            }
        }
        val box = vStack()
        val labelView = text(label, 14f, pal.ink, Type.medium).apply { labelFor = id }
        if (trailing == null) box.addView(labelView) else box.addView(hStack(labelView, grow(), trailing))
        box.addView(edit, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
        box.addView(text(helper, 13f, pal.muted), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
        box.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
        return box to edit
    }

    private fun buildConnectionCard(): LinearLayout {
        val c = card("Connection", pal.heading)
        val (urlBox, url) = field("Webhook URL", "Must start with https://. With the bundled server, it's your tunnel address followed by /viber.",
            ID_URL, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        lateinit var secretEdit: EditText
        val reveal = actionButton("Show", ButtonKind.TEXT, pal) {}
        reveal.setOnClickListener {
            val showing = secretEdit.inputType and InputType.TYPE_MASK_VARIATION == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            val sel = secretEdit.selectionEnd
            secretEdit.inputType = InputType.TYPE_CLASS_TEXT or
                if (showing) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            secretEdit.typeface = Type.regular
            secretEdit.setSelection(sel.coerceIn(0, secretEdit.text.length))
            reveal.text = if (showing) "Show" else "Hide"
            reveal.contentDescription = if (showing) "Show shared secret" else "Hide shared secret"
        }
        reveal.contentDescription = "Show shared secret"
        val (secretBox, secret) = field("Shared secret", "The same value as BRIDGE_SECRET in the server's .env file. Hidden so it stays out of screenshots.",
            ID_SECRET, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, reveal)
        secretEdit = secret
        secret.typeface = Type.regular
        val (selfBox, self) = field("Your name in Viber", "How Viber labels your own messages, so VibeRelay never answers itself. Usually Me.",
            ID_SELF, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME)
        urlField = url; secretField = secret; selfNameField = self
        url.hint = "https://example.trycloudflare.com/viber"
        listOf(urlBox, secretBox, selfBox).forEach { c.addView(it) }
        c.addView(hStack(
            actionButton("Save", ButtonKind.FILLED, pal) { if (saveSettings()) say(connectionNote, "Saved.") },
            space(12, 1),
            actionButton("Test webhook", ButtonKind.OUTLINED, pal) { testWebhook() },
        ))
        connectionNote = inlineNote()
        c.addView(connectionNote)
        return c
    }

    private fun buildActivityCard(): LinearLayout {
        val c = card(
            "Activity", pal.green,
            actionButton("Share", ButtonKind.TEXT, pal) { shareLog() },
            space(24, 1),
            actionButton("Clear", ButtonKind.DANGER_TEXT, pal) { confirmClear() },
        )
        activityNote = inlineNote()
        c.addView(activityNote)
        logList = vStack()
        c.addView(logList)
        c.addView(text("Newest first, last 40 entries. Share sends the whole log file.", 13f, pal.muted),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        return c
    }

    private fun buildAdvancedCard(): LinearLayout {
        advancedToggle = actionButton("Show", ButtonKind.TEXT, pal) {
            val open = advancedBody.visibility != View.VISIBLE
            advancedBody.visibility = if (open) View.VISIBLE else View.GONE
            advancedToggle.text = if (open) "Hide" else "Show"
            advancedCard.setPadding(advancedCard.paddingLeft, advancedCard.paddingTop, advancedCard.paddingRight, dp(if (open) 20 else 8))
            advancedSpacer.visibility = if (open) View.VISIBLE else View.GONE
        }
        val c = card("Advanced", pal.muted, advancedToggle)
        advancedCard = c
        advancedSpacer = c.getChildAt(1)
        advancedSpacer.visibility = View.GONE
        c.setPadding(c.paddingLeft, c.paddingTop, c.paddingRight, dp(8))
        advancedBody = vStack().apply { visibility = View.GONE }
        val verbose = Switch(this).apply { isChecked = BridgeConfig.verboseDump(this@MainActivity) }
        advancedBody.addView(switchRow("Verbose dump", "Log every notification's full details, for debugging", verbose) {
            BridgeConfig.setVerboseDump(this, it)
        })
        val viberOnly = Switch(this).apply { isChecked = Prefs.viberOnly(this@MainActivity) }
        advancedBody.addView(switchRow("Dump Viber only", "Off: dump notifications from every app", viberOnly) {
            Prefs.setViberOnly(this, it)
        })
        advancedBody.addView(divider(8, 16))
        advancedBody.addView(text("Manual test reply", 16f, pal.ink, Type.medium))
        advancedBody.addView(note("Sends a real Viber message, as this account, to the most recent chat."))
        targetView = text("", 14f, pal.ink)
        advancedBody.addView(targetView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8); bottomMargin = dp(12) })
        val (replyBox, reply) = field("Reply text", "Leave blank to send [bridge test].", ID_REPLY, InputType.TYPE_CLASS_TEXT)
        val (delayBox, delay) = field("Delay in seconds", "Leave blank to send now. Up to 600.", ID_DELAY, InputType.TYPE_CLASS_NUMBER)
        replyText = reply; replyDelay = delay
        advancedBody.addView(replyBox)
        advancedBody.addView(delayBox)
        advancedBody.addView(hStack(actionButton("Send test reply", ButtonKind.OUTLINED, pal) { sendTestReply() }))
        advancedNote = inlineNote()
        advancedBody.addView(advancedNote)
        c.addView(advancedBody)
        return c
    }

    // ── State ───────────────────────────────────────────────────────────

    private fun refresh() {
        val granted = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        val enabled = BridgeConfig.enabled(this)
        val dry = BridgeConfig.dryRun(this)
        val allChats = BridgeConfig.allChats(this)
        val ticked = ChatRegistry.all(this).count { it.allowed }

        updatingSwitches = true
        enabledSwitch.isChecked = enabled
        dryRunSwitch.isChecked = dry
        allChatsSwitch.isChecked = allChats
        updatingSwitches = false

        when {
            !enabled -> badge("OFF", Color.TRANSPARENT, pal.onShell, pal.onShellMuted)
            dry -> badge("DRY RUN", pal.flagYellow, pal.navy, 0)
            else -> badge("LIVE", pal.flagRed, Color.WHITE, 0)
        }
        bridgeHeadline.text = when {
            !enabled -> "Off. Nothing is sent to your server."
            dry -> "Dry run. Replies are logged, not posted."
            else -> "Live. Replies are posted in Viber."
        }
        val scope = if (allChats) "All chats" else when (ticked) {
            0 -> "No chats ticked yet"
            1 -> "1 chat ticked"
            else -> "$ticked chats ticked"
        }
        val replies = ServerHealth.repliesToday(this)
        bridgeStats.text = "$scope · $replies ${if (replies == 1) "reply" else "replies"} posted today"

        refreshStatus(granted)
        if (shownChatsVersion != ChatRegistry.version || shownAllChats != allChats) rebuildChatList()
        rebuildLog()

        val t = LogStore.latestReplyTarget
        targetView.text = if (t == null) {
            "No chat to reply to yet. Have someone message this Viber account first."
        } else {
            val age = (System.currentTimeMillis() - t.postTime) / 1000
            "Will reply to ${NotificationDumper.q(t.conversation)} (notification ${age}s old)"
        }
    }

    private fun badge(label: String, fill: Int, fg: Int, stroke: Int) {
        modeBadge.text = label
        modeBadge.setTextColor(fg)
        modeBadge.background = rounded(fill, 6, stroke, 1.5f)
        modeBadge.contentDescription = "Bridge mode: $label"
    }

    private fun refreshStatus(granted: Boolean) {
        if (granted) {
            accessRow.show(FlagView.Signal.YES, "Yes · VibeRelay can read Viber notifications")
        } else {
            accessRow.show(
                FlagView.Signal.NO, "No · VibeRelay can't see Viber messages yet",
                if (Build.VERSION.SDK_INT >= 33) "Switch greyed out? Open App info, tap the three-dot menu at the top right, choose Allow restricted settings, then try again." else null,
                "Open notification access" to { open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                "App info" to { openAppInfo() },
            )
        }

        when {
            !granted -> listenerRow.show(FlagView.Signal.UNKNOWN, "Waiting for notification access")
            LogStore.listenerConnected -> listenerRow.show(FlagView.Signal.YES, "Yes · connected and listening")
            else -> listenerRow.show(
                FlagView.Signal.NO, "No · Android has stopped the listener",
                "On Xiaomi and other HyperOS devices: set Battery to No restrictions and turn on Autostart, then reopen VibeRelay.",
                "Battery settings" to { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
                "App info" to { openAppInfo() },
            )
        }

        val h = ServerHealth.last(this)
        val when_ = if (h.at > 0) " · ${clock(h.at)}" else ""
        when {
            BridgeConfig.webhookUrl(this).isBlank() ->
                serverRow.show(FlagView.Signal.UNKNOWN, "No webhook URL yet. Add it under Connection.")
            h.state == ServerHealth.State.OK ->
                serverRow.show(FlagView.Signal.YES, "Yes · answered in ${h.ms} ms$when_")
            h.state == ServerHealth.State.FAILED ->
                serverRow.show(FlagView.Signal.NO, "No · ${h.why.ifBlank { "the last call failed" }}$when_",
                    "Check the server and tunnel are running, and that the URL and secret match.",
                    "Test webhook" to { testWebhook() })
            else -> serverRow.show(FlagView.Signal.UNKNOWN, "Not checked yet", null, "Test webhook" to { testWebhook() })
        }

        footerLine.text = listOf(
            "Keep-alive ${if (KeepAliveService.running) "running" else "stopped"}",
            DeviceInfo.viberVersion(this)?.let { "Viber $it" } ?: "Viber not installed",
            DeviceInfo.device(),
            "VibeRelay ${BuildInfo.VERSION}",
        ).joinToString("  ·  ")
    }

    private fun rebuildChatList() {
        val allChats = BridgeConfig.allChats(this)
        shownChatsVersion = ChatRegistry.version
        shownAllChats = allChats
        chatList.removeAllViews()
        val chats = ChatRegistry.all(this)
        if (chats.isEmpty()) {
            chatList.addView(note("No chats yet. When someone messages this Viber account while VibeRelay is listening, the chat appears here, unticked."),
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
            return
        }
        chats.forEachIndexed { i, chat ->
            if (i > 0) chatList.addView(divider())
            val box = CheckBox(this).apply {
                buttonTintList = android.content.res.ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(pal.action, pal.muted),
                )
                isChecked = chat.allowed
                isEnabled = !allChats
                contentDescription = chat.name
                setOnCheckedChangeListener { _, on ->
                    ChatRegistry.setAllowed(this@MainActivity, chat.id, on)
                    shownChatsVersion = ChatRegistry.version
                    LogStore.add("[${NotificationDumper.now()}] ${NotificationDumper.q(chat.name)} ${if (on) "ticked: forwarded" else "unticked: not forwarded"}")
                }
            }
            val labels = vStack()
            labels.addView(text(chat.name, 16f, pal.ink, Type.medium).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            labels.addView(text("${if (chat.isGroup) "Group" else "1:1"} · last message ${shortTime(chat.lastSeen)}", 13f, pal.muted))
            chatList.addView(hStack().apply {
                minimumHeight = dp(60)
                alpha = if (allChats) 0.7f else 1f
                addView(box)
                addView(space(8, 1))
                addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                background = ripple(null, pressTint(), 8)
                setOnClickListener { if (box.isEnabled) box.toggle() }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Remove ${chat.name}?")
                        .setMessage("It leaves this list and is no longer sent to your server. It comes back, unticked, the next time it sends a message.")
                        .setPositiveButton("Remove") { _, _ ->
                            ChatRegistry.forget(this@MainActivity, chat.id)
                            refresh()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                    true
                }
            })
        }
    }

    private data class Outcome(val stamp: String, val color: Int, val ms: Long?)

    private fun classify(msg: String): Outcome {
        val ms = Regex("""(\d+) ?ms\b""").find(msg)?.groupValues?.get(1)?.toLongOrNull()
        return when {
            msg.contains("DRY RUN") -> Outcome("DRY RUN", pal.amber, ms)
            msg.contains("→ replied") -> Outcome("SENT", pal.green, ms)
            msg.startsWith("TEST OK") -> Outcome("TEST OK", pal.green, ms)
            msg.contains("FAILED") || msg.contains("NOT sent") || msg.contains("parse failed") -> Outcome("FAILED", pal.red, ms)
            msg.contains("chose not to reply") -> Outcome("NO REPLY", pal.muted, ms)
            msg.contains("not ticked") || msg.contains("skipped") || msg.contains("ignored") -> Outcome("SKIPPED", pal.muted, null)
            msg.contains(" ← ") -> Outcome("IN", pal.inbound, null)
            else -> Outcome("INFO", pal.muted, null)
        }
    }

    private fun rebuildLog() {
        logList.removeAllViews()
        val entries = LogStore.snapshot()
        if (entries.isEmpty()) {
            logList.addView(note("Nothing yet. Messages, replies and webhook tests show up here as they happen."))
            return
        }
        entries.forEachIndexed { i, raw ->
            val close = raw.indexOf("] ")
            val stamp = if (raw.startsWith("[") && close > 0) raw.substring(1, close) else ""
            val msg = if (close > 0) raw.substring(close + 2) else raw
            val time = stamp.substringAfter(' ', stamp).substringBefore('.')
            val out = classify(msg)

            if (i > 0) logList.addView(divider())
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                setPadding(0, dp(10), 0, dp(10))
            }
            row.addView(text(time, 13f, pal.muted).apply {
                fontFeatureSettings = "tnum"
                setPadding(0, dp(2), 0, 0)
            }, LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT))
            val stampBox = LinearLayout(this)
            stampBox.addView(text(out.stamp, 11f, out.color, Type.bold).apply {
                letterSpacing = 0.06f
                background = rounded(Color.TRANSPARENT, 4, out.color, 1.5f)
                setPadding(dp(6), dp(2), dp(6), dp(2))
            })
            row.addView(stampBox, LinearLayout.LayoutParams(dp(if (wide) 92 else 84), ViewGroup.LayoutParams.WRAP_CONTENT))
            val expanded = raw in expandedLog
            row.addView(text(msg, 14f, pal.ink).apply {
                maxLines = if (expanded) Int.MAX_VALUE else 3
                ellipsize = if (expanded) null else TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.1f)
                setTextIsSelectable(expanded)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (wide) {
                row.addView(space(16, 1))
                val bar = if (out.ms != null) LatencyBar(this, if (out.color == pal.red) pal.red else pal.heading, out.ms / 2000f)
                else View(this)
                if (out.ms != null) bar.contentDescription = "${out.ms} milliseconds"
                row.addView(bar, LinearLayout.LayoutParams(dp(96), dp(20)))
            }
            row.background = ripple(null, pressTint(), 4)
            row.setOnClickListener {
                if (!expandedLog.remove(raw)) expandedLog.add(raw)
                rebuildLog()
            }
            logList.addView(row)
        }
    }

    // ── Actions ─────────────────────────────────────────────────────────

    private fun setBridgeEnabled(on: Boolean) {
        if (on && BridgeConfig.webhookUrl(this).isBlank() && urlField.text.isBlank()) {
            say(bridgeNote, "Add the webhook URL under Connection first.", error = true)
            refresh()
            return
        }
        if (!saveSettings()) {
            refresh()
            return
        }
        BridgeConfig.setEnabled(this, on)
        if (on) KeepAliveService.start(this) else KeepAliveService.stop(this)
        LogStore.add("[${NotificationDumper.now()}] bridge turned ${if (on) "ON" else "OFF"}" +
            if (on && BridgeConfig.dryRun(this)) " (dry run)" else "")
        handler.postDelayed({ refresh() }, 300)
    }

    private fun setDryRun(on: Boolean) {
        if (on) {
            applyDryRun(true)
            return
        }
        val scope = if (BridgeConfig.allChats(this)) "every chat, including work groups" else "each ticked chat"
        AlertDialog.Builder(this)
            .setTitle("Post replies in Viber?")
            .setMessage("With dry run off, every reply your server returns is posted as you, in $scope. Check the server's rules first.")
            .setPositiveButton("Post replies") { _, _ -> applyDryRun(false) }
            .setNegativeButton("Keep dry run") { _, _ -> refresh() }
            .setOnCancelListener { refresh() }
            .show()
    }

    private fun applyDryRun(on: Boolean) {
        BridgeConfig.setDryRun(this, on)
        if (BridgeConfig.enabled(this)) KeepAliveService.start(this) // refreshes its notification text
        LogStore.add("[${NotificationDumper.now()}] dry run ${if (on) "ON: replies are only logged" else "OFF: replies are posted in Viber"}")
        refresh()
    }

    private fun setAllChats(on: Boolean) {
        if (!on) {
            applyAllChats(false)
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Send all chats?")
            .setMessage("Every chat, including work groups and chats that message you later, will be sent to your server. With dry run off, its reply is posted in each of them.")
            .setPositiveButton("All chats") { _, _ -> applyAllChats(true) }
            .setNegativeButton("Only ticked chats") { _, _ -> refresh() }
            .setOnCancelListener { refresh() }
            .show()
    }

    private fun applyAllChats(on: Boolean) {
        BridgeConfig.setAllChats(this, on)
        LogStore.add("[${NotificationDumper.now()}] ${if (on) "forwarding ALL chats" else "forwarding only ticked chats"}")
        refresh()
    }

    private fun testWebhook() {
        if (!saveSettings()) return
        if (BridgeConfig.webhookUrl(this).isBlank()) {
            say(connectionNote, "Add the webhook URL first.", error = true)
            return
        }
        say(connectionNote, "Testing… the result appears under Status and in Activity.")
        Bridge.testWebhook(this)
    }

    /** Returns false (and says why) when the URL isn't https. */
    private fun saveSettings(): Boolean {
        val url = urlField.text.toString().trim()
        if (url.isNotEmpty() && !url.startsWith("https://")) {
            urlField.requestFocus()
            say(connectionNote, "The webhook URL must start with https://", error = true)
            return false
        }
        BridgeConfig.saveConnection(this, url, secretField.text.toString(), selfNameField.text.toString())
        refresh()
        return true
    }

    private fun sendTestReply() {
        val target = LogStore.latestReplyTarget
        if (target == null) {
            say(advancedNote, "No chat to reply to yet. Have someone message this Viber account first.", error = true)
            return
        }
        val text = replyText.text.toString().ifBlank { "[bridge test]" }
        val delay = replyDelay.text.toString().toLongOrNull()?.coerceIn(0, 600) ?: 0L
        LogStore.add(
            "[${NotificationDumper.now()}] TEST REPLY QUEUED for ${NotificationDumper.q(target.conversation)} " +
                "in ${delay}s, text=${NotificationDumper.q(text)}",
        )
        val app = applicationContext
        handler.postDelayed({ ReplySender.send(app, target, text) }, delay * 1000)
    }

    private fun shareLog() {
        try {
            val file = LogStore.exportForShare(this)
            val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, "VibeRelay log")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(send, "Share log"))
        } catch (e: Exception) {
            say(activityNote, "Couldn't share the log: ${e.message}", error = true)
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle("Clear the activity log?")
            .setMessage("Deletes the log on screen and the log file on this device. This can't be undone.")
            .setPositiveButton("Clear log") { _, _ -> LogStore.clear() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private val appearanceLabels = arrayOf("Match system", "Light", "Dark")

    private fun chooseAppearance() {
        AlertDialog.Builder(this)
            .setTitle("Appearance")
            .setSingleChoiceItems(appearanceLabels, Prefs.appearance(this)) { dialog, which ->
                dialog.dismiss()
                if (which != Prefs.appearance(this)) {
                    Prefs.setAppearance(this, which)
                    recreate()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openAppInfo() =
        open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            say(bridgeNote, "This device has no screen for that setting. Open it from Android Settings instead.", error = true)
        }
    }

    private fun clock(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

    private fun shortTime(ms: Long): String = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ms))

    companion object {
        // Fixed ids so typed text survives rotation.
        private const val ID_URL = 0x5601
        private const val ID_SECRET = 0x5602
        private const val ID_SELF = 0x5603
        private const val ID_REPLY = 0x5604
        private const val ID_DELAY = 0x5605
    }
}
