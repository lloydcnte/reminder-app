package com.rica.medtracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class Medicine(
    val id: Int,
    val name: String,
    val how: String,
    val stock: Int,
    val active: Boolean,
    val endMillis: Long,
    val times: List<Int>
)

data class Record(val medId: Int, val time: Long, val count: Int, val timeKnown: Boolean)

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("meds2", Context.MODE_PRIVATE)

    init {
        if (!prefs.getBoolean("seeded", false)) {
            write(listOf(
                Medicine(0, "Dydrotone 10 mg", "1 tablet 2x a day after meals, until Dec 12 or your period starts",
                    3, true, at(2026, 12, 13, 0, 0), listOf(9 * 60, 21 * 60)),
                Medicine(1, "Q-Carnitol", "1 tablet once a day at bedtime",
                    5, true, 0L, listOf(22 * 60)),
                Medicine(2, "Ermina", "1 tablet a day, same time, starting day 1 of period. Ask your doctor first if you have migraine with aura, high blood pressure or blood clots.",
                    24, false, 0L, listOf(20 * 60))
            ))
            writeRecords(listOf(
                Record(0, at(2026, 12, 8, 12, 0), 2, false),
                Record(0, at(2026, 12, 9, 9, 10), 1, true)
            ))
            prefs.edit().putInt("nextId", 3).putBoolean("seeded", true).apply()
        }
    }

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    fun medicines(): List<Medicine> {
        val a = JSONArray(prefs.getString("medicines", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            val t = o.getJSONArray("times")
            Medicine(o.getInt("id"), o.getString("name"), o.getString("how"), o.getInt("stock"),
                o.getBoolean("active"), o.getLong("end"), (0 until t.length()).map { i -> t.getInt(i) })
        }
    }

    private fun write(list: List<Medicine>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("how", it.how)
                .put("stock", it.stock).put("active", it.active).put("end", it.endMillis)
                .put("times", JSONArray(it.times.sorted())))
        }
        prefs.edit().putString("medicines", a.toString()).apply()
    }

    fun get(id: Int): Medicine? = medicines().firstOrNull { it.id == id }

    fun save(med: Medicine) {
        write(medicines().map { if (it.id == med.id) med.copy(stock = med.stock.coerceAtLeast(0), times = med.times.sorted()) else it })
    }

    fun add(name: String, how: String, stock: Int): Medicine {
        val id = prefs.getInt("nextId", 100)
        prefs.edit().putInt("nextId", id + 1).apply()
        val med = Medicine(id, name, how, stock.coerceAtLeast(0), true, 0L, emptyList())
        write(medicines() + med)
        return med
    }

    fun remove(id: Int) {
        write(medicines().filter { it.id != id })
        writeRecords(records().filter { it.medId != id })
    }

    fun isActive(med: Medicine): Boolean =
        med.active && (med.endMillis == 0L || System.currentTimeMillis() < med.endMillis)

    fun records(): List<Record> {
        val a = JSONArray(prefs.getString("records", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Record(o.getInt("med"), o.getLong("time"), o.getInt("count"), o.getBoolean("known"))
        }.sortedBy { it.time }
    }

    private fun writeRecords(list: List<Record>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("med", it.medId).put("time", it.time)
                .put("count", it.count).put("known", it.timeKnown))
        }
        prefs.edit().putString("records", a.toString()).apply()
    }

    fun takenToday(id: Int): Int {
        val day = SimpleDateFormat("yyyyMMdd", Locale.US)
        val today = day.format(System.currentTimeMillis())
        return records().filter { it.medId == id && day.format(it.time) == today }.sumOf { it.count }
    }

    fun take(med: Medicine) {
        writeRecords(records() + Record(med.id, System.currentTimeMillis(), 1, true))
        save(med.copy(stock = med.stock - 1))
    }

    fun deleteRecord(r: Record) {
        writeRecords(records() - r)
        get(r.medId)?.let { save(it.copy(stock = it.stock + r.count)) }
    }

    fun describe(r: Record): List<String> = listOf(
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(r.time),
        "${get(r.medId)?.name ?: "Deleted medicine"}, ${r.count} tablet(s)",
        if (r.timeKnown) SimpleDateFormat("h:mm a", Locale.US).format(r.time) else "Not recorded"
    )
}
