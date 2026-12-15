package com.rica.medtracker

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

val BLACK = Color.BLACK
val WHITE = Color.WHITE
val CARD = Color.parseColor("#121212")
val SURFACE = Color.parseColor("#1F1F1F")
val LINE = Color.parseColor("#2A2A2A")
val LINE_STRONG = Color.parseColor("#444444")
val GREY = Color.parseColor("#9A9A9A")

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

private fun Context.round(fill: Int, stroke: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
    setColor(fill)
    if (stroke != 0) setStroke(dp(1), stroke)
    cornerRadius = dp(radius).toFloat()
}

fun Activity.setScreen(content: LinearLayout) {
    window.statusBarColor = BLACK
    window.navigationBarColor = BLACK
    setContentView(ScrollView(this).apply {
        fitsSystemWindows = true
        isVerticalScrollBarEnabled = false
        setBackgroundColor(BLACK)
        addView(content)
    })
}

fun Context.card(fill: Int = CARD): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(18), dp(16), dp(18), dp(16))
    background = round(fill, LINE, 16)
    layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, dp(6), 0, dp(6)) }
}

fun Context.text(s: String, size: Float = 16f, bold: Boolean = false, color: Int = WHITE) = TextView(this).apply {
    text = s
    textSize = size
    setTextColor(color)
    setPadding(0, dp(3), 0, dp(3))
    if (bold) setTypeface(typeface, Typeface.BOLD)
}

fun Context.muted(s: String, size: Float = 14f) = text(s, size, false, GREY)

fun Context.section(s: String) = text(s, 14f, true, GREY).apply {
    letterSpacing = 0.04f
    setPadding(0, dp(26), 0, dp(6))
}

fun Context.center(s: String) = text(s, 17f, true).apply { gravity = Gravity.CENTER }

fun Context.pill(s: String, filled: Boolean) = TextView(this).apply {
    text = s
    textSize = 12f
    setTypeface(typeface, Typeface.BOLD)
    setTextColor(if (filled) BLACK else GREY)
    setPadding(dp(10), dp(4), dp(10), dp(4))
    background = round(if (filled) WHITE else BLACK, if (filled) 0 else LINE_STRONG, 20)
}

fun Context.stat(label: String, value: String) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    addView(muted(label, 13f))
    addView(text(value, 26f, true))
}

fun Context.divider() = View(this).apply {
    setBackgroundColor(LINE)
    layoutParams = LinearLayout.LayoutParams(MATCH, dp(1))
}

fun Context.row(left: String, right: String) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    setPadding(0, dp(12), 0, dp(12))
    addView(text(left, 15f), LinearLayout.LayoutParams(0, WRAP, 1f))
    addView(muted(right, 14f))
}

fun Context.flatButton(label: String, primary: Boolean = false, outline: Boolean = false, onClick: () -> Unit) =
    Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        setTypeface(typeface, Typeface.BOLD)
        stateListAnimator = null
        elevation = 0f
        minHeight = dp(52)
        minimumHeight = dp(52)
        setTextColor(if (primary) BLACK else WHITE)
        val fill = if (primary) WHITE else if (outline) BLACK else SURFACE
        val stroke = if (outline) LINE_STRONG else 0
        background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#33FFFFFF")), round(fill, stroke, 12), null)
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) }
        setOnClickListener { onClick() }
    }

fun clock(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return String.format(Locale.US, "%d:%02d %s", h12, m, if (h < 12) "AM" else "PM")
}

fun Context.confirm(message: String, action: () -> Unit) {
    AlertDialog.Builder(this).setMessage(message)
        .setPositiveButton("Yes") { _, _ -> action() }
        .setNegativeButton("Cancel", null).show()
}

fun Context.editMedicine(med: Medicine?, onSave: (String, String, Int) -> Unit) {
    val name = EditText(this).apply { hint = "Medicine name"; setText(med?.name ?: "") }
    val how = EditText(this).apply { hint = "How to take, for example 1 tablet at bedtime"; setText(med?.how ?: "") }
    val stock = EditText(this).apply {
        hint = "Stocks"
        inputType = InputType.TYPE_CLASS_NUMBER
        setText((med?.stock ?: "").toString())
    }
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(8), dp(20), 0)
        addView(name); addView(how); addView(stock)
    }
    AlertDialog.Builder(this)
        .setTitle(if (med == null) "Add medicine" else "Edit medicine")
        .setView(box)
        .setPositiveButton("Save") { _, _ ->
            val n = name.text.toString().trim()
            if (n.isNotEmpty()) onSave(n, how.text.toString().trim(), stock.text.toString().toIntOrNull() ?: 0)
        }
        .setNegativeButton("Cancel", null).show()
}
