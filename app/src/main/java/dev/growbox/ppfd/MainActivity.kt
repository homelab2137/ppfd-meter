package dev.growbox.ppfd

import android.content.Context
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import dev.growbox.ppfd.model.DEFAULT_CUSTOM_FACTOR
import dev.growbox.ppfd.model.Calibration
import dev.growbox.ppfd.model.CalibrationCheck
import dev.growbox.ppfd.model.LIGHT_SOURCES
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LiveReading
import dev.growbox.ppfd.model.MAX_HOURS
import dev.growbox.ppfd.model.MIN_HOURS
import dev.growbox.ppfd.model.checkCalibration
import dev.growbox.ppfd.model.isSaturated
import dev.growbox.ppfd.model.resolveLightIdx
import dev.growbox.ppfd.ui.components.AppIcons
import dev.growbox.ppfd.ui.screens.MeterScreen
import dev.growbox.ppfd.ui.screens.PlantDetailScreen
import dev.growbox.ppfd.ui.screens.PlantListScreen
import dev.growbox.ppfd.ui.screens.SettingsScreen
import dev.growbox.ppfd.ui.theme.PpfdMeterTheme
import dev.growbox.ppfd.ui.theme.ThemeMode
import kotlinx.coroutines.launch

private enum class AppTab(val label: String, val icon: ImageVector) {
    METER("Pomiar", AppIcons.Gauge),
    PLANTS("Rośliny", AppIcons.Leaf),
    SETTINGS("Ustawienia", AppIcons.Tune),
}

class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var lightSensor: Sensor? = null
    private lateinit var prefs: SharedPreferences

    private val reading = LiveReading()
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            publishReading()
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** Null means there is no fresh reading to show. */
    private var shownLux by mutableStateOf<Float?>(null)
    private var saturated by mutableStateOf(false)
    private var isFrozen by mutableStateOf(false)
    private var hasSensor by mutableStateOf(false)

    private var lightIdx by mutableIntStateOf(0)
    private var calibration by mutableStateOf<Calibration>(Calibration.None)
    private var hours by mutableIntStateOf(12)
    private var autoHours by mutableStateOf(true)
    private var selectedPlantId by mutableStateOf("monstera")
    private var selectedStageId by mutableStateOf("vegetative")
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefs = getSharedPreferences("ppfd", Context.MODE_PRIVATE)
        loadPreferences()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        hasSensor = lightSensor != null

        setContent {
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            PpfdMeterTheme(themeMode = themeMode) {
                PpfdMeterApp(
                    hasSensor = hasSensor,
                    lux = shownLux,
                    saturated = saturated,
                    isFrozen = isFrozen,
                    lightIdx = lightIdx,
                    calibration = calibration,
                    hours = hours,
                    autoHours = autoHours,
                    selectedPlantId = selectedPlantId,
                    selectedStageId = selectedStageId,
                    themeMode = themeMode,
                    onToggleFreeze = ::toggleFreeze,
                    onSelectPlantAndStage = { plant, stage ->
                        selectedPlantId = plant.id
                        if (stage != null) {
                            selectedStageId = stage.id
                        }
                        val target = plant.resolveTarget(stage?.id ?: selectedStageId)
                        if (autoHours) {
                            hours = target.hours.coerceIn(MIN_HOURS, MAX_HOURS)
                        }
                        savePlantSelection(plant.id, selectedStageId, hours)
                    },
                    onSelectStage = { stage ->
                        selectedStageId = stage.id
                        if (autoHours) {
                            hours = stage.hours.coerceIn(MIN_HOURS, MAX_HOURS)
                        }
                        savePlantSelection(selectedPlantId, stage.id, hours)
                    },
                    onChangeHours = { newHours ->
                        hours = newHours.coerceIn(MIN_HOURS, MAX_HOURS)
                        prefs.edit().putInt("hours", hours).apply()
                    },
                    onToggleAutoHours = { enabled ->
                        autoHours = enabled
                        prefs.edit().putBoolean("auto_hours", enabled).apply()
                        if (enabled) {
                            val activePlant = findPlantById(selectedPlantId) ?: PLANTS.first()
                            val target = activePlant.resolveTarget(selectedStageId)
                            hours = target.hours.coerceIn(MIN_HOURS, MAX_HOURS)
                            prefs.edit().putInt("hours", hours).apply()
                        }
                    },
                    onSelectLightSource = { idx ->
                        lightIdx = idx.coerceIn(0, LIGHT_SOURCES.lastIndex)
                        prefs.edit().putInt("light", lightIdx).apply()
                    },
                    onCheckCalibration = { reference ->
                        checkCalibration(
                            referencePpfd = reference,
                            reading = reading,
                            nowMs = SystemClock.elapsedRealtime(),
                            maximumRange = lightSensor?.maximumRange ?: 0f,
                            isFrozen = isFrozen,
                        )
                    },
                    onSaveCalibration = ::saveCalibration,
                    onResetCalibration = ::resetCalibration,
                    onSelectTheme = { mode ->
                        themeMode = mode
                        prefs.edit().putString("theme_mode", mode.key).apply()
                    },
                )
            }
        }
    }

    private fun loadPreferences() {
        calibration = Calibration.fromStored(
            factor = if (prefs.contains("custom")) prefs.getFloat("custom", 0f) else null,
            savedAtMs = if (prefs.contains("custom_date")) prefs.getLong("custom_date", 0L) else null,
        )
        lightIdx = resolveLightIdx(prefs.getInt("light", 0), calibration)
        hours = prefs.getInt("hours", 12).coerceIn(MIN_HOURS, MAX_HOURS)
        autoHours = prefs.getBoolean("auto_hours", true)
        themeMode = ThemeMode.fromKey(prefs.getString("theme_mode", null))

        val savedPlantId = prefs.getString("plant_id", null)
        selectedPlantId = if (savedPlantId != null && findPlantById(savedPlantId) != null) {
            savedPlantId
        } else if (prefs.contains("plant")) {
            val legacyIdx = prefs.getInt("plant", 0)
            LEGACY_PLANT_IDS.getOrElse(legacyIdx) { "monstera" }
        } else {
            "monstera"
        }

        val savedStageId = prefs.getString("stage_id", null)
        selectedStageId = savedStageId?.takeIf { id -> CANNABIS_STAGES.any { it.id == id } } ?: "vegetative"
    }

    private fun savePlantSelection(plantId: String, stageId: String, currentHours: Int) {
        prefs.edit()
            .putString("plant_id", plantId)
            .putString("stage_id", stageId)
            .putInt("hours", currentHours)
            .apply()
    }

    private fun saveCalibration(factor: Double) {
        val savedAt = System.currentTimeMillis()
        calibration = Calibration.Valid(factor.toFloat(), savedAt)
        lightIdx = LIGHT_SOURCES.lastIndex
        prefs.edit()
            .putFloat("custom", factor.toFloat())
            .putLong("custom_date", savedAt)
            .putInt("light", lightIdx)
            .apply()
    }

    private fun resetCalibration() {
        calibration = Calibration.None
        lightIdx = resolveLightIdx(lightIdx, calibration)
        prefs.edit()
            .remove("custom")
            .remove("custom_date")
            .putInt("light", lightIdx)
            .apply()
    }

    private fun toggleFreeze() {
        if (isFrozen) {
            isFrozen = false
            // The listener stayed registered while frozen, so the newest event is current.
            reading.restartFromLatest(SystemClock.elapsedRealtime())
            publishReading()
        } else if (shownLux != null) {
            isFrozen = true
        }
    }

    private fun publishReading() {
        if (isFrozen) return
        val lux = reading.value(SystemClock.elapsedRealtime())
        shownLux = lux
        val maximumRange = lightSensor?.maximumRange ?: 0f
        saturated = lux != null &&
            (isSaturated(lux, maximumRange) || isSaturated(reading.latest() ?: 0f, maximumRange))
    }

    override fun onResume() {
        super.onResume()
        reading.reset()
        publishReading()
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            handler.post(tick)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        handler.removeCallbacks(tick)
        reading.reset()
        publishReading()
    }

    override fun onSensorChanged(event: SensorEvent) {
        val lux = event.values.firstOrNull() ?: return
        reading.onEvent(lux, SystemClock.elapsedRealtime())
        publishReading()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

private const val TICK_MS = 100L

@Composable
private fun PpfdMeterApp(
    hasSensor: Boolean,
    lux: Float?,
    saturated: Boolean,
    isFrozen: Boolean,
    lightIdx: Int,
    calibration: Calibration,
    hours: Int,
    autoHours: Boolean,
    selectedPlantId: String,
    selectedStageId: String,
    themeMode: ThemeMode,
    onToggleFreeze: () -> Unit,
    onSelectPlantAndStage: (Plant, GrowthStage?) -> Unit,
    onSelectStage: (GrowthStage) -> Unit,
    onChangeHours: (Int) -> Unit,
    onToggleAutoHours: (Boolean) -> Unit,
    onSelectLightSource: (Int) -> Unit,
    onCheckCalibration: (Double?) -> CalibrationCheck,
    onSaveCalibration: (Double) -> Unit,
    onResetCalibration: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    var currentTab by remember { mutableStateOf(AppTab.METER) }
    var detailPlantId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val activePlant = remember(selectedPlantId) {
        findPlantById(selectedPlantId) ?: PLANTS.first()
    }
    val activeTarget = remember(activePlant, selectedStageId) {
        activePlant.resolveTarget(selectedStageId)
    }
    val activeLightSource = remember(lightIdx) {
        LIGHT_SOURCES.getOrElse(lightIdx) { LIGHT_SOURCES.first() }
    }
    val customFactor = (calibration as? Calibration.Valid)?.factor ?: DEFAULT_CUSTOM_FACTOR
    val effectiveFactor = remember(lightIdx, customFactor) {
        LightMeterMath.effectiveFactor(lightIdx, customFactor)
    }

    val detailPlant = remember(detailPlantId) { findPlantById(detailPlantId) }
    if (detailPlant != null) {
        BackHandler { detailPlantId = null }
        PlantDetailScreen(
            plant = detailPlant,
            initialStageId = if (detailPlant.id == activePlant.id) selectedStageId else null,
            onBack = { detailPlantId = null },
            onApplyForMeter = { plant, stage ->
                onSelectPlantAndStage(plant, stage)
                detailPlantId = null
                currentTab = AppTab.METER
            },
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val cs = MaterialTheme.colorScheme
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = cs.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = cs.surface,
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = cs.onPrimaryContainer,
                            selectedTextColor = cs.primary,
                            indicatorColor = cs.primaryContainer,
                            unselectedIconColor = cs.onSurfaceVariant,
                            unselectedTextColor = cs.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when (currentTab) {
            AppTab.METER -> MeterScreen(
                plant = activePlant,
                target = activeTarget,
                hasSensor = hasSensor,
                lux = lux,
                saturated = saturated,
                calibrationInvalid = calibration == Calibration.Invalid,
                factor = effectiveFactor,
                lightSource = activeLightSource,
                hours = hours,
                isFrozen = isFrozen,
                onToggleFreeze = onToggleFreeze,
                onSelectStage = onSelectStage,
                onSelectHours = onChangeHours,
                onOpenPlantPicker = { currentTab = AppTab.PLANTS },
                onOpenPlantDetail = { detailPlantId = activePlant.id },
                onOpenSettings = { currentTab = AppTab.SETTINGS },
                modifier = contentModifier,
            )

            AppTab.PLANTS -> PlantListScreen(
                activePlantId = activePlant.id,
                activeStageId = selectedStageId,
                onOpenDetail = { plant -> detailPlantId = plant.id },
                onSelectStageForMeter = { plant, stage ->
                    onSelectPlantAndStage(plant, stage)
                    currentTab = AppTab.METER
                },
                modifier = contentModifier,
            )

            AppTab.SETTINGS -> SettingsScreen(
                themeMode = themeMode,
                lightIdx = lightIdx,
                calibration = calibration,
                hours = hours,
                autoHours = autoHours,
                lux = lux,
                hasSensor = hasSensor,
                onSelectTheme = onSelectTheme,
                onSelectLightSource = onSelectLightSource,
                onChangeHours = onChangeHours,
                onToggleAutoHours = onToggleAutoHours,
                onCheckCalibration = onCheckCalibration,
                onSaveCalibration = onSaveCalibration,
                onResetCalibration = onResetCalibration,
                onShowMessage = { msg ->
                    scope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                modifier = contentModifier,
            )
        }
    }
}
