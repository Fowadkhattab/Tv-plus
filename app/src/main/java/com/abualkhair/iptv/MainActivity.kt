package com.abualkhair.iptv

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {
    private var all = listOf<Repo.Ch>()
    private var shown = listOf<Repo.Ch>()
    private var cat = "الكل"
    private var q = ""
    private lateinit var status: TextView
    private val adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = shown.size
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val tv = TextView(p.context).apply {
                textSize = 17f; setPadding(32, 30, 32, 30)
                layoutParams = ViewGroup.LayoutParams(-1, -2)
            }
            return object : RecyclerView.ViewHolder(tv) {}
        }
        override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
            val ch = shown[i]
            val fav = Repo.favs(this@MainActivity).contains(ch.url)
            (h.itemView as TextView).text = (if (fav) "⭐ " else "") + ch.name + "  ·  " + ch.cat
            h.itemView.setOnClickListener {
                startActivity(Intent(this@MainActivity, PlayerActivity::class.java).putExtra("url", ch.url))
            }
            h.itemView.setOnLongClickListener {
                val added = Repo.toggleFav(this@MainActivity, ch.url)
                Toast.makeText(this@MainActivity, if (added) "أُضيفت للمفضلة" else "أُزيلت من المفضلة", Toast.LENGTH_SHORT).show()
                notifyItemChanged(i); true
            }
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        title = "تلفزيون أبو الخير"
        val cats = listOf("الكل", "⭐ المفضلة", "عربي", "أفلام", "مسلسلات", "عالمي", "إضافتي")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sp = Spinner(this).apply {
            this.adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cats)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(a: AdapterView<*>?, v: View?, pos: Int, id: Long) { cat = cats[pos]; filter() }
                override fun onNothingSelected(a: AdapterView<*>?) {}
            }
        }
        val et = EditText(this).apply {
            hint = "ابحث عن قناة..."; setSingleLine()
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(e: Editable?) { q = e.toString().trim(); filter() }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
        }
        status = TextView(this).apply { setPadding(32, 8, 32, 8) }
        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity); adapter = this@MainActivity.adapter
        }
        root.addView(sp); root.addView(et); root.addView(status)
        root.addView(rv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        UpdateWorker.schedule(this)
        all = Repo.load(this); filter()
        if (all.isEmpty()) refresh()
    }

    private fun filter() {
        val fav = Repo.favs(this)
        shown = all.filter {
            (cat == "الكل" || (cat == "⭐ المفضلة" && it.url in fav) || it.cat == cat) &&
                (q.isEmpty() || it.name.contains(q, true))
        }
        status.text = "${shown.size} قناة"
        adapter.notifyDataSetChanged()
    }

    private fun refresh() {
        status.text = "جاري التحديث..."
        Thread {
            val fresh = Repo.refresh(this)
            val data = Repo.load(this)
            runOnUiThread {
                all = data; filter()
                if (data.isEmpty()) status.text = "تعذّر التحميل، تحقق من الإنترنت"
                if (fresh.isNotEmpty()) Toast.makeText(this, "جديد: ${fresh.size}", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    override fun onCreateOptionsMenu(m: Menu): Boolean {
        m.add(0, 1, 0, "تحديث الآن"); m.add(0, 2, 1, "إضافة رابط M3U"); return true
    }

    override fun onOptionsItemSelected(i: MenuItem): Boolean {
        when (i.itemId) {
            1 -> refresh()
            2 -> {
                val e = EditText(this).apply { hint = "https://..." }
                AlertDialog.Builder(this).setTitle("رابط M3U").setView(e)
                    .setPositiveButton("إضافة") { _, _ ->
                        val u = e.text.toString().trim()
                        if (u.startsWith("http")) { Repo.addCustom(this, u); refresh() }
                    }.setNegativeButton("إلغاء", null).show()
            }
        }
        return true
    }
}
