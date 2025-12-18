package avd.fsa.demomaplibre

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import org.maplibre.compose.expressions.dsl.offset
import avd.fsa.demomaplibre.ui.icons.Marker
import avd.fsa.demomaplibre.ui.theme.DemoMapLibreTheme
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraState
import org.maplibre.compose.camera.rememberCameraState
import org.maplibre.compose.expressions.dsl.get
import org.maplibre.compose.layers.FillLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.map.GestureOptions
import org.maplibre.compose.map.MapOptions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.OrnamentOptions
import org.maplibre.compose.material3.CompassButton
import org.maplibre.compose.material3.DisappearingCompassButton
import org.maplibre.compose.material3.ScaleBar
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.GeoJsonSource
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.style.rememberStyleState
import org.maplibre.compose.util.ClickResult
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Position
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Polygon
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DemoMapLibreTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MapScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}


@Composable
private fun MapScreen(modifier: Modifier = Modifier) {
    val cameraState =
        rememberCameraState(
            CameraPosition(
                target = avansHA,
                zoom = 12.0,
                tilt = 45.0,
                bearing = 270.0
            )
        )

    Box(modifier = modifier) {

        MaplibreMap(
            baseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty"),
            cameraState = cameraState,
            styleState = rememberStyleState(),
            onMapClick = { _, _ -> ClickResult.Pass },
            options = MapOptions(
                ornamentOptions = OrnamentOptions.AllDisabled,
                gestureOptions = GestureOptions(
                    isTiltEnabled = true,
                    isZoomEnabled = true,
                    isRotateEnabled = true,
                    isScrollEnabled = true,
                    isDoubleTapEnabled = true // zoom in (or out) by (ctrl) double tap
                ),
            )
        ) {
            // custom layers, from bottom to top (ir use Anchor values:
            CampusFillLayer()
            BuildingLayer()
        }

        // if we want to fade the map background (to highlight ornaments):
//        Box(
//            modifier = Modifier
//                .fillMaxSize()
//                .background(Color(0xFF9E9E9E).copy(alpha = 0.50f))
//        )

        OverlayOrnaments(cameraState)
    }

    AnimateInitialCamera(cameraState)
}

@Composable
private fun AnimateInitialCamera(
    cameraState: CameraState
) {
    LaunchedEffect(Unit) {
        // 1) Bereken bounds over alle buildings
        val bbox = buildingsToBoundingBox(buildings.map { it.position }) ?: return@LaunchedEffect

        // 2) Animeer camera zodat alles in beeld past (+ padding)
        cameraState.animateTo(
            boundingBox = bbox,
            padding = PaddingValues(24.dp),
            duration = 2000.milliseconds,
            tilt = 20.0
        )
    }
}

@Composable
private fun BoxScope.OverlayOrnaments(cameraState: CameraState) {
    // Use org.maplibre.compose.material3 controls/ornaments:
    ScaleBar(
        metersPerDp = cameraState.metersPerDpAtTarget,
//        zoom = cameraState.position.zoom,
        modifier = Modifier.align(Alignment.TopStart),
    )

    DisappearingCompassButton(
        cameraState = cameraState,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(16.dp),
    )
}

private val avansHA = Position(latitude = 51.58491297414899, longitude = 4.797505832424382)
private val avansLA = Position(latitude = 51.58568343253529, longitude = 4.791634926186674)
private val avansLD = Position(latitude = 51.58585008956246, longitude = 4.7946282714871895)

private data class Building(
    val position: Position,
    val name: String,
    val shortName: String,
    val description: String? = null
)

private val buildings = listOf(
    Building(avansHA, "Avans Hogeschoollaan", "HA", "In dit gebouw zit ook openX"),
    Building(avansLA, "Avans Lovensdijkstraat LA", "LA", "voltijd technische studies"),
    Building(avansLD, "Avans Lovensdijkstraat LD", "LD", "oa studie chemie en MNEXT")
)

private fun Building.toFeature(): Feature<Point, JsonObject> =
    Feature(
        geometry = Point(coordinates = position),
        properties = buildJsonObject {
            put("name", name)
            put("shortName", shortName)
            put("description", description)
        }
    )

private fun campusPolygonFeature(): Feature<Polygon, JsonObject> =
    Feature(
        geometry = Polygon(
            coordinates = listOf(
                listOf(
                    avansHA,
                    avansLD,
                    avansLA,
                    avansHA // close outer polygon ring
                )
            )
        ),
        properties = buildJsonObject {
            put("name", "Avans campus (demo polygon)")
        }
    )

@Composable
private fun CampusFillLayer() {
    val source: GeoJsonSource = rememberGeoJsonSource(
        data = GeoJsonData.Features(
            geoJson = FeatureCollection(features = listOf(campusPolygonFeature()))
        )
    )

    FillLayer(
        id = "campus-fill-layer",
        source = source,
        color = const(Color(0x334CAF50)),
        outlineColor = const(Color(0xFF2E7D32)),
    )
}

@Composable
private fun BuildingLayer() {
    val buildingsSource: GeoJsonSource = rememberGeoJsonSource(
        data = GeoJsonData.Features(
            geoJson = FeatureCollection(features = buildings.map { it.toFeature() })
        )
    )
    SymbolLayer(
        id = "building-symbol-layer",
        source = buildingsSource,
        iconImage = image(
            value = rememberVectorPainter(image = Marker),
            drawAsSdf = true
        ),
        iconColor = const(Color.hsv(347.27f, 1f, 0.7765f, 0.5f)),
        iconSize = const(1.5f)
    )
}

private fun buildingsToBoundingBox(positions: List<Position>): BoundingBox? {
    if (positions.isEmpty()) return null

    var minLat = Double.POSITIVE_INFINITY
    var maxLat = Double.NEGATIVE_INFINITY
    var minLon = Double.POSITIVE_INFINITY
    var maxLon = Double.NEGATIVE_INFINITY

    for (p in positions) {
        minLat = min(minLat, p.latitude)
        maxLat = max(maxLat, p.latitude)
        minLon = min(minLon, p.longitude)
        maxLon = max(maxLon, p.longitude)
    }

    return BoundingBox(
        southwest = Position(longitude = minLon, latitude = minLat),
        northeast = Position(longitude = maxLon, latitude = maxLat)
    )
}