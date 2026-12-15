package com.rica.medtracker

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import java.util.Calendar

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var list: LinearLayout
    private var asked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(40))
        }
        setScreen(list)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        Reminders.scheduleAll(this)
        show()
        askFullScreen()
    }

    private fun askFullScreen() {
        if (Build.VERSION.SDK_INT < 34 || asked) return
        if (getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) return
        asked = true
        AlertDialog.Builder(this)
            .setMessage("Allow full-screen reminders so each reminder opens on your lock screen, like a call.")
            .setPositiveButton("Open settings") { _, _ ->
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            }
            .setNegativeButton("Not now", null).show()
    }

    private fun status(med: Medicine): String {
        if (!med.active) return "Not started"
        if (!store.isActive(med)) return "Stopped"
        if (med.times.isEmpty()) return "No schedule yet"
        val now = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
        val next = med.times.firstOrNull { it > now } ?: med.times.first()
        return "Next at ${clock(next)}"
    }

    private fun open(id: Int) =
        startActivity(Intent(this, DetailActivity::class.java).putExtra("id", id))

    private fun show() {
        list.removeAllViews()
        store.medicines().forEach { med ->
            list.addView(card().apply {
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(text(med.name, 20f, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    if (med.stock <= 2) addView(pill("Low stock", true),
                        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
                })
                addView(muted("Stocks ${med.stock}   ·   Today ${store.takenToday(med.id)}/${med.times.size}"))
                addView(muted(status(med)))
                setOnClickListener { open(med.id) }
            })
        }
        list.addView(card(BLACK).apply {
            addView(center("Add medicine"))
            setOnClickListener {
                editMedicine(null) { n, h, s -> open(store.add(n, h, s).id) }
            }
        })
        list.addView(flatButton("Test full-screen reminder", outline = true) {
            store.medicines().firstOrNull()?.let {
                Reminders.later(this, it.id, 0, 10_000L, true)
                Toast.makeText(this, "Lock your phone now. It rings in 10 seconds.", Toast.LENGTH_LONG).show()
            }
        }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(24) })
    }
}
