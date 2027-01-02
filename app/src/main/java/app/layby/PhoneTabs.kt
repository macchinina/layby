package app.layby

import android.app.Activity
import android.content.Intent
import android.widget.LinearLayout
import app.layby.core.Family
import app.layby.core.History
import app.layby.core.Migrate5

/**
 * 5.0's phone tabs next to Home (the launchpad) and Settings: Explore (everything Layby has, by Watch / Listen /
 * Play / Relax) and Library (your favourites and what you played). Every row opens a screen that already exists.
 */
class PhoneTabs(private val a: Activity, private val u: PhoneUi, private val rerender: () -> Unit) {

    private class Entry(val section: String, val title: String, val sub: String, val icon: Int, val open: () -> Unit)

    private fun go(cls: Class<*>) = a.startActivity(Intent(a, cls))

    fun explore(list: LinearLayout) {
        list.removeAllViews()
        // Premium: a slim banner that stays until it's on (Settings › Layby Premium has the details).
        if (!Premium.unlocked(a)) {
            val pc = u.card()
            u.addRow(pc, u.row(u.icon(res = R.drawable.ms_rocket, bg = PhoneUi.GREEN), tr("Layby Premium"), Premium.cardLine(a) + " · " + Premium.shortOffer(a),
                { a.startActivity(android.content.Intent(a, PremiumActivity::class.java)) },
                u.pill(tr("Get it"), PhoneUi.GREEN, filled = true) { a.startActivity(android.content.Intent(a, PremiumActivity::class.java)) }))
            list.addView(pc, u.lp(8))
        }
        // 6.2: how Layby looks and works on the car (moved here from Settings).
        val yc = u.card()
        u.addRow(yc, u.row(u.icon(res = R.drawable.ms_rocket, bg = PhoneUi.ACCENT), tr("Your car"),
            tr("While driving, the car screen, sections and tiles, night mode and sounds"),
            { go(CarSetupActivity::class.java) }, u.chevron()))
        list.addView(yc, u.lp(8))
        // Someone who used 4.x: one card saying what's new, until they close it.
        if (Prefs.sp(a).getBoolean(Migrate5.WHATS_NEW, false)) {
            val card = u.card()
            u.addRow(card, u.row(u.icon(res = R.drawable.ms_update, bg = 0xFF1E6B3A.toInt()), tr("What's new in Layby 5"),
                tr("Watch, Listen, Play and Relax on the car's home, the radio in Android Auto's media list, a sleep timer and a history of what you played."),
                null, u.pill(tr("Got it"), PhoneUi.BLUE) { Prefs.sp(a).edit().putBoolean(Migrate5.WHATS_NEW, false).apply(); rerender() }))
            list.addView(card, u.lp(8))
        }
        val c = a
        val all = listOf(
            // Watch, in two parts: Live TV from the user's own IPTV playlists, then streaming services and videos.
            Family.WATCH to listOf(
                Entry("b:tv", tr("Live TV"), tr("Channels, the guide, favourites and recordings"), R.drawable.ic_tv) { go(app.layby.tv.PhoneLiveTvActivity::class.java) },
                Entry("b:vod", tr("Films & series"), tr("From your IPTV playlists: genres, ratings, watch later"), R.drawable.ms_movie) {
                    a.startActivity(android.content.Intent(a, app.layby.tv.PhoneLiveTvActivity::class.java).putExtra("page", "vod"))
                },
                Entry("b:tv", tr("IPTV playlists"), tr("Your M3U or Xtream playlists, backup order, expiry, folders"), R.drawable.ms_folder) { go(app.layby.tv.PhoneTvActivity::class.java) },
            ),
            Family.WATCH to listOf(
                Entry("x:streaming", tr("Streaming services"), tr("Sign in once, send a service to the car"), R.drawable.ms_video) { go(StreamingActivity::class.java) },
                Entry("x:streaming", tr("Find a film or series"), tr("Where it's streaming in your country"), R.drawable.ms_web) { go(FindActivity::class.java) },
                Entry("x:freetv", tr("Free TV"), tr("Free live channels from broadcasters in your country"), R.drawable.ic_tv) { go(FreeTvActivity::class.java) },
                Entry("b:media", tr("My media"), tr("Plex, Jellyfin, Emby and Kodi"), R.drawable.ms_folder) { go(MediaServersActivity::class.java) },
                Entry("b:videos", tr("Phone videos"), tr("The videos saved on this phone, on the car"), R.drawable.ms_video) {
                    go(PhoneVideosActivity::class.java)
                },
            ),
            Family.LISTEN to listOf(
                Entry("b:radio", tr("Radio"), tr("Internet radio stations from around the world"), R.drawable.ms_radio) { go(RadioActivity::class.java) },
                Entry("b:podcasts", tr("Podcasts"), tr("Search, follow and pick up where you left off"), R.drawable.ms_mic) { go(PodcastsActivity::class.java) },
                Entry("b:music", tr("My music"), tr("Songs from folders you pick on this phone"), R.drawable.ms_music) { go(MusicActivity::class.java) },
            ),
            Family.PLAY to listOf(
                Entry("b:games", tr("Games"), tr("Your phone is the controller"), R.drawable.ms_games) { go(ControllerActivity::class.java) },
                Entry("b:retro", tr("Retro console"), tr("Your own NES, Game Boy and GBA games"), R.drawable.ms_retro) { go(RetroLibraryActivity::class.java) },
            ),
            Family.RELAX to listOf(
                Entry("b:spaceship", tr("Cockpit"), tr("Painted dashboards with live gauges"), R.drawable.ms_rocket) { go(CockpitPickerActivity::class.java) },
                Entry("b:pause", tr("Break"), tr("A break timer, ambience and your photos; charging in EV mode"), R.drawable.ms_timer) { go(PauseActivity::class.java) },
                Entry("b:pause", tr("Fuel prices"), tr("The cheapest stations near you, in Italy, France and Spain"), R.drawable.ms_local_gas) { go(FuelActivity::class.java) },
                Entry("b:saver", tr("Screensaver"), tr("Aerial videos while you wait"), R.drawable.ms_landscape) { go(ScreensaverSettingsActivity::class.java) },
            ),
            Family.HOME to listOf(
                Entry("x:phone", tr("Phone apps and screen"), tr("Your phone's apps on the car"), R.drawable.ms_apps) { go(PhoneAppsActivity::class.java) },
                Entry("x:sport", tr("Sport"), tr("Your teams' next games"), R.drawable.ms_stadium) { go(TeamsActivity::class.java) },
            ),
        )
        val names = mapOf(Family.WATCH to tr("Watch"), Family.LISTEN to tr("Listen"), Family.PLAY to tr("Play"), Family.RELAX to tr("Relax"), Family.HOME to tr("More"))
        all.forEach { (f, entries) ->
            val on = entries.filter { Tiles.on(c, it.section) && (it.title != tr("Fuel prices") || Pause.kind(c).fuelPrices) }
            if (on.isEmpty()) return@forEach
            list.addView(u.section(if (f == Family.WATCH) (if (entries.first().section == "b:tv") tr("Watch · Live TV (IPTV)") else tr("Watch · Streaming and video")) else names[f] ?: ""))
            val card = u.card()
            on.forEach { e -> u.addRow(card, u.row(u.icon(res = e.icon), e.title, e.sub, e.open, u.chevron())) }
            list.addView(card)
        }
        list.addView(u.note(tr("Sections you turned off in Explore › Your car › Sections don't show here.")))
    }

