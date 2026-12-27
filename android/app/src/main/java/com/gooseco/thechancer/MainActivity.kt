package com.gooseco.thechancer

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.GridLayout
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
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout

/**
 * The whole app: a menu, then one round of the game. Each phase of [Game] has
 * its own screen in activity_main.xml and [render] shows the right one.
 * The app is locked to portrait (pass-and-play on one phone).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var game: Game? = null

    /** The round before a trip to the menu, so the opener keeps rotating. */
    private var lastGame: Game? = null

    /** On the result screen: has the real Chancer been revealed yet? */
    private var revealed = false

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

    /** The name a player chose on the menu, or "Player N". */
    private fun name(player: Int): String =
        prefs.getString("name_$player", null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: getString(R.string.player_n, player)

    private val screens by lazy {
        with(binding) {
            listOf(setupScreen, revealScreen, discussScreen, voteScreen, tieScreen, resultScreen)
        }
    }

    private val backDuringGame = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = confirmQuit()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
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
            playAgainButton.setOnClickListener { newGame() }
            menuButton.setOnClickListener { toMenu() }
            seatsButton.setOnClickListener { editSeating() }
        }
        render()
    }

    // Menu

    private fun setUpMenu() = with(binding) {
        fewerButton.setOnClickListener { savedPlayers -= 1; showCount() }
        moreButton.setOnClickListener { savedPlayers += 1; showCount() }
        startButton.setOnClickListener { newGame() }
        seatingMenuButton.setOnClickListener { editSeating() }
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
        showNameFields(n)
    }

    /** One text field per player, saved as it is typed. Empty means "Player N". */
    private fun showNameFields(n: Int) = with(binding) {
        while (nameList.childCount > n) nameList.removeViewAt(nameList.childCount - 1)
        while (nameList.childCount < n) {
            val player = nameList.childCount + 1
            val field = layoutInflater.inflate(R.layout.name_field, nameList, false) as TextInputLayout
            field.hint = getString(R.string.player_n, player)
            val edit = field.editText!!
            edit.setText(prefs.getString("name_$player", ""))
            edit.doAfterTextChanged { prefs.edit().putString("name_$player", it?.toString()?.trim().orEmpty()).apply() }
            nameList.addView(field)
        }
        for (i in 0 until nameList.childCount) {
            val edit = (nameList.getChildAt(i) as TextInputLayout).editText!!
            edit.imeOptions = if (i == n - 1) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
        }
    }

    private fun newGame() {
        currentFocus?.let {
            it.clearFocus()
            getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(it.windowToken, 0)
        }
        val n = savedPlayers
        val seating = savedSeating
        // The discussion opener moves on one seat each round (random for the first).
        val starter = (game ?: lastGame)?.let { Game.nextStarter(it.firstSpeaker, seating) }
        game = Game(n, starter = starter, order = seating, hints = hintsOn)
        revealed = false
        render()
    }

    private fun toMenu() {
        lastGame = game ?: lastGame
        game = null
        render()
    }

    /** Drag players into their seats. Mid-round, turns already taken stay taken. */
    private fun editSeating() {
        val g = game
        val order = g?.order ?: savedSeating
        SeatingDialog.show(
            this,
            order,
            name = ::name,
            done = { p -> g?.hadTurn(p) == true },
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
                    // Keep the scroll view from stealing the hold if the finger drifts.
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    showCard(true)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    showCard(false)
                    if (event.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                    true
                }
                else -> true
            }
        }
        nextButton.setOnClickListener {
            game?.passOn()
            render()
        }
    }

    private fun showCard(show: Boolean) {
        val g = game ?: return
        with(binding) {
            if (show) {
                val card = g.cardFor(g.currentPlayer)
                val dark = ContextCompat.getColor(this@MainActivity, R.color.bg)
                when (card) {
                    is Card.Imposter -> {
                        revealCard.setBackgroundResource(R.drawable.card_chancer)
                        cardSmall.text = name(g.currentPlayer)
                        cardBig.text = getString(R.string.you_are_the_chancer)
                        cardDetail.text = card.hint?.let { getString(R.string.chancer_hint_n, it) }
                            ?: getString(R.string.chancer_hint)
                        listOf(cardSmall, cardBig, cardDetail).forEach { it.setTextColor(0xFFFFFFFF.toInt()) }
                    }
                    is Card.Topic -> {
                        revealCard.setBackgroundResource(R.drawable.card_topic)
                        cardSmall.text = getString(R.string.the_word_is)
                        cardBig.text = card.word
                        cardDetail.text = getString(R.string.category_n, card.category)
                        listOf(cardSmall, cardBig, cardDetail).forEach { it.setTextColor(dark) }
                    }
                }
                cardFace.visibility = View.VISIBLE
                cardCover.visibility = View.INVISIBLE
                if (!g.currentHasSeen) {
                    g.markSeen()
                    nextButton.isEnabled = true
                }
            } else {
                revealCard.setBackgroundResource(R.drawable.card_cover)
                cardFace.visibility = View.INVISIBLE
                cardCover.visibility = View.VISIBLE
            }
        }
    }

    // Screens

    private fun show(screen: View) {
        for (s in screens) s.visibility = if (s === screen) View.VISIBLE else View.GONE
        (screen as? android.widget.ScrollView)?.scrollTo(0, 0)
    }

    private fun render() {
        val g = game
        backDuringGame.isEnabled = g != null && g.phase != Game.Phase.RESULT
        binding.seatsButton.visibility = if (g != null) View.VISIBLE else View.GONE
        if (g == null) {
            show(binding.setupScreen)
            showCount()
            return
        }
        when {
            g.phase == Game.Phase.REVEAL -> renderReveal(g)
            g.phase == Game.Phase.DISCUSS -> {
                binding.discussBody.text = getString(R.string.discuss_body, name(g.firstSpeaker))
                show(binding.discussScreen)
            }
            g.runoffPending -> {
                val names = g.candidates.map { name(it) }
                val joined = names.dropLast(1).joinToString(", ") + " " + getString(R.string.and) + " " + names.last()
                binding.tieBody.text = getString(R.string.tie_body, joined)
                show(binding.tieScreen)
            }
            g.phase == Game.Phase.VOTE -> renderVote(g)
            g.phase == Game.Phase.RESULT -> renderResult(g)
        }
    }

    private fun renderReveal(g: Game) = with(binding) {
        revealPlayer.text = name(g.currentPlayer)
        showCard(false)
        nextButton.isEnabled = g.currentHasSeen
        val next = g.nextPlayer
        nextButton.text = if (next == null) {
            getString(R.string.everyone_ready)
        } else {
            getString(R.string.pass_to, name(next))
        }
        show(revealScreen)
    }

    private fun renderVote(g: Game) = with(binding) {
        val voter = g.currentPlayer
        voteTitle.text = getString(if (g.isRunoff) R.string.runoff_title else R.string.vote_title, name(voter))
        val next = g.nextPlayer
        voteBody.text = if (next == null) {
            getString(R.string.vote_body_last)
        } else {
            getString(R.string.vote_body, name(next))
        }
        undoButton.visibility = if (g.canUndoVote) View.VISIBLE else View.INVISIBLE

        voteGrid.removeAllViews()
        val gap = (6 * resources.displayMetrics.density).toInt()
        for (p in g.order) {
            val canPick = p in g.choicesFor(voter)
            if (g.isRunoff && p !in g.candidates) continue
            val button = layoutInflater.inflate(R.layout.player_button, voteGrid, false) as MaterialButton
            button.text = name(p)
            button.isEnabled = canPick
            button.alpha = if (canPick) 1f else 0.35f
            button.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                g.vote(p)
                render()
            }
            button.layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
            ).apply {
                width = 0
                setMargins(gap, gap, gap, gap)
            }
            voteGrid.addView(button)
        }
        show(voteScreen)
    }

    private fun renderResult(g: Game) = with(binding) {
        when (val outcome = g.outcome!!) {
            is Game.Outcome.Accused -> {
                resultTitle.text = getString(R.string.accused_title)
                accusedName.text = name(outcome.player)
                accusedVotes.text = resources.getQuantityString(R.plurals.votes_n, outcome.votes, outcome.votes)
                accusedVotes.visibility = View.VISIBLE
                accusedHint.text = getString(R.string.tap_to_reveal)
            }
            is Game.Outcome.NoAgreement -> {
                resultTitle.text = getString(R.string.no_agreement_title)
                accusedName.text = "?"
                accusedVotes.text = getString(R.string.no_agreement_body)
                accusedHint.text = getString(R.string.tap_to_reveal_chancer)
            }
        }
        accusedCard.setBackgroundResource(R.drawable.card_cover)
        accusedHint.visibility = View.VISIBLE
        accusedHint.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.accent))
        accusedHint.textSize = 16f
        accusedVotes.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
        verdict.visibility = View.GONE
        resultBody.visibility = View.GONE
        resultButtons.visibility = View.INVISIBLE
        revealed = false
        show(resultScreen)
    }

    private fun revealChancer() {
        val g = game ?: return
        if (revealed) return
        revealed = true
        val outcome = g.outcome!!
        val caught = outcome is Game.Outcome.Accused && outcome.isImposter
        with(binding) {
            accusedCard.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            accusedCard.setBackgroundResource(if (caught) R.drawable.card_caught else R.drawable.card_chancer)
            verdict.text = getString(
                when {
                    caught -> R.string.verdict_caught
                    outcome is Game.Outcome.Accused -> R.string.verdict_wrong
                    else -> R.string.verdict_escaped
                }
            )
            verdict.visibility = View.VISIBLE
            when (outcome) {
                is Game.Outcome.Accused -> {
                    accusedName.text = name(outcome.player)
                    accusedVotes.text = getString(if (caught) R.string.was_the_chancer else R.string.was_innocent)
                }
                is Game.Outcome.NoAgreement -> {
                    accusedName.text = name(g.imposter)
                    accusedVotes.text = getString(R.string.was_the_chancer)
                }
            }
            accusedVotes.setTextColor(0xFFFFFFFF.toInt())
            accusedVotes.visibility = View.VISIBLE
            accusedHint.text = getString(if (caught) R.string.group_wins else R.string.chancer_wins, name(g.imposter))
            accusedHint.setTextColor(0xFFFFFFFF.toInt())
            accusedHint.textSize = 20f
            resultBody.text = getString(R.string.secret_was, g.word, g.category)
            resultBody.visibility = View.VISIBLE
            resultButtons.visibility = View.VISIBLE

            accusedCard.scaleX = 0.85f
            accusedCard.scaleY = 0.85f
            accusedCard.animate().scaleX(1f).scaleY(1f).setDuration(350)
                .setInterpolator(android.view.animation.OvershootInterpolator(2.5f)).start()
        }
    }
}
