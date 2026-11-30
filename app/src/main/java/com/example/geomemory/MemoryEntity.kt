package com.example.geomemory

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.concurrent.TimeUnit

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,             // Contoh: "Bukit Klangon Merapi"
    val locationName: String,      // Hasil Reverse Geocoding / alamat
    val note: String,              // Catatan singkat momen
    val photoUri: String,          // URI foto dari galeri/kamera
    val latitude: Double,
    val longitude: Double,
    val eventDateMillis: Long      // Timestamp tanggal kejadian
) {
    fun getDaysSince(): Long {
        val diff = System.currentTimeMillis() - eventDateMillis
        return maxOf(0L, TimeUnit.MILLISECONDS.toDays(diff))
    }
}