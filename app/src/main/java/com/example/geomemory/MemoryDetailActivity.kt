package com.example.geomemory

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.geomemory.databinding.ActivityMemoryDetailBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MemoryDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMemoryDetailBinding
    private var currentMemory: MemoryEntity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMemoryDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val memoryId = intent.getIntExtra("MEMORY_ID", -1)
        if (memoryId == -1) { finish(); return }

        val dao = AppDatabase.getInstance(this).memoryDao()

        lifecycleScope.launch(Dispatchers.IO) {
            val item = dao.getMemoryById(memoryId)
            withContext(Dispatchers.Main) {
                if (item == null) { finish(); return@withContext }
                currentMemory = item
                binding.ivDetailPhoto.setImageURI(Uri.parse(item.photoUri))
                binding.tvDetailDays.text = "${item.getDaysSince()} Days Since"
                binding.tvDetailTitle.text = item.title
                val dateStr = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(item.eventDateMillis))
                val coordStr = String.format(Locale.US, "(%.5f, %.5f)", item.latitude, item.longitude)
                binding.tvDetailMeta.text = "${item.locationName}\n$dateStr\n$coordStr"
                binding.tvDetailNote.text = item.note.ifEmpty { "Tidak ada catatan." }
            }
        }

        binding.btnNavigate.setOnClickListener {
            val m = currentMemory ?: return@setOnClickListener
            val uri = Uri.parse("geo:${m.latitude},${m.longitude}?q=${m.latitude},${m.longitude}(${Uri.encode(m.title)})")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }

        binding.btnDeleteMemory.setOnClickListener {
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