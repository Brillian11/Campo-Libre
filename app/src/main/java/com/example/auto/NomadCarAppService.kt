package com.example.auto

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.CarLocation
import androidx.car.app.model.Distance
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Metadata
import androidx.car.app.model.Place
import androidx.car.app.model.PlaceListMapTemplate
import androidx.car.app.model.PlaceMarker
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.LiveNavigationSnapshot
import com.example.core.NavigationTarget
import com.example.data.db.FieldPinEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class NomadAutoState(
    val gpsFix: GpsFix? = null,
    val navigationTarget: NavigationTarget? = null,
    val liveNavSnapshot: LiveNavigationSnapshot = LiveNavigationSnapshot(),
    val pins: List<FieldPinEntity> = emptyList()
)

/**
 * Lightweight process-wide bridge sharing live GPS, active navigation, and saved waypoints
 * between MainActivity/NomadViewModel and the Android Auto CarAppService session.
 */
object NomadAutoStateHolder {
    private val _state = MutableStateFlow(NomadAutoState())
    val state: StateFlow<NomadAutoState> = _state.asStateFlow()

    var onStartNavigationRequested: ((NavigationTarget) -> Unit)? = null
    var onStopNavigationRequested: (() -> Unit)? = null

    fun update(
        gpsFix: GpsFix?,
        navigationTarget: NavigationTarget?,
        liveNavSnapshot: LiveNavigationSnapshot,
        pins: List<FieldPinEntity>
    ) {
        _state.value = NomadAutoState(
            gpsFix = gpsFix,
            navigationTarget = navigationTarget,
            liveNavSnapshot = liveNavSnapshot,
            pins = pins
        )
    }

    fun requestStartNavigation(target: NavigationTarget) {
        onStartNavigationRequested?.invoke(target)
    }

    fun requestStopNavigation() {
        onStopNavigationRequested?.invoke()
    }
}

class NomadCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = NomadCarSession()
}

private class NomadCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return NomadCarMainScreen(carContext)
    }
}

private class NomadCarMainScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val snapshot = NomadAutoStateHolder.state.value
        val activeTarget = snapshot.navigationTarget
        val liveNav = snapshot.liveNavSnapshot
        val gps = snapshot.gpsFix

        val actionStripBuilder = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { invalidate() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Open App")
                    .setOnClickListener {
                        val launch = Intent(carContext, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        runCatching { carContext.startCarApp(launch) }
                    }
                    .build()
            )

        if (activeTarget != null || liveNav.isActive) {
            val destName = liveNav.targetName.ifBlank { activeTarget?.name ?: "Destination" }
            val distText = when {
                liveNav.remainingDistanceKm > 0.01 -> "${"%.1f".format(Locale.US, liveNav.remainingDistanceKm)} km"
                gps != null && activeTarget != null -> {
                    val km = GeoMath.haversineKm(gps.latitude, gps.longitude, activeTarget.latitude, activeTarget.longitude)
                    "${"%.1f".format(Locale.US, km)} km"
                }
                else -> "Calculating…"
            }
            val listBuilder = ItemList.Builder()
                .addItem(
                    Row.Builder()
                        .setTitle(destName)
                        .addText(
                            listOfNotNull(
                                liveNav.instruction.takeIf { it.isNotBlank() },
                                "$distText${if (liveNav.etaText.isNotBlank()) " · ETA ${liveNav.etaText}" else ""}"
                            ).joinToString(" — ")
                        )
                        .setImage(
                            CarIcon.Builder(IconCompat.createWithResource(carContext, R.mipmap.ic_launcher))
                                .build()
                        )
                        .build()
                )
                .addItem(
                    Row.Builder()
                        .setTitle("Stop Navigation")
                        .addText("Clear active route on phone & vehicle")
                        .setOnClickListener {
                            NomadAutoStateHolder.requestStopNavigation()
                            invalidate()
                        }
                        .build()
                )
            return ListTemplate.Builder()
                .setTitle("Campo Libre Nav")
                .setHeaderAction(Action.APP_ICON)
                .setActionStrip(actionStripBuilder.build())
                .setSingleList(listBuilder.build())
                .build()
        }

        // Show saved waypoints on the Android Auto map template so drivers can pick a target safely
        val pins = snapshot.pins.take(6)
        if (pins.isEmpty()) {
            val emptyList = ItemList.Builder()
                .setNoItemsMessage("No saved waypoints yet. Pin a location on your phone to navigate here.")
                .build()
            return ListTemplate.Builder()
                .setTitle("Campo Libre")
                .setHeaderAction(Action.APP_ICON)
                .setActionStrip(actionStripBuilder.build())
                .setSingleList(emptyList)
                .build()
        }

        val itemList = ItemList.Builder()
        pins.forEach { pin ->
            val distanceKm = gps?.let {
                GeoMath.haversineKm(it.latitude, it.longitude, pin.latitude, pin.longitude)
            }
            val subtitle = buildString {
                if (distanceKm != null) {
                    append("${"%.1f".format(Locale.US, distanceKm)} km · ")
                }
                append(pin.category.ifBlank { "Waypoint" })
            }
            val place = Place.Builder(CarLocation.create(pin.latitude, pin.longitude))
                .setMarker(PlaceMarker.Builder().setColor(CarColor.PRIMARY).build())
                .build()
            val meta = Metadata.Builder().setPlace(place).build()
            val rowBuilder = Row.Builder()
                .setTitle(pin.name)
                .addText(subtitle)
                .setMetadata(meta)
                .setBrowsable(false)
                .setOnClickListener {
                    NomadAutoStateHolder.requestStartNavigation(
                        NavigationTarget(
                            name = pin.name,
                            latitude = pin.latitude,
                            longitude = pin.longitude,
                            subtitle = pin.category,
                            elevationM = pin.elevationM
                        )
                    )
                    invalidate()
                }
            if (distanceKm != null) {
                rowBuilder.addText(
                    android.text.SpannableString(" ").apply {
                        setSpan(
                            androidx.car.app.model.DistanceSpan.create(
                                Distance.create(distanceKm, Distance.UNIT_KILOMETERS)
                            ),
                            0,
                            1,
                            android.text.Spanned.SPAN_INCLUSIVE_INCLUSIVE
                        )
                    }
                )
            }
            itemList.addItem(rowBuilder.build())
        }

        return PlaceListMapTemplate.Builder()
            .setTitle("Campo Libre Waypoints")
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(actionStripBuilder.build())
            .setItemList(itemList.build())
            .apply {
                if (gps != null) {
                    setAnchor(Place.Builder(CarLocation.create(gps.latitude, gps.longitude)).build())
                }
            }
            .build()
    }
}
