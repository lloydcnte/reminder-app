package com.rica.medtracker

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DetailActivity : Activity() {
    private lateinit var store: Store
    private lateinit var list: LinearLayout
    private var medId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        medId = intent.getIntExtra("id", -1)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(40))
        }
        setScreen(list)
    }

    override fun onResume() {
        super.onResume()
        show()
    }

    private fun update(med: Medicine) {
        store.save(med)
        Reminders.scheduleAll(this)
        show()
    }

    private fun show() {
        val med = store.get(medId)
        if (med == null) { finish(); return }
        list.removeAllViews()
        val active = store.isActive(med)
        val taken = store.takenToday(med.id)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

        list.addView(text(med.name, 26f, true))
        if (med.how.isNotEmpty()) list.addView(muted(med.how, 15f))
        list.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(20), 0, dp(4))
            addView(stat("Stocks", med.stock.toString()), LinearLayout.LayoutParams(0, wrap, 1f))
            addView(stat("Today", "$taken/${med.times.size}"), LinearLayout.LayoutParams(0, wrap, 1f))
        })
        if (med.stock <= 2) {
            list.addView(pill("Low stock", true), LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(8) })
        }

        if (active) {
            list.addView(flatButton("Taken", primary = true) { take(med) })
        } else {
            list.addView(muted(if (!med.active) "Not started. Reminders are off." else "Stopped. If it is not finished, ask your doctor."))
        }
        list.addView(flatButton(if (med.active) "Pause" else "Start taking", primary = !med.active) {
            confirm(if (med.active) "Pause ${med.name} and stop its reminders?"
            else "Start ${med.name} now? Reminders will turn on.") {
                update(med.copy(active = !med.active))
            }
        })

        list.addView(section("Schedule"))
        if (med.times.isEmpty()) list.addView(muted("No times yet."))
        med.times.forEachIndexed { i, t -> list.addView(flatButton(clock(t)) { timeMenu(med, i, t) }) }
        list.addView(flatButton("Add time", outline = true) { pickTime(8 * 60) { new -> update(med.copy(times = med.times + new)) } })
        val fmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
        list.addView(muted(if (med.endMillis == 0L) "Last day: none" else "Last day: ${fmt.format(med.endMillis - 1)}").apply {
            setPadding(0, dp(16), 0, dp(2))
        })
        list.addView(flatButton("Set last day", outline = true) {
            val c = Calendar.getInstance()
            DatePickerDialog(this, { _, y, m, d ->
                val end = Calendar.getInstance().apply { clear(); set(y, m, d + 1, 0, 0) }
                update(med.copy(endMillis = end.timeInMillis))
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        })
        if (med.endMillis != 0L) list.addView(flatButton("Clear last day", outline = true) { update(med.copy(endMillis = 0L)) })

        list.addView(section("Details"))
        list.addView(flatButton("Change stocks") { editStock(med) })
        list.addView(flatButton("Edit name and instructions") {
            editMedicine(med) { n, h, s -> update(med.copy(name = n, how = h, stock = s)) }
        })

        list.addView(section("Records"))
        list.addView(muted("Hold a record to delete it.", 13f))
        val mine = store.records().filter { it.medId == med.id }.reversed()
        list.addView(card().apply {
            if (mine.isEmpty()) addView(muted("No records yet."))
            mine.forEachIndexed { n, r ->
                if (n > 0) addView(divider())
                val d = store.describe(r)
                addView(row(d[0], "${r.count} tablet${if (r.count == 1) "" else "s"}  ·  ${d[2]}").apply {
                    setOnLongClickListener {
                        confirm("Delete this record and return the tablet(s) to stock?") { store.deleteRecord(r); show() }
                        true
                    }
                })
            }
        })

        list.addView(flatButton("Delete medicine", outline = true) {
            confirm("Delete ${med.name} and its records?") {
                Reminders.cancel(this, med.id)
                store.remove(med.id)
                finish()
            }
        }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(32) })
    }

    private fun timeMenu(med: Medicine, i: Int, t: Int) {
        AlertDialog.Builder(this).setTitle(clock(t))
            .setItems(arrayOf("Edit", "Delete")) { _, which ->
                if (which == 0) {
                    pickTime(t) { new -> update(med.copy(times = med.times.toMutableList().also { it[i] = new })) }
                } else {
                    confirm("Delete the ${clock(t)} reminder?") {
                        update(med.copy(times = med.times.filterIndexed { j, _ -> j != i }))
                    }
                }
            }.show()
    }

    private fun pickTime(current: Int, onPick: (Int) -> Unit) {
        TimePickerDialog(this, { _, h, m -> onPick(h * 60 + m) }, current / 60, current % 60, false).show()
    }

    private fun take(med: Medicine) {
        if (med.stock == 0) {
            Toast.makeText(this, "No stocks left. Change the count first.", Toast.LENGTH_LONG).show()
        } else if (med.times.isNotEmpty() && store.takenToday(med.id) >= med.times.size) {
            AlertDialog.Builder(this)
                .setMessage("You already recorded today's full amount of ${med.name}. Do not take more.")
                .setPositiveButton("OK", null).show()
        } else {
            confirm("Record 1 ${med.name} taken now?") { store.take(med); show() }
        }
    }

    private fun editStock(med: Medicine) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(med.stock.toString())
        }
        AlertDialog.Builder(this).setTitle("Stocks").setView(input)
            .setPositiveButton("Save") { _, _ ->
                input.text.toString().toIntOrNull()?.let { update(med.copy(stock = it)) }
            }
            .setNegativeButton("Cancel", null).show()
    }
}
