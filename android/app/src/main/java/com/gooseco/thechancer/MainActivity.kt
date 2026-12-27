package com.gooseco.thechancer

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.gooseco.thechancer.databinding.ActivityMainBinding
import com.gooseco.thechancer.game.Card
import com.gooseco.thechancer.game.Game
import com.gooseco.thechancer.game.Topic
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.random.Random

/**
 * The whole app: a menu, then rounds of the game. Each phase of [Game] has
 * its own screen in activity_main.xml and [render] shows the right one.
 * Locked to portrait (pass-and-play on one phone).
 *
 * Names: each player can type their name on their own reveal turn (it
 * defaults to "Player N"). Names last while the group keeps playing and are
 * cleared when a new game starts from the menu.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var game: Game? = null

    /** The round before a trip to the menu, so the opener keeps rotating. */
    private var lastGame: Game? = null

    /** On the result screen: has the real Chancer been revealed yet? */
    private var revealed = false

    /** Names typed on the reveal screen, by player number. */
    private val names = HashMap<Int, String>()

    /** True while [renderReveal] fills the name field, so it isn't saved back. */
    private var fillingName = false

    private var shown: View? = null

    private val prefs by lazy { getSharedPreferences("the_chancer", MODE_PRIVATE) }
    private var savedPlayers: Int
        get() = prefs.getInt("players", 4).coerceIn(Game.MIN_PLAYERS, Game.MAX_PLAYERS)
        set(value) = prefs.edit().putInt("players", value).apply()

    /** Where everyone sits, first seat first (player numbers), fitted to the player count. */
    private var savedSeating: List<Int>
        get() = Game.fitSeating(
            prefs.getString("order", "").orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() },
            savedPlayers,
        )
        set(value) = prefs.edit().putString("order", value.joinToString(",")).apply()

    private var hintsOn: Boolean
        get() = prefs.getBoolean("hints", false)
        set(value) = prefs.edit().putBoolean("hints", value).apply()

    private var tableView: Boolean
        get() = prefs.getBoolean("seating_table", true)
        set(value) = prefs.edit().putBoolean("seating_table", value).apply()

    private fun hasName(player: Int) = !names[player].isNullOrBlank()

    /** The player's name, or "Player N". */
    private fun name(player: Int): String =
        names[player]?.trim()?.takeIf { it.isNotEmpty() } ?: getString(R.string.player_n, player)

    private fun chipName(player: Int): String? = if (hasName(player)) name(player) else null

    private val screens by lazy {
        with(binding) {
            listOf(setupScreen, revealScreen, discussScreen, voteScreen, tieScreen, resultScreen)
        }
    }

    private val backDuringGame = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = confirmQuit()
    }

    private val dp get() = resources.displayMetrics.density

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this, backDuringGame)

        setUpMenu()
        setUpReveal()
        with(binding) {
            startVotingButton.setOnClickListener { game?.startVoting(); render() }
            undoButton.setOnClickListener { if (game?.undoVote() == true) render() }
            voteAgainButton.setOnClickListener { game?.startRunoff(); render() }
            accusedCard.setOnClickListener { revealChancer() }
            playAgainButton.setOnClickListener { newGame(fromMenu = false) }
            menuButton.setOnClickListener { toMenu() }
            seatsButton.setOnClickListener { editSeating() }
        }
        render()
        if (BuildConfig.DEBUG) intent.getStringExtra("demo")?.let { Demo.show(this, it) }
    }

    // Menu

    private fun setUpMenu() = with(binding) {
        fewerButton.setOnClickListener { savedPlayers -= 1; showCount() }
        moreButton.setOnClickListener { savedPlayers += 1; showCount() }
        startButton.setOnClickListener { newGame(fromMenu = true) }
        seatingRow.setOnClickListener { editSeating() }
        hintsSwitch.isChecked = hintsOn
        hintsSwitch.setOnCheckedChangeListener { _, on -> hintsOn = on }
        hintsRow.setOnClickListener { hintsSwitch.toggle() }
        howToButton.setOnClickListener {
            MaterialAlertDialogBuilder(this@MainActivity)
                .setTitle(R.string.how_to_play_title)
                .setMessage(R.string.how_to_play)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
        showCount()
    }

    private fun showCount() = with(binding) {
        val n = savedPlayers
        playerCount.text = n.toString()
        fewerButton.isEnabled = n > Game.MIN_PLAYERS
        moreButton.isEnabled = n < Game.MAX_PLAYERS
        fewerButton.alpha = if (fewerButton.isEnabled) 1f else 0.35f
        moreButton.alpha = if (moreButton.isEnabled) 1f else 0.35f
    }

    internal fun newGame(fromMenu: Boolean, random: Random = Random.Default, topic: Topic? = null) {
        hideKeyboard()
        if (fromMenu) names.clear()
        val n = savedPlayers
        // Play again: the phone starts one seat on (the reveal and the vote
        // both go round from there). From the menu: the seating as saved.
        val seating = if (fromMenu) savedSeating else Game.nextRound(savedSeating)
        savedSeating = seating
        game = if (topic != null) {
            Game(n, random, topic, order = seating, hints = hintsOn)
        } else {
            Game(n, random, order = seating, hints = hintsOn)
        }
        revealed = false
        render()
    }

    private fun toMenu() {
        hideKeyboard()
        lastGame = game ?: lastGame
        game = null
        render()
    }

    private fun hideKeyboard() {
        currentFocus?.let {
            it.clearFocus()
            getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(it.windowToken, 0)
        }
    }

    /** Drag players into their seats. Mid-round, turns already taken stay taken. */
    private fun editSeating() {
        hideKeyboard()
        val g = game
        SeatingDialog.show(
            this,
            g?.order ?: savedSeating,
            tableMode = tableView,
            name = ::name,
            hasName = ::hasName,
            done = { p -> g?.hadTurn(p) == true },
            onMode = { tableView = it },
        ) { newOrder ->
            savedSeating = newOrder
            g?.reorder(newOrder)
            render()
        }
    }

    private fun confirmQuit() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.quit_title)
            .setMessage(R.string.quit_body)
            .setPositiveButton(R.string.quit_yes) { _, _ -> toMenu() }
            .setNegativeButton(R.string.quit_no, null)
            .show()
    }

    // Hold to reveal

    @SuppressLint("ClickableViewAccessibility")
    private fun setUpReveal() = with(binding) {
        revealCard.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    hideKeyboard()
                    // Keep the scroll view from stealing the hold if the finger drifts.
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                    showCard(true)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
                    showCard(false)
                    if (event.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                    true
                }
                else -> true
            }
        }
        nextButton.setOnClickListener {
            hideKeyboard()
            game?.passOn()
            render()
        }
        revealName.doAfterTextChanged { text ->
            val g = game ?: return@doAfterTextChanged
            if (fillingName || g.phase != Game.Phase.REVEAL) return@doAfterTextChanged
            val player = g.currentPlayer
            names[player] = text?.toString()?.trim().orEmpty()
            Chips.style(revealChip, player, chipName(player))
        }
        revealName.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) hideKeyboard()
            false
        }
    }

    internal fun showCard(show: Boolean) {
        val g = game ?: return
        with(binding) {
            if (show) {
                // Both faces are the same dim felt, so nobody across the table
                // sees a flash of colour. Only the pips, icon and words differ.
                when (val card = g.cardFor(g.currentPlayer)) {
                    is Card.Imposter -> {
                        setPips(facePipTop, facePipBottom, "♦\uFE0E", R.color.pip_red)
                        cardIcon.visibility = View.VISIBLE
                        cardSmall.text = getString(R.string.your_role)
                        cardSmall.setTextColor(color(R.color.pip_red))
                        cardBig.text = getString(R.string.you_are_the_chancer)
                        cardBig.textSize = 38f
                        cardDetail.text = card.hint?.let { getString(R.string.chancer_hint_n, it) }
                            ?: getString(R.string.chancer_hint)
                        cardDetail.background = null
                        cardDetail.setTextColor(color(R.color.ivory_dim))
                    }
                    is Card.Topic -> {
                        setPips(facePipTop, facePipBottom, "♠\uFE0E", R.color.brass)
                        cardIcon.visibility = View.GONE
                        cardSmall.text = getString(R.string.the_word_is)
                        cardSmall.setTextColor(color(R.color.brass))
                        cardBig.text = card.word
                        cardBig.textSize = if (card.word.length > 14) 34f else 44f
                        cardDetail.text = card.category
                        cardDetail.setBackgroundResource(R.drawable.chip_pill)
                        cardDetail.setTextColor(color(R.color.ivory))
                    }
                }
                cardFace.visibility = View.VISIBLE
                cardCover.visibility = View.INVISIBLE
                revealUnder.text = getString(R.string.reveal_under_release)
                if (!g.currentHasSeen) {
                    g.markSeen()
                    nextButton.isEnabled = true
                }
            } else {
                cardFace.visibility = View.INVISIBLE
                cardCover.visibility = View.VISIBLE
                revealUnder.text = getString(R.string.reveal_under_hold)
            }
        }
    }

    private fun setPips(top: TextView, bottom: TextView, pip: String, colorRes: Int) {
        for (t in listOf(top, bottom)) {
            t.text = pip
            t.setTextColor(color(colorRes))
        }
    }

    private fun color(res: Int) = ContextCompat.getColor(this, res)

    // Screens

    private fun show(screen: View) {
        for (s in screens) if (s !== screen) s.visibility = View.GONE
        if (shown !== screen) {
            screen.alpha = 0f
            screen.translationY = 18 * dp
            screen.visibility = View.VISIBLE
            screen.animate().alpha(1f).translationY(0f).setDuration(220).start()
            ((screen as ViewGroup).getChildAt(0) as? ScrollView)?.scrollTo(0, 0)
        }
        shown = screen
    }

    internal fun render() {
        val g = game
        backDuringGame.isEnabled = g != null && g.phase != Game.Phase.RESULT
        binding.topBar.visibility = if (g != null) View.VISIBLE else View.GONE
        if (g == null) {
            show(binding.setupScreen)
            showCount()
            return
        }
        renderProgress(g)
        when {
            g.phase == Game.Phase.REVEAL -> renderReveal(g)
            g.phase == Game.Phase.DISCUSS -> renderDiscuss(g)
            g.runoffPending -> renderTie(g)
            g.phase == Game.Phase.VOTE -> renderVote(g)
            g.phase == Game.Phase.RESULT -> renderResult(g)
        }
    }

    /** Dots for the reveal (one per player, the current one long), "Vote n of m" while voting. */
    private fun renderProgress(g: Game) = with(binding) {
        progressDots.removeAllViews()
        progressText.text = ""
        val turnIndex = g.order.count { g.hadTurn(it) }
        when {
            g.phase == Game.Phase.REVEAL && g.playerCount <= 10 -> {
                for (i in 0 until g.playerCount) {
                    val dot = View(this@MainActivity)
                    val current = i == turnIndex
                    val w = ((if (current) 22 else 8) * dp).toInt()
                    dot.layoutParams = LinearLayout.LayoutParams(w, (8 * dp).toInt()).apply {
                        marginEnd = (6 * dp).toInt()
                    }
                    dot.background = GradientDrawable().apply {
                        cornerRadius = 4 * dp
                        setColor(
                            when {
                                current -> color(R.color.brass)
                                i < turnIndex -> 0x80D4B06A.toInt()
                                else -> 0x2EF1E9D6
                            }
                        )
                    }
                    progressDots.addView(dot)
                }
            }
            g.phase == Game.Phase.REVEAL ->
                progressText.text = getString(R.string.progress_card, turnIndex + 1, g.playerCount)
            g.phase == Game.Phase.VOTE && !g.runoffPending ->
                progressText.text = getString(R.string.progress_vote, turnIndex + 1, g.playerCount)
        }
    }

    private fun renderReveal(g: Game) = with(binding) {
        val player = g.currentPlayer
        Chips.style(revealChip, player, chipName(player))
        fillingName = true
        revealName.setText(names[player].orEmpty())
        revealName.hint = getString(R.string.player_n, player)
        fillingName = false
        showCard(false)
        nextButton.isEnabled = g.currentHasSeen
        val next = g.nextPlayer
        nextButton.text = if (next == null) getString(R.string.everyone_ready) else getString(R.string.pass_to, name(next))
        show(revealScreen)
    }

    private fun renderDiscuss(g: Game) = with(binding) {
        val p = g.firstSpeaker
        Chips.style(discussChip, p, chipName(p))
        discussTitle.text = getString(R.string.discuss_title, name(p))
        show(discussScreen)
    }

    private fun renderTie(g: Game) = with(binding) {
        tieChips.removeAllViews()
        for (p in g.candidates) tieChips.addView(chipWithName(p, 64))
        show(tieScreen)
    }

    /** A chip with the name underneath, for the tie screen. */
    private fun chipWithName(player: Int, sizeDp: Int): View {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = (10 * dp).toInt()
                marginEnd = (10 * dp).toInt()
            }
        }
        val chip = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams((sizeDp * dp).toInt(), (sizeDp * dp).toInt())
            gravity = Gravity.CENTER
            textSize = sizeDp * 0.4f
            setTypeface(typeface, Typeface.BOLD)
        }
        Chips.style(chip, player, chipName(player))
        val label = TextView(this).apply {
            text = name(player)
            setTextColor(color(R.color.ivory))
            textSize = 15f
            setPadding(0, (6 * dp).toInt(), 0, 0)
        }
        column.addView(chip)
        column.addView(label)
        return column
    }

    private fun renderVote(g: Game) = with(binding) {
        val voter = g.currentPlayer
        voteTitle.text = getString(if (g.isRunoff) R.string.runoff_title else R.string.vote_title, name(voter))
        val next = g.nextPlayer
        voteBody.text = if (next == null) getString(R.string.vote_body_last) else getString(R.string.vote_body, name(next))
        undoButton.visibility = if (g.canUndoVote) View.VISIBLE else View.INVISIBLE

        voteGrid.removeAllViews()
        val gap = (6 * dp).toInt()
        for (p in g.order) {
            if (g.isRunoff && p !in g.candidates) continue
            val canPick = p in g.choicesFor(voter)
            val tile = layoutInflater.inflate(R.layout.vote_tile, voteGrid, false)
            Chips.style(tile.findViewById(R.id.tileChip), p, chipName(p))
            tile.findViewById<TextView>(R.id.tileName).text = name(p)
            tile.isEnabled = canPick
            tile.alpha = if (canPick) 1f else 0.35f
            tile.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                // A moment of feedback before the next voter's screen.
                it.setBackgroundResource(R.drawable.panel_selected)
                for (i in 0 until voteGrid.childCount) voteGrid.getChildAt(i).isClickable = false
                it.postDelayed({
                    if (game === g && g.phase == Game.Phase.VOTE && !g.runoffPending) {
                        g.vote(p)
                        render()
                    }
                }, 160)
            }
            tile.layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
            ).apply {
                width = 0
                setMargins(gap, gap, gap, gap)
            }
            voteGrid.addView(tile)
        }
        // Same screen, new voter: a soft fade so the change is noticed.
        if (shown === voteScreen) {
            voteScreen.alpha = 0.4f
            voteScreen.animate().alpha(1f).setDuration(180).start()
        }
        show(voteScreen)
    }

    private fun renderResult(g: Game) = with(binding) {
        accusedCard.setBackgroundResource(R.drawable.card_face)
        setPips(resultPipTop, resultPipBottom, "?", R.color.brass)
        when (val outcome = g.outcome!!) {
            is Game.Outcome.Accused -> {
                resultTitle.text = getString(R.string.accused_title)
                accusedChip.visibility = View.VISIBLE
                Chips.style(accusedChip, outcome.player, chipName(outcome.player))
                accusedName.text = name(outcome.player)
                accusedVotes.text = resources.getQuantityString(R.plurals.votes_n, outcome.votes, outcome.votes)
                accusedHint.text = getString(R.string.tap_to_reveal)
            }
            is Game.Outcome.NoAgreement -> {
                resultTitle.text = getString(R.string.no_agreement_title)
                accusedChip.visibility = View.GONE
                accusedName.text = "?"
                accusedVotes.text = getString(R.string.no_agreement_body)
                accusedHint.text = getString(R.string.tap_to_reveal_chancer)
            }
        }
        accusedVotes.setTextColor(color(R.color.ivory_dim))
        accusedHint.setTextColor(color(R.color.brass))
        accusedHint.textSize = 15f
        verdict.visibility = View.GONE
        innocentRow.visibility = View.GONE
        chancerLabel.visibility = View.GONE
        accusedChip.layoutParams = accusedChip.layoutParams.apply {
            width = (72 * dp).toInt(); height = (72 * dp).toInt()
        }
        accusedChip.textSize = 28f
        accusedName.textSize = 34f
        accusedVotes.visibility = View.VISIBLE
        renderOtherVotes(g)
        resultBody.visibility = View.GONE
        resultButtons.visibility = View.INVISIBLE
        revealed = false
        show(resultScreen)
    }

    /** Everyone else who got votes, most first: a small extra under the card. */
    private fun renderOtherVotes(g: Game) = with(binding) {
        val accused = (g.outcome as? Game.Outcome.Accused)?.player
        val others = g.tally.filterKeys { it != accused }.entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { g.order.indexOf(it.key) })
        otherVotesList.removeAllViews()
        for ((player, votes) in others) {
            val row = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (4 * dp).toInt(), 0, (4 * dp).toInt())
            }
            val chip = TextView(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams((22 * dp).toInt(), (22 * dp).toInt()).apply {
                    marginEnd = (10 * dp).toInt()
                }
                gravity = Gravity.CENTER
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
            }
            Chips.style(chip, player, chipName(player))
            val label = TextView(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = name(player)
                setTextColor(color(R.color.ivory_dim))
                textSize = 14f
            }
            val count = TextView(this@MainActivity).apply {
                text = resources.getQuantityString(R.plurals.votes_n, votes, votes)
                setTextColor(color(R.color.muted))
                textSize = 13f
                setPadding((16 * dp).toInt(), 0, 0, 0)
            }
            row.addView(chip); row.addView(label); row.addView(count)
            otherVotesList.addView(row)
        }
        otherVotes.visibility = if (others.isEmpty()) View.GONE else View.VISIBLE
    }

    internal fun revealChancer() {
        val g = game ?: return
        if (revealed) return
        revealed = true
        val outcome = g.outcome!!
        val caught = outcome is Game.Outcome.Accused && outcome.isImposter
        with(binding) {
            accusedCard.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            accusedCard.setBackgroundResource(if (caught) R.drawable.card_caught else R.drawable.card_wrong)
            setPips(resultPipTop, resultPipBottom, if (caught) "♠\uFE0E" else "♦\uFE0E", if (caught) R.color.caught else R.color.pip_red)
            verdict.text = getString(
                when {
                    caught -> R.string.verdict_caught
                    outcome is Game.Outcome.Accused -> R.string.verdict_wrong
                    else -> R.string.verdict_escaped
                }
            )
            verdict.setTextColor(color(if (caught) R.color.caught else R.color.pip_red))
            verdict.visibility = View.VISIBLE
            // The real Chancer is the headline: label, big chip, big name.
            val chancer = g.imposter
            chancerLabel.setTextColor(color(if (caught) R.color.caught else R.color.pip_red))
            chancerLabel.visibility = View.VISIBLE
            if (outcome is Game.Outcome.Accused && !caught) {
                Chips.style(innocentChip, outcome.player, chipName(outcome.player))
                innocentText.text = getString(R.string.innocent_n, name(outcome.player))
                innocentRow.visibility = View.VISIBLE
            }
            accusedChip.visibility = View.VISIBLE
            accusedChip.layoutParams = accusedChip.layoutParams.apply {
                width = (96 * dp).toInt(); height = (96 * dp).toInt()
            }
            accusedChip.textSize = 40f
            Chips.style(accusedChip, chancer, chipName(chancer))
            accusedName.text = name(chancer)
            accusedName.textSize = 46f
            accusedVotes.text = if (outcome is Game.Outcome.Accused && caught) {
                getString(R.string.found_with, resources.getQuantityString(R.plurals.votes_n, outcome.votes, outcome.votes))
            } else ""
            accusedVotes.visibility = if (accusedVotes.text.isEmpty()) View.GONE else View.VISIBLE
            accusedVotes.setTextColor(color(R.color.ivory_dim))
            accusedHint.text = getString(if (caught) R.string.group_wins_short else R.string.chancer_wins_short)
            accusedHint.setTextColor(color(R.color.ivory))
            accusedHint.textSize = 18f
            resultBody.text = getString(R.string.secret_was, g.word, g.category)
            resultBody.visibility = View.VISIBLE
            resultButtons.alpha = 0f
            resultButtons.visibility = View.VISIBLE
            resultButtons.animate().alpha(1f).setStartDelay(250).setDuration(250).start()

            accusedCard.rotationY = 90f
            accusedCard.animate().rotationY(0f).setDuration(320)
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }

    // For the debug-only demo scenes (Demo.kt), used by the screenshot check.
    internal val currentGame: Game? get() = game
    internal fun setName(player: Int, value: String) { names[player] = value }
    internal fun setPlayers(n: Int) { savedPlayers = n; showCount() }
    internal fun resetSeating() { savedSeating = (1..savedPlayers).toList() }
    internal fun openSeating(table: Boolean) { tableView = table; editSeating() }
    internal fun setHints(on: Boolean) { hintsOn = on; binding.hintsSwitch.isChecked = on }
}