    fun library(list: LinearLayout) {
        list.removeAllViews()
        val c = a
        // Favourite stations: a tap plays it on the car.
        list.addView(u.section(tr("Favourite stations")))
        val favs = Radio.favourites(c)
        val fc = u.card()
        if (favs.isEmpty()) u.addRow(fc, u.row(null, tr("No favourites yet"), tr("Tap ♥ on a station in Radio to keep it here.")))
        favs.forEach { s ->
            u.addRow(fc, u.row(u.icon(url = s.logo.ifBlank { null }, res = R.drawable.ms_radio), s.name, s.details.ifBlank { null }, {
                val msg = CarController.playRadioFromPhone(s, favs)
                android.widget.Toast.makeText(a, msg ?: tr("Playing on the car: %1\$s", s.name), android.widget.Toast.LENGTH_SHORT).show()
            }, u.chevron()))
        }
        list.addView(fc)

        // What you played (radio and more): only on this phone.
        list.addView(u.section(tr("Recently played")))
        val hc = u.card()
        val h = History.all(c)
        when {
            !History.isOn(c) -> u.addRow(hc, u.row(null, tr("History is off"), tr("Layby doesn't keep what you play.")))
            h.isEmpty() -> u.addRow(hc, u.row(null, tr("Nothing yet"), tr("What you play shows up here.")))
            else -> h.take(20).forEach { e -> u.addRow(hc, u.row(u.icon(res = when (e.type) { "radio" -> R.drawable.ms_radio; "podcast" -> R.drawable.ms_mic; "music" -> R.drawable.ms_music; else -> R.drawable.ms_book }), e.title, typeLabel(e.type))) }
        }
        list.addView(hc)
        val on = History.isOn(c)
        val ctl = u.card()
        u.addRow(ctl, u.row(null, tr("Keep a history"), tr("Only on this phone, never sent anywhere"), null,
            u.pill(if (on) tr("On") else tr("Off"), if (on) PhoneUi.GREEN else PhoneUi.MUTED, filled = on) { History.setOn(c, !on); rerender() }))
        if (on && h.isNotEmpty()) u.addRow(ctl, u.row(null, tr("Clear history"), null, null, u.pill(tr("Clear"), PhoneUi.RED) {
            android.app.AlertDialog.Builder(a).setMessage(tr("Clear what you played?"))
                .setPositiveButton(tr("Clear")) { _, _ -> History.clear(c); rerender() }.setNegativeButton(tr("Cancel"), null).show()
        }))
        list.addView(ctl, u.lp(10))

        // Continue watching (the services' pages you were on)
        val watched = WatchStore.all(c)
        if (watched.isNotEmpty() && Tiles.on(c, "x:continue")) {
            list.addView(u.section(tr("Continue watching")))
            val wc = u.card()
            val sites = Sites.load(c)
            watched.take(12).forEach { w ->
                val site = sites.firstOrNull { it.name == w.platform }
                val pct = (w.progress * 100).toInt()
                val sub = if (pct in 1..99) tr("On %1\$s · %2\$s%% watched", w.platform, pct) else tr("On %1\$s", w.platform)
                val row = u.row(u.icon(url = w.poster.ifBlank { null }, res = R.drawable.ms_video), w.title, sub, {
                    val ui = CarController.ui
                    val why = if (ui == null) tr("Open Layby on the car screen first") else ui.openUrlFromPhone(w.resumeUrl, site?.desktop ?: true)
                    android.widget.Toast.makeText(a, why ?: tr("Continuing on the car"), android.widget.Toast.LENGTH_SHORT).show()
                }, u.pill(tr("Continue"), PhoneUi.ACCENT, filled = true) {
                    val ui = CarController.ui
                    val why = if (ui == null) tr("Open Layby on the car screen first") else ui.openUrlFromPhone(w.resumeUrl, site?.desktop ?: true)
                    android.widget.Toast.makeText(a, why ?: tr("Continuing on the car"), android.widget.Toast.LENGTH_SHORT).show()
                })
                // Long press: remove just this one.
                row.setOnLongClickListener {
                    android.app.AlertDialog.Builder(a).setMessage(tr("Remove “%1\$s” from Continue watching?", w.title))
                        .setPositiveButton(tr("Remove")) { _, _ -> WatchStore.remove(c, w.platform); rerender() }
                        .setNegativeButton(tr("Cancel"), null).show()
                    true
                }
                u.addRow(wc, row)
            }
            u.addRow(wc, u.row(null, tr("Remove everything"), tr("Hold an item to remove just that one"), null, u.pill(tr("Clear"), PhoneUi.RED) {
                android.app.AlertDialog.Builder(a).setMessage(tr("Empty Continue watching on the phone and the car?"))
                    .setPositiveButton(tr("Clear")) { _, _ -> WatchStore.clear(c); rerender() }.setNegativeButton(tr("Cancel"), null).show()
            }))
            list.addView(wc)
        }
    }

    private fun typeLabel(t: String) = when (t) { "radio" -> tr("Radio"); "book" -> tr("Books"); "podcast" -> tr("Podcasts"); "music" -> tr("My music"); else -> t }
}
