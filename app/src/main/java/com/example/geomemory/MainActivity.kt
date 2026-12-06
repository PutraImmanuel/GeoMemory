package com.example.geomemory

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION)
        )

        findViewById<Button>(R.id.btnOpenMap).setOnClickListener {
            startActivity(Intent(this, MemoryMapActivity::class.java))
        }

        findViewById<Button>(R.id.btnAddMemory).setOnClickListener {
            startActivity(Intent(this, AddMemoryActivity::class.java))
        }

        val rv = findViewById<RecyclerView>(R.id.rvMemories)
        rv.layoutManager = LinearLayoutManager(this)

        val dao = AppDatabase.getInstance(this).memoryDao()
        lifecycleScope.launch {
            dao.getAllMemories().collect { list ->
                rv.adapter = MemoryAdapter(list) { item ->
                    val intent = Intent(this@MainActivity, MemoryDetailActivity::class.java)
                    intent.putExtra("MEMORY_ID", item.id)
                    startActivity(intent)
                }
            }
        }
    }

    class MemoryAdapter(
        private val items: List<MemoryEntity>,
        private val onClick: (MemoryEntity) -> Unit
    ) : RecyclerView.Adapter<MemoryAdapter.ViewHolder>() {

        class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivBg: ImageView = v.findViewById(R.id.ivCardBg)
            val tvDays: TextView = v.findViewById(R.id.tvCardDays)
            val tvTitle: TextView = v.findViewById(R.id.tvCardTitle)
            val tvDate: TextView = v.findViewById(R.id.tvCardDate)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_memory, parent, false)
            return ViewHolder(v)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.ivBg.setImageURI(Uri.parse(item.photoUri))
            holder.tvDays.text = item.getDaysSince().toString()
            holder.tvTitle.text = item.title
            val fmt = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
            holder.tvDate.text = fmt.format(Date(item.eventDateMillis))
            holder.itemView.setOnClickListener { onClick(item) }
        }
    }
}