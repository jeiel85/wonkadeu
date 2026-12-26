package com.jeiel85.wonkadeu.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.jeiel85.wonkadeu.core.Breaks
import com.jeiel85.wonkadeu.core.Game
import com.jeiel85.wonkadeu.core.Record
import com.jeiel85.wonkadeu.shop.NoAds
import com.jeiel85.wonkadeu.shop.PlayAds
import com.jeiel85.wonkadeu.shop.PlayShop

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var game: Game
    private lateinit var record: Record
    private lateinit var shop: PlayShop
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    /** Whether the table is in front: the one across the table waits while it is not. */
    private var awake by mutableStateOf(false)
    private var asked = false
    /** In a build that can be debugged, what happens is also written to the log (tag "wonkadeu"), for tools/play.py. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("wonkadeu", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        game = Game(kept.getString("game", "").orEmpty()); record = Record(kept.getString("record", "").orEmpty())
        // (A game just dealt is written down at once, so that it is the same game if the app is closed before the first card.)
        save()
        shop = PlayShop(this, kept, tell)
        bars(true)
        // (A debug build can be started on the table for tools/play.py: --ez play true; and without ads, so that none comes between its touches: --ez ads false;
        // or with a full-screen ad due after the very first game, to see one: --ez eager true.)
        val play = tell != null && intent.getBooleanExtra("play", false)
        val ads = if (tell != null && !intent.getBooleanExtra("ads", true)) NoAds else PlayAds(this, { shop.free }, if (tell != null && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell)
        val taste = Taste(kept.getBoolean("sound", true), kept.getBoolean("feel", true)) { name, on -> kept.edit { putBoolean(name, on) } }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            sound.on = taste.sound
            MaterialTheme(lightColorScheme(primary = TEAL, onPrimary = CARD, surface = PANEL, onSurface = INK)) {
                App(game, record, sound, taste, shop, ads, save = ::save, buy = { shop.buy(this) }, version = version, awake = awake, first = if (play) Screen.Play else Screen.Logo, bars = ::bars, tell = tell)
            }
        }
    }
    /** The marks of the system's bars: light ones over the dark wall of the title, dark ones over the table. */
    private fun bars(dark: Boolean) = (if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) }
    /** The game is written down after every move, cards and all, and the record with it. */
    private fun save() = kept.edit { putString("game", game.log); putString("record", record.log) }
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); awake = true; if (asked) shop.ask(); asked = true }
    override fun onPause() { awake = false; save(); super.onPause() }
    override fun onDestroy() { shop.close(); sound.release(); super.onDestroy() }
}
