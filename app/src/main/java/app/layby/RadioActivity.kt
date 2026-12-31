package app.layby

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * Internet radio on the phone: find stations (Radio Browser), keep favourites, add your own stream link, and play a
 * station on the car. Picking a station is sound only, so it also works while driving (from the passenger seat).
 */
class RadioActivity : AppCompatActivity() {
    private lateinit var u: PhoneUi
    private lateinit var col: LinearLayout
    private lateinit var results: LinearLayout
    private var query = ""
    private var found: List<Radio.Station>? = null
    private var searching = false
    /** 6.1: show only stations that also have a picture. */
    private var onlyVideo = false
    /** 6.1: a genre (Radio Browser tag) for the country list, or all. */
    private var genre: String? = null
    /** 6.1: no station with video in the country, so the list shows those from everywhere. */
    private var worldwide = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Radio")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        u = PhoneUi(this)
        col = u.page()
        render()
        load()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        col.removeAllViews()
        col.addView(EditText(this).apply {
            hint = tr("Search a station by name"); setSingleLine(); setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 16f
            background = u.rounded(PhoneUi.CARD, 14, PhoneUi.LINE)
            setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setText(query); setSelection(query.length)
            setOnEditorActionListener { v, _, _ -> query = v.text.toString().trim(); load(); true }
        }, u.lp(12))

        val favs = Radio.favourites(this)
        col.addView(u.section(tr("Favourites")))
        val fc = u.card()
        if (favs.isEmpty()) u.addRow(fc, u.row(null, tr("No favourites yet"), tr("Tap ♥ on a station to keep it here. Next and previous on the steering wheel move through your favourites.")))
        favs.forEach { s ->
            u.addRow(fc, u.row(icon(s), s.name, s.details.ifBlank { null }, { stationMenu(s) },
                *videoBadge(s), u.pill(tr("On car"), PhoneUi.ACCENT, filled = true) { playOnCar(s) }))
        }
        u.addRow(fc, u.row(u.icon(res = R.drawable.ms_link), tr("Add a stream link"), tr("A station that isn't in the list: its .mp3, .aac or .m3u8 address"), { addOwn() }, u.chevron()))
        col.addView(fc)

        val recent = Radio.recent(this).filterNot { r -> favs.any { it.id == r.id } }.take(6)
        if (recent.isNotEmpty()) {
            col.addView(u.section(tr("Recent")))
            val rc = u.card()
            recent.forEach { s ->
                u.addRow(rc, u.row(icon(s), s.name, s.details.ifBlank { null }, { stationMenu(s) },
                    *videoBadge(s), heart(s), u.pill(tr("On car"), PhoneUi.ACCENT, filled = true) { playOnCar(s) }))
            }
            col.addView(rc)
        }

