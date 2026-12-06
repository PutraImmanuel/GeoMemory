package com.example.geomemory

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class MemoryDetailActivity : AppCompatActivity() {

    private var currentMemory: MemoryEntity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_memory_detail)

        val memoryId = intent.getIntExtra("MEMORY_ID", -1)
        if (memoryId == -1) { finish(); return }

        val ivPhoto = findViewById<ImageView>(R.id.ivDetailPhoto)
        val tvDays = findViewById<TextView>(R.id.tvDetailDays)
        val tvTitle = findViewById<TextView>(R.id.tvDetailTitle)
        val tvMeta = findViewById<TextView>(R.id.tvDetailMeta)
        val tvNote = findViewById<TextView>(R.id.tvDetailNote)
        val btnNavigate = findViewById<Button>(R.id.btnNavigate)
        val btnDelete = findViewById<Button>(R.id.btnDeleteMemory)

        val dao = AppDatabase.getInstance(this).memoryDao()

        lifecycleScope.launch(Dispatchers.IO) {
            val item = dao.getMemoryById(memoryId)
            withContext(Dispatchers.Main) {
                if (item == null) { finish(); return@withContext }
                currentMemory = item
                ivPhoto.setImageURI(Uri.parse(item.photoUri))
                tvDays.text = "${item.getDaysSince()} Days Since"
                tvTitle.text = item.title
                val dateStr = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(item.eventDateMillis))
                tvMeta.text = "${item.locationName} • $dateStr\n(${item.latitude}, ${item.longitude})"
                tvNote.text = item.note.ifEmpty { "Tidak ada catatan." }
            }
        }

        btnNavigate.setOnClickListener {
            val m = currentMemory ?: return@setOnClickListener
            val uri = Uri.parse("geo:${m.latitude},${m.longitude}?q=${m.latitude},${m.longitude}(${Uri.encode(m.title)})")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }

        btnDelete.setOnClickListener {
            val m = currentMemory ?: return@setOnClickListener
            lifecycleScope.launch(Dispatchers.IO) {
                dao.deleteMemory(m)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MemoryDetailActivity, "Memory removed!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
    }
}