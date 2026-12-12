package app.layby

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Choosing the cockpit's look on the phone: the look itself, live, at the top (the cockpit page in its demo mode),
 * the looks as cards grouped by kind below, and a button to use the one shown.
 */
class CockpitPickerActivity : AppCompatActivity() {
    private lateinit var preview: WebView
    private lateinit var grid: GridLayout
    private lateinit var useBtn: TextView
    private lateinit var nameView: TextView
    private val tabs = ArrayList<TextView>()
    private var shown = ""
    private var cat = ""

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // One colour per kind of look, for its cards.
    private fun catColors(c: String): IntArray = when (c) {
        "futuristic" -> intArrayOf(0xFF2B2FBF.toInt(), 0xFF7A2BD6.toInt())
        "cars" -> intArrayOf(0xFF8A1C1C.toInt(), 0xFFD4572A.toInt())
        "cartoon" -> intArrayOf(0xFFE08A1E.toInt(), 0xFFE8C547.toInt())
        "f1" -> intArrayOf(0xFF111111.toInt(), 0xFFD7263D.toInt())
        else -> intArrayOf(0xFF2A2E3A.toInt(), 0xFF454B5E.toInt())
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        val looks = CockpitLooks.all(this)
        shown = CockpitLooks.chosen(this)
        cat = looks.firstOrNull { it.id == shown }?.cat ?: looks.firstOrNull()?.cat ?: ""

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(PhoneUi.BG) }

        // Header: back, title
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(12), dp(16), dp(8))
            addView(TextView(context).apply { text = "‹"; textSize = 30f; setTextColor(Color.WHITE); setPadding(dp(10), 0, dp(14), dp(4)); setOnClickListener { finish() } })
            addView(TextView(context).apply { text = tr("Cockpit look"); textSize = 22f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) })
        })

        // Live preview of the look, at the car screen's shape
        preview = WebView(this).apply {
            settings.javaScriptEnabled = true
            setBackgroundColor(Color.BLACK)
            webViewClient = WebViewClient()
            loadUrl("file:///android_asset/cockpit/cockpit.html?demo=1&theme=$shown")
        }
        val frame = FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = dp(16).toFloat() }
            clipToOutline = true
            addView(preview, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        val w = resources.displayMetrics.widthPixels - dp(32)
        root.addView(frame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (w * 0.46f).toInt()).apply { setMargins(dp(16), dp(4), dp(16), dp(6)) })
        nameView = TextView(this).apply { textSize = 15f; setTextColor(PhoneUi.MUTED); setPadding(dp(20), 0, dp(20), dp(8)) }
        root.addView(nameView)

        // Kinds of look, as tabs
        val tabRow = LinearLayout(this).apply { setPadding(dp(12), dp(4), dp(12), dp(8)) }
        looks.map { it.cat }.distinct().forEach { c ->
            val t = TextView(this).apply {
                text = CockpitLooks.catName(c); textSize = 14f; setTypeface(typeface, Typeface.BOLD); tag = c
                setPadding(dp(16), dp(9), dp(16), dp(9)); gravity = Gravity.CENTER
                setOnClickListener { cat = c; fill(looks) }
            }
            tabs += t
            tabRow.addView(t, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) })
        }
        root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(tabRow) })

        // The looks of that kind, as cards
        grid = GridLayout(this).apply { columnCount = 2; setPadding(dp(12), 0, dp(12), dp(12)) }
        root.addView(ScrollView(this).apply { addView(grid) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Use it
        useBtn = TextView(this).apply {
            textSize = 17f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply { setColor(PhoneUi.BLUE); cornerRadius = dp(28).toFloat() }
            setOnClickListener {
                CockpitLooks.choose(context, shown)
                Toast.makeText(context, if (CarController.ui != null) tr("Shown on the car's cockpit") else tr("Saved: the car's cockpit will use it"), Toast.LENGTH_SHORT).show()
                finish()
            }
        }
        root.addView(useBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(16), dp(4), dp(16), dp(16)) })

        setContentView(root)
        fill(looks)
    }

    private fun show(l: CockpitLooks.Look) {
        shown = l.id
        preview.evaluateJavascript("window.C&&C.setTheme('${l.id}')", null)
    }

    private fun fill(looks: List<CockpitLooks.Look>) {
        tabs.forEach { t ->
            val on = t.tag == cat
            t.setTextColor(if (on) Color.BLACK else Color.WHITE)
            t.background = GradientDrawable().apply { setColor(if (on) Color.WHITE else 0x22FFFFFF); cornerRadius = dp(20).toFloat() }
        }
        grid.removeAllViews()
        val cw = (resources.displayMetrics.widthPixels - dp(24)) / 2 - dp(8)
        looks.filter { it.cat == cat }.forEach { l ->
            val on = l.id == shown
            val card = FrameLayout(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, catColors(l.cat)).apply {
                    cornerRadius = dp(14).toFloat()
                    if (on) setStroke(dp(3), Color.WHITE)
                }
                addView(TextView(context).apply {
                    text = l.name; textSize = 15f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
                    setShadowLayer(6f, 0f, 2f, 0x99000000.toInt()); maxLines = 2
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
                if (l.id == CockpitLooks.chosen(context)) addView(TextView(context).apply {
                    text = "✓"; textSize = 16f; setTextColor(Color.BLACK); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(14).toFloat() }
                }, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(8), dp(8), 0) })
                setOnClickListener { show(l); fill(looks) }
            }
            grid.addView(card, GridLayout.LayoutParams().apply { width = cw; height = dp(84); setMargins(dp(4), dp(4), dp(4), dp(4)) })
        }
        val name = looks.firstOrNull { it.id == shown }
        nameView.text = name?.let { CockpitLooks.catName(it.cat) + " · " + it.name } ?: ""
        useBtn.text = if (shown == CockpitLooks.chosen(this)) tr("In use") else tr("Use this look")
        useBtn.alpha = if (shown == CockpitLooks.chosen(this)) 0.6f else 1f
    }

    override fun onDestroy() { try { preview.destroy() } catch (_: Exception) {}; super.onDestroy() }
}
