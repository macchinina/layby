package app.layby

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    fun sp(c: Context): SharedPreferences = c.getSharedPreferences("carhub", Context.MODE_PRIVATE)

    /** Car screen zoom, 0.6 – 1.5. Lower = more content fits on the screen. */
    fun carScale(c: Context): Float = sp(c).getFloat("scale", 1f)
    /** Simple controls: for cars without a touchscreen, the car side uses Android Auto's own lists and buttons. */
    fun simpleControls(c: Context): Boolean = sp(c).getBoolean("simple_controls", false)
    fun setSimpleControls(c: Context, on: Boolean) = sp(c).edit().putBoolean("simple_controls", on).apply()
    fun setCarScale(c: Context, v: Float) = sp(c).edit().putFloat("scale", v.coerceIn(0.6f, 1.5f)).apply()
}
