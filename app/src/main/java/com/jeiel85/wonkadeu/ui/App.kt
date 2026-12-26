package com.jeiel85.wonkadeu.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.jeiel85.wonkadeu.core.Game
import com.jeiel85.wonkadeu.core.LEVELS
import com.jeiel85.wonkadeu.core.Record
import com.jeiel85.wonkadeu.shop.Ads
import com.jeiel85.wonkadeu.shop.Shop

/** The screens of the game: the studio's mark, the title with the three who can be played against, and the table. */
enum class Screen { Logo, Title, Play }

/** A little shake in the hand: a tick (a card is laid or taken), a good one (a game won), a bad one (an attack on me). */
enum class Shake { Tick, Good, Bad }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Good -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    Shake.Bad -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
})

/** Games won and lost against one of the three, as a screen shows them (the record itself is not something Compose watches). */
data class Score(val won: Int, val lost: Int) { val any get() = won + lost > 0 }

/** What the player set: sound, and the shakes in the hand. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
}

/**
 * The whole game: which screen is up, and what goes from one to the next. Opened, it shows the studio's mark, then the title, where one of the three is asked to play; from the title also how to play, the settings and the credits;
 * from the table back to the title (the game is written down as it lies, and can be gone on with from there, also another day).
 * `first` is the screen to begin on. `page` is for drawing the title with a page open ("how", "settings", "credits"). `bars` is told whether the marks of the system's bars lie on something dark.
 * `tell`, if given, is told which screen is up: "screen title -", "screen title settings", "screen play -".
 */
@Composable
fun App(game: Game, record: Record, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, save: () -> Unit, buy: () -> Unit, version: String, awake: Boolean = true, first: Screen = Screen.Logo,
        page: String = "", frozen: Boolean = false, bars: (Boolean) -> Unit = {}, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    // (Counted up when the record is wiped: it is not something Compose watches.)
    var wiped by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }

    LaunchedEffect(screen) { bars(screen != Screen.Play) }
    if (tell != null) LaunchedEffect(screen, open) { tell("screen ${screen.name.lowercase()} ${if (screen == Screen.Title && open != "") open else "-"}") }

    // From the title to the table one looks down, and up again.
    AnimatedContent(screen, Modifier.fillMaxSize(), transitionSpec = {
        if (targetState == Screen.Play) slideInVertically(tween(420)) { it } togetherWith slideOutVertically(tween(420)) { -it }
        else if (initialState == Screen.Play) slideInVertically(tween(420)) { -it } togetherWith slideOutVertically(tween(420)) { it }
        else fadeIn(tween(320)) togetherWith fadeOut(tween(220))
    }, label = "screen") { s ->
        when (s) {
            Screen.Logo -> Logo({ screen = Screen.Title }, frozen)
            Screen.Title -> Box(Modifier.fillMaxSize()) {
                val scores = remember(wiped) { List(LEVELS) { Score(record.won[it], record.lost[it]) } }
                // (Under an open page the title is not there for a screen reader: only the page is read and touched.)
                Box(if (open != "") Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
                    Title(
                        scores, record.level, game.under, sound, ads, frozen,
                        start = { level -> if (record.level != level || game.under || game.over) { record.level = level; game.again() }; save(); screen = Screen.Play }, resume = { screen = Screen.Play }, show = { open = it },
                    )
                }
                // (The page that is going away is still drawn while it goes.)
                var last by remember { mutableStateOf(open) }
                if (open != "") last = open
                BackHandler(open != "") { open = "" }
                AnimatedVisibility(open != "", enter = slideInHorizontally(tween(300)) { it }, exit = slideOutHorizontally(tween(240)) { it }) {
                    when (last) {
                        "how" -> How { open = "" }
                        "settings" -> Settings(taste, shop, scores, version, buy, wipe = { record.wipe(); save(); wiped++ }) { open = "" }
                        else -> Credits(version) { open = "" }
                    }
                }
            }
            Screen.Play -> Table(game, record, sound, taste.sound, setSound = { taste.sound(!taste.sound) }, save = save, awake = awake, ads = ads, feel = feel, leave = { screen = Screen.Title }, tell = tell)
        }
    }
}