        // 6.1: country, genre and video filters for the list below.
        col.addView(u.section(tr("Filters")))
        val fl = u.card()
        val cc = Radio.homeCountry()
        u.addRow(fl, u.row(u.icon(res = R.drawable.ms_web), tr("Country: %1\$s", Radio.countryName(cc)),
            if (Radio.chosenCountry(this).isBlank()) tr("Automatic, like Free TV") else tr("Picked here"), { pickCountry() }, u.chevron()))
        val chips = LinearLayout(this).apply { setPadding(u.dp(12), u.dp(4), u.dp(12), u.dp(10)) }
        (listOf<String?>(null) + Radio.GENRES).forEach { g ->
            chips.addView(u.pill(g ?: tr("All"), PhoneUi.BLUE, filled = g == genre) { genre = g; query = ""; load() },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = u.dp(8) })
        }
        fl.addView(android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) })
        u.addRow(fl, u.row(null, tr("Only stations with video"), tr("Radio with a picture too: it shows on the car when parked; while driving you hear the sound."), null,
            u.pill(if (onlyVideo) tr("On") else tr("Off"), PhoneUi.GREEN, filled = onlyVideo) { onlyVideo = !onlyVideo; load() }))
        col.addView(fl)

        val what = listOfNotNull(genre, if (onlyVideo) tr("Video") else null).joinToString(" · ")
        col.addView(u.section(when {
            query.isNotBlank() -> tr("Results for “%1\$s”", query)
            worldwide -> tr("With video, from everywhere")
            else -> tr("Top in %1\$s", Radio.countryName(cc)) + if (what.isNotEmpty()) " · $what" else ""
        }))
        results = u.card()
        col.addView(results)
        renderResults()
        col.addView(u.note(tr("Stations come from Radio Browser, a free directory made by listeners; the sound comes from each station's own website. Layby includes no stations. Only your searches and your country go to Radio Browser.")))
        col.addView(u.space(24))
    }

    /** 6.1: the country for Radio's lists: automatic (as Free TV and Find) or picked here. */
    private fun pickCountry() {
        val codes = listOf("") + WhereToWatch.COUNTRIES
        val names = codes.map { if (it.isEmpty()) tr("Automatic (%1\$s)", WhereToWatch.countryName(WhereToWatch.country(this))) else WhereToWatch.countryName(it) }
        AlertDialog.Builder(this).setTitle(tr("Country"))
            .setItems(names.toTypedArray()) { _, i -> Radio.setCountry(this, codes[i]); load() }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    /** A green "Video" mark for stations that also have a picture. */
    private fun videoBadge(s: Radio.Station): Array<View> =
        if (s.hasVideo) arrayOf(u.text(tr("Video"), 12f, PhoneUi.GREEN, bold = true).apply { setPadding(0, 0, u.dp(8), 0) }) else emptyArray()

    private fun renderResults() {
        results.removeAllViews()
        val f = found
        when {
            searching || f == null -> u.addRow(results, u.row(null, tr("Loading stations…")))
            f.isEmpty() -> u.addRow(results, u.row(null, if (query.isBlank()) tr("No stations found.") else tr("No station found. Try fewer words or another spelling.")))
            else -> {
                if (worldwide) u.addRow(results, u.row(null, tr("No station with video in %1\$s: these are from everywhere.", Radio.countryName(Radio.homeCountry()))))
                val shown = if (onlyVideo) f.filter { it.hasVideo } else f
                if (shown.isEmpty()) u.addRow(results, u.row(null, tr("None of these stations has video.")))
                shown.forEach { s ->
                    u.addRow(results, u.row(icon(s), s.name, s.details.ifBlank { null }, { stationMenu(s) },
                        *videoBadge(s), heart(s), u.pill(tr("On car"), PhoneUi.ACCENT, filled = true) { playOnCar(s, f) }))
                }
            }
        }
    }

    private fun load() {
        searching = true; found = null
        render()
        val q = query
        Net.io.execute {
            val cc = Radio.homeCountry(); val g = genre; val v = onlyVideo
            var everywhere = false
            val r = when {
                q.isNotBlank() -> Radio.search(q)
                v -> Radio.withVideo(cc, g).ifEmpty { everywhere = true; Radio.withVideo(null, g) }
                g != null -> Radio.genre(g, cc)
                else -> Radio.top(cc)
            }
            Net.main.post { if (q == query && g == genre && v == onlyVideo && !isFinishing) { found = r; worldwide = everywhere; searching = false; render() } }
        }
    }

    private fun icon(s: Radio.Station) = if (s.logo.isNotBlank()) u.icon(url = s.logo) else u.icon(res = R.drawable.ms_radio)

    private fun heart(s: Radio.Station) = Radio.isFavourite(this, s).let { on ->
        u.pill(if (on) "♥" else "♡", if (on) PhoneUi.ACCENT else PhoneUi.MUTED) { Radio.setFavourite(this, s, !on); render() }
    }

    private fun playOnCar(s: Radio.Station, from: List<Radio.Station> = emptyList()) {
        val msg = CarController.playRadioFromPhone(s, from)
        Toast.makeText(this, msg ?: tr("Playing on the car: %1\$s", s.name), Toast.LENGTH_SHORT).show()
        render()
    }

    private fun stationMenu(s: Radio.Station) {
        val fav = Radio.isFavourite(this, s)
        val items = arrayListOf(tr("Play on the car"), if (fav) tr("Remove from favourites") else tr("Add to favourites"))
        if (fav) { items += tr("Move up"); items += tr("Move down") }
        AlertDialog.Builder(this).setTitle(s.name)
            .setItems(items.toTypedArray()) { _, i ->
                when (i) {
                    0 -> playOnCar(s)
                    1 -> { Radio.setFavourite(this, s, !fav); render() }
                    2 -> { Radio.moveFavourite(this, s, -1); render() }
                    3 -> { Radio.moveFavourite(this, s, 1); render() }
                }
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    private fun addOwn() {
        val name = EditText(this).apply { hint = tr("Name (optional)"); setSingleLine() }
        val url = EditText(this).apply { hint = "https://…"; setSingleLine() }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(u.dp(20), u.dp(8), u.dp(20), 0)
            addView(name); addView(url)
        }
        AlertDialog.Builder(this).setTitle(tr("Add a stream link")).setView(box)
            .setPositiveButton(tr("Add")) { _, _ ->
                val link = url.text.toString().trim()
                if (!link.startsWith("http://") && !link.startsWith("https://")) {
                    Toast.makeText(this, tr("That doesn't look like a web address (it should start with http:// or https://)."), Toast.LENGTH_LONG).show()
                } else { Radio.addOwn(this, name.text.toString().trim(), link); render() }
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }
}
