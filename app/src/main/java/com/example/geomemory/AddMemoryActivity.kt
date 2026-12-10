package com.example.geomemory

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class AddMemoryActivity : AppCompatActivity() {

    private var selectedPhotoUri: Uri? = null
    private var selectedDateMillis: Long = System.currentTimeMillis()
    private var lat: Double = -7.7956
    private var lng: Double = 110.3695

    private lateinit var ivPreview: ImageView
    private lateinit var tvCoords: TextView
    private lateinit var etLocation: EditText

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            selectedPhotoUri = uri
            ivPreview.setImageURI(uri)
            extractGpsFromPhoto(uri)
        }
    }

    private val pickLocationLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            lat = result.data!!.getDoubleExtra("EXTRA_LAT", lat)
            lng = result.data!!.getDoubleExtra("EXTRA_LNG", lng)
            val pickedName = result.data!!.getStringExtra("EXTRA_LOCATION_NAME") ?: ""
            tvCoords.text = "Coordinate: %.5f, %.5f".format(lat, lng)
            if (pickedName.isNotEmpty()) {
                etLocation.setText(pickedName)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_memory)

        ivPreview = findViewById(R.id.ivPreview)
        tvCoords = findViewById(R.id.tvCoords)
        etLocation = findViewById(R.id.etLocation)

        val btnPickPhoto = findViewById<Button>(R.id.btnPickPhoto)
        val btnPickDate = findViewById<Button>(R.id.btnPickDate)
        val btnSave = findViewById<Button>(R.id.btnSaveMemory)
        val etTitle = findViewById<EditText>(R.id.etTitle)
        val etNote = findViewById<EditText>(R.id.etNote)

        getCurrentGpsFallback()

        btnPickPhoto.setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }

        btnPickDate.setOnClickListener {
            val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
            DatePickerDialog(this, { _, year, month, day ->
                cal.set(year, month, day)
                selectedDateMillis = cal.timeInMillis
                val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                btnPickDate.text = "Date: ${fmt.format(Date(selectedDateMillis))}"
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        btnSave.setOnClickListener {
            val title = etTitle.text.toString().trim()
            val locName = etLocation.text.toString().trim().ifEmpty { "Yogyakarta" }
            val note = etNote.text.toString().trim()
            val uriStr = selectedPhotoUri?.toString()

            if (title.isEmpty() || uriStr == null) {
                Toast.makeText(this, "Choose photos & date!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val memory = MemoryEntity(
                title = title,
                locationName = locName,
                note = note,
                photoUri = uriStr,
                latitude = lat,
                longitude = lng,
                eventDateMillis = selectedDateMillis
            )

            lifecycleScope.launch(Dispatchers.IO) {
                AppDatabase.getInstance(this@AddMemoryActivity).memoryDao().insertMemory(memory)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddMemoryActivity, "Memory added!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }

        findViewById<Button>(R.id.btnChooseLocationOnMap).setOnClickListener {
            val intent = Intent(this, PickLocationActivity::class.java).apply {
                putExtra("INIT_LAT", lat)
                putExtra("INIT_LNG", lng)
            }
            pickLocationLauncher.launch(intent)
        }
    }

    private fun extractGpsFromPhoto(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) {
                    lat = latLong[0].toDouble()
                    lng = latLong[1].toDouble()
                    tvCoords.text = "Koordinat Foto (EXIF): %.5f, %.5f".format(lat, lng)
                    reverseGeocode(lat, lng)
                } else {
                    Toast.makeText(this, "No GPS data in photo. Using current device location", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun getCurrentGpsFallback() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (loc != null) {
                lat = loc.latitude
                lng = loc.longitude
                tvCoords.text = "Koordinat GPS HP: %.5f, %.5f".format(lat, lng)
                reverseGeocode(lat, lng)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocode(latitude: Double, longitude: Double) {
        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            val list = geocoder.getFromLocation(latitude, longitude, 1)
            if (!list.isNullOrEmpty()) {
                val area = list[0].subAdminArea ?: list[0].locality ?: "Yogyakarta"
                etLocation.setText(area)
            }
        } catch (_: Exception) { }
    }
}