package com.rica.medtracker

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Locale

class ReminderActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = BLACK
        window.navigationBarColor = BLACK

        val store = Store(this)
        val med = store.get(intent.getIntExtra("med", -1))
        val idx = intent.getIntExtra("idx", 0)
        if (med == null) { finish(); return }

        fun centered(v: android.widget.TextView) = v.apply { gravity = Gravity.CENTER }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BLACK)
            setPadding(dp(28), dp(96), dp(28), dp(40))
            addView(centered(muted("Time to take", 16f)))
            addView(centered(text(SimpleDateFormat("h:mm a", Locale.US).format(System.currentTimeMillis()), 48f, true)))
            addView(centered(text(med.name, 28f, true)).apply { setPadding(0, dp(32), 0, dp(4)) })
            if (med.how.isNotEmpty()) addView(centered(muted(med.how, 16f)))
            if (med.stock <= 2) addView(centered(muted("Only ${med.stock} in stock", 14f)).apply { setPadding(0, dp(12), 0, 0) })
            addView(View(this@ReminderActivity), LinearLayout.LayoutParams(0, 0, 1f))
            addView(flatButton("Taken", primary = true) {
                if (med.stock == 0) {
                    Toast.makeText(this@ReminderActivity, "No stocks left. Change the count in the app.", Toast.LENGTH_LONG).show()
                } else if (med.times.isNotEmpty() && store.takenToday(med.id) >= med.times.size) {
                    Toast.makeText(this@ReminderActivity, "Today's full amount is already recorded.", Toast.LENGTH_LONG).show()
                } else {
                    store.take(med)
                }
                Reminders.dismiss(this@ReminderActivity, med.id, idx)
                finish()
            })
            addView(flatButton("Snooze 10 minutes") {
                Reminders.later(this@ReminderActivity, med.id, idx, 10 * 60 * 1000L, false)
                Reminders.dismiss(this@ReminderActivity, med.id, idx)
                finish()
            })
            addView(flatButton("Dismiss", outline = true) {
                Reminders.dismiss(this@ReminderActivity, med.id, idx)
                finish()
            })
        }
        setContentView(root)
    }
}
