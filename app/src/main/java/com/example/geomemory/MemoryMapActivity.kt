package com.example.geomemory

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.geomemory.R
import com.example.geomemory.AppDatabase
import com.example.geomemory.MemoryEntity
import com.example.geomemory.PhotoMarkerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

class MemoryMapActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var mapLibreMap: MapLibreMap
    private var isPhotoVisible = true

    companion object {
        private const val SOURCE_ID = "memory-source"
        private const val LAYER_ID = "memory-layer"
        private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Wajib dipanggil sebelum setContentView
        MapLibre.getInstance(this)
        setContentView(R.layout.activity_memory_map)

        mapView = findViewById(R.id.mapView)
        mapView.onCreate(savedInstanceState)

        val btnToggle = findViewById<Button>(R.id.btnTogglePhotos)
        btnToggle.setOnClickListener {
            togglePhotoVisibility(btnToggle)
        }

        mapView.getMapAsync { map ->
            mapLibreMap = map
            // Fokus awal kamera ke Yogyakarta
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(-7.7956, 110.3695))
                .zoom(11.0)
                .build()

            map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                setupPhotoLayer(style)
                observeMemories(style)
            }

            // Event klik pada pin foto
            map.addOnMapClickListener { latLng ->
                val screenPoint = map.projection.toScreenLocation(latLng)
                val features = map.queryRenderedFeatures(screenPoint, LAYER_ID)
                if (features.isNotEmpty()) {
                    val memoryId = features[0].getNumberProperty("id")?.toInt() ?: return@addOnMapClickListener true
                    val intent = Intent(this, MemoryDetailActivity::class.java)
                    intent.putExtra("MEMORY_ID", memoryId)
                    startActivity(intent)
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun setupPhotoLayer(style: Style) {
        style.addSource(GeoJsonSource(SOURCE_ID))
        val symbolLayer = SymbolLayer(LAYER_ID, SOURCE_ID).withProperties(
            iconImage(Expression.get("icon_id")),
            iconAllowOverlap(true),
            iconIgnorePlacement(true)
        )
        style.addLayer(symbolLayer)
    }

    private fun observeMemories(style: Style) {
        val dao = AppDatabase.getInstance(this).memoryDao()
        lifecycleScope.launch {
            dao.getAllMemories().collect { memories ->
                renderMemoryMarkers(style, memories)
            }
        }
    }

    private suspend fun renderMemoryMarkers(style: Style, memories: List<MemoryEntity>) {
        val features = mutableListOf<Feature>()

        withContext(Dispatchers.IO) {
            for (item in memories) {
                val iconId = "marker_${item.id}"
                val bitmap = PhotoMarkerHelper.createFramedMarker(
                    context = this@MemoryMapActivity,
                    photoUriString = item.photoUri,
                    badgeText = item.getDaysSince().toString()
                )

                withContext(Dispatchers.Main) {
                    if (style.isFullyLoaded) {
                        style.addImage(iconId, bitmap)
                    }
                }

                // Urutan GeoJSON Point: Longitude dulu, baru Latitude
                val point = Point.fromLngLat(item.longitude, item.latitude)
                val feature = Feature.fromGeometry(point).apply {
                    addNumberProperty("id", item.id)
                    addStringProperty("icon_id", iconId)
                }
                features.add(feature)
            }
        }

        val source = style.getSourceAs<GeoJsonSource>(SOURCE_ID)
        source?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    private fun togglePhotoVisibility(button: Button) {
        mapLibreMap.getStyle { style ->
            val layer = style.getLayer(LAYER_ID) ?: return@getStyle
            isPhotoVisible = !isPhotoVisible
            layer.setProperties(
                visibility(if (isPhotoVisible) Property.VISIBLE else Property.NONE)
            )
            button.text = if (isPhotoVisible) "Sembunyikan Foto Di Sekitar" else "Tampilkan Foto Di Sekitar"
        }
    }

    // Lifecycle MapView wajib diteruskan
    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { super.onPause(); mapView.onPause() }
    override fun onStop() { super.onStop(); mapView.onStop() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); mapView.onSaveInstanceState(outState) }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
    override fun onDestroy() { super.onDestroy(); mapView.onDestroy() }
}