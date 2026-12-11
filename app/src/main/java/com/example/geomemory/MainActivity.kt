package com.example.geomemory

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.geomemory.databinding.ActivityMainBinding
import com.example.geomemory.databinding.ItemMemoryBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        locationPermissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )

        binding.btnOpenMap.setOnClickListener {
            startActivity(Intent(this, MemoryMapActivity::class.java))
        }

        binding.btnAddMemory.setOnClickListener {
            startActivity(Intent(this, AddMemoryActivity::class.java))
        }

        binding.rvMemories.layoutManager = LinearLayoutManager(this)

        val dao = AppDatabase.getInstance(this).memoryDao()
        lifecycleScope.launch {
            dao.getAllMemories().collect { list ->
                binding.rvMemories.adapter = MemoryAdapter(list) { item ->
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

        class ViewHolder(val binding: ItemMemoryBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemMemoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ViewHolder(binding)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.binding.ivCardBg.setImageURI(Uri.parse(item.photoUri))
            holder.binding.tvCardDays.text = item.getDaysSince().toString()
            holder.binding.tvCardTitle.text = item.title
            val fmt = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
            holder.binding.tvCardDate.text = fmt.format(Date(item.eventDateMillis))
            holder.itemView.setOnClickListener { onClick(item) }
        }
    }
}