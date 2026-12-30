package com.backcaps.delicaciasphere.ui

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.backcaps.delicaciasphere.core.Point
import com.backcaps.delicaciasphere.core.ShopArea
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

// All map drawing lives here, so Google Maps can take its place without touching the screens.

private fun Point.geo() = GeoPoint(latitude, longitude)

@Composable private fun rememberMap(): MapView {
    val context = LocalContext.current
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 4.0
        }
    }
    DisposableEffect(map) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }
    return map
}

@Composable private fun MapBox(map: MapView, modifier: Modifier, update: (MapView) -> Unit = {}) = Box(modifier.clipToBounds()) {
    if (LocalInspectionMode.current) Box(Modifier.matchParentSize().background(Color(0xFFE6EBDD)))
    else AndroidView({ map }, Modifier.matchParentSize(), update = update)
    Text("© OpenStreetMap contributors", Modifier.align(Alignment.TopStart).background(Color(0xB3FFFFFF)).padding(4.dp, 1.dp), Color.Black, fontSize = 10.sp)
}

/** A map to choose a place with. Tells the middle of the map once a finger has moved it and it stands still. */
@SuppressLint("ClickableViewAccessibility")
@Composable fun PickerMap(center: Point, zoom: Double, area: ShopArea?, moveTo: Point?, modifier: Modifier, onSettle: (Point) -> Unit) {
    val map = rememberMap()
    val settle by rememberUpdatedState(onSettle)
    LaunchedEffect(map) {
        map.controller.setZoom(zoom)
        map.controller.setCenter(center.geo())
        area?.let {
            map.overlays.add(Polygon(map).apply {
                points = Polygon.pointsAsCircle(GeoPoint(it.latitude, it.longitude), it.radiusKm * 1000)
                fillPaint.color = 0x143E66EA; outlinePaint.color = 0x803E66EA.toInt(); outlinePaint.strokeWidth = 2f
                setOnClickListener { _, _, _ -> false }
            })
        }
        var touched = false
        val tell = Runnable { if (touched) map.mapCenter.let { settle(Point(Math.round(it.latitude * 1e6) / 1e6, Math.round(it.longitude * 1e6) / 1e6)) } }
        fun later(): Boolean { map.removeCallbacks(tell); map.postDelayed(tell, 300); return false }
        map.setOnTouchListener { view, event -> if (event.action == MotionEvent.ACTION_DOWN) { touched = true; view.parent?.requestDisallowInterceptTouchEvent(true) }; false }
        map.addMapListener(object : MapListener { override fun onScroll(e: ScrollEvent?) = later(); override fun onZoom(e: ZoomEvent?) = later() })
    }
    LaunchedEffect(moveTo) { moveTo?.let { map.controller.setZoom(17.0); map.controller.setCenter(it.geo()) } }
    MapBox(map, modifier)
}

/** A map with named places on it, framed to show them all the first time. */
@Composable fun PlacesMap(places: List<Pair<String, Point>>, modifier: Modifier) {
    val map = rememberMap()
    val markers = remember { mutableMapOf<String, Marker>() }
    var framed by remember { mutableStateOf(0) }
    MapBox(map, modifier) {
        (markers.keys - places.map { p -> p.first }.toSet()).forEach { name -> map.overlays.remove(markers.remove(name)) }
        places.forEach { (name, point) ->
            markers.getOrPut(name) { Marker(map).apply { title = name; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); map.overlays.add(this) } }.position = point.geo()
        }
        map.invalidate()
    }
    LaunchedEffect(places.size) {
        if (places.isEmpty()) { map.controller.setZoom(12.0); map.controller.setCenter(GeoPoint(33.6844, 73.0479)) }
        else if (framed != places.size) {
            framed = places.size
            if (places.size == 1) { map.controller.setZoom(15.0); map.controller.setCenter(places[0].second.geo()) }
            else map.post { map.zoomToBoundingBox(BoundingBox.fromGeoPoints(places.map { it.second.geo() }).increaseByScale(1.5f), false) }
        }
    }
}
