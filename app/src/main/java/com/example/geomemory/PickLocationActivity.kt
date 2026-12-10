package com.example.geomemory

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class PickLocationActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var mapLibreMap: MapLibreMap
    private lateinit var tvPickedAddress: TextView
    private lateinit var tvPickedCoords: TextView

    private var selectedLat: Double = -7.7956
    private var selectedLng: Double = 110.3695
    private var selectedLocationName: String = "Yogyakarta"
    private var geocodeJob: Job? = null

    companion object {
        private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        setContentView(R.layout.activity_pick_location)

        selectedLat = intent.getDoubleExtra("INIT_LAT", -7.7956)
        selectedLng = intent.getDoubleExtra("INIT_LNG", 110.3695)

        mapView = findViewById(R.id.pickMapView)
        mapView.onCreate(savedInstanceState)

        tvPickedAddress = findViewById(R.id.tvPickedAddress)
        tvPickedCoords = findViewById(R.id.tvPickedCoords)
        val etSearch = findViewById<EditText>(R.id.etSearchPlace)
        val btnSearch = findViewById<Button>(R.id.btnSearchPlace)
        val btnMyLoc = findViewById<Button>(R.id.btnMyLocation)
        val btnConfirm = findViewById<Button>(R.id.btnConfirmLocation)

        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(selectedLat, selectedLng))
                .zoom(14.0)
                .build()

            map.setStyle(Style.Builder().fromUri(STYLE_URL))

            // Baca koordinat tengah setiap kali peta berhenti digeser
            map.addOnCameraIdleListener {
                val target = map.cameraPosition.target ?: return@addOnCameraIdleListener
                selectedLat = target.latitude
                selectedLng = target.longitude
                tvPickedCoords.text = "Koordinat: %.5f, %.5f".format(selectedLat, selectedLng)
                updateAddressFromCoords(selectedLat, selectedLng)
            }
        }

        btnSearch.setOnClickListener {
            val query = etSearch.text.toString().trim()
            if (query.isNotEmpty()) searchPlace(query)
        }

        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = etSearch.text.toString().trim()
                if (query.isNotEmpty()) searchPlace(query)
                true
            } else false
        }

        btnMyLoc.setOnClickListener { moveToCurrentGps() }

        btnConfirm.setOnClickListener {
            val result = Intent().apply {
                putExtra("EXTRA_LAT", selectedLat)
                putExtra("EXTRA_LNG", selectedLng)
                putExtra("EXTRA_LOCATION_NAME", selectedLocationName)
            }
            setResult(RESULT_OK, result)
            finish()
        }
    }

    private fun moveToCurrentGps() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (loc != null && ::mapLibreMap.isInitialized) {
                mapLibreMap.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 15.0)
                )
            } else {
                Toast.makeText(this, "GPS signal not available yet", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun searchPlace(query: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            var found: LatLng? = null

            try {
                @Suppress("DEPRECATION")
                val list = Geocoder(this@PickLocationActivity, Locale.getDefault())
                    .getFromLocationName(query, 1)
                if (!list.isNullOrEmpty()) {
                    found = LatLng(list[0].latitude, list[0].longitude)
                }
            } catch (_: Exception) { }

            if (found == null) {
                try {
                    val encoded = URLEncoder.encode(query, "UTF-8")
                    val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "GeoMemoryApp/1.0")
                        connectTimeout = 5000
                        readTimeout = 5000
                    }
                    val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                    if (arr.length() > 0) {
                        val obj = arr.getJSONObject(0)
                        found = LatLng(obj.getDouble("lat"), obj.getDouble("lon"))
                    }
                } catch (_: Exception) { }
            }

            withContext(Dispatchers.Main) {
                if (found != null && ::mapLibreMap.isInitialized) {
                    mapLibreMap.animateCamera(CameraUpdateFactory.newLatLngZoom(found, 15.0))
                } else {
                    Toast.makeText(this@PickLocationActivity, "Tempat tidak ditemukan", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun updateAddressFromCoords(lat: Double, lng: Double) {
        geocodeJob?.cancel()
        geocodeJob = lifecycleScope.launch(Dispatchers.IO) {
            var areaName: String? = null

            try {
                @Suppress("DEPRECATION")
                val list = Geocoder(this@PickLocationActivity, Locale.getDefault())
                    .getFromLocation(lat, lng, 1)
                if (!list.isNullOrEmpty()) {
                    val addr = list[0]
                    areaName = listOfNotNull(addr.subLocality, addr.subAdminArea ?: addr.locality)
                        .distinct()
                        .joinToString(", ")
                }
            } catch (_: Exception) { }

            if (areaName.isNullOrBlank()) {
                try {
                    val url = URL("https://nominatim.openstreetmap.org/reverse?lat=$lat&lon=$lng&format=json")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "GeoMemoryApp/1.0")
                        connectTimeout = 5000
                        readTimeout = 5000
                    }
                    val obj = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    val addrObj = obj.optJSONObject("address")
                    if (addrObj != null) {
                        val sub = addrObj.optString("suburb").ifEmpty { addrObj.optString("village") }
                        val city = addrObj.optString("city").ifEmpty { addrObj.optString("county") }
                        areaName = listOf(sub, city).filter { it.isNotEmpty() }.joinToString(", ")
                    }
                    if (areaName.isNullOrBlank()) {
                        areaName = obj.optString("display_name").substringBefore(",")
                    }
                } catch (_: Exception) { }
            }

            withContext(Dispatchers.Main) {
                selectedLocationName = areaName?.ifBlank { "Lokasi Terpilih" } ?: "Lokasi Terpilih"
                tvPickedAddress.text = selectedLocationName
            }
        }
    }

    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { super.onPause(); mapView.onPause() }
    override fun onStop() { super.onStop(); mapView.onStop() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); mapView.onSaveInstanceState(outState) }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
    override fun onDestroy() { super.onDestroy(); mapView.onDestroy() }
}