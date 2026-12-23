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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import dev.growbox.ppfd.model.Calibration
import dev.growbox.ppfd.model.CalibrationCheck
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSettings
import dev.growbox.ppfd.model.LiveReading
import dev.growbox.ppfd.model.Photoperiod
import dev.growbox.ppfd.model.PrefKeys
import dev.growbox.ppfd.model.SensorRange
import dev.growbox.ppfd.model.activeLight
import dev.growbox.ppfd.model.availableLamps
import dev.growbox.ppfd.model.afterCalibration
import dev.growbox.ppfd.model.afterCalibrationRemoved
import dev.growbox.ppfd.model.afterMovedToWindow
import dev.growbox.ppfd.model.checkCalibration
import dev.growbox.ppfd.model.isSaturated
import dev.growbox.ppfd.model.loadCalibration
import dev.growbox.ppfd.model.loadLightSettings
import dev.growbox.ppfd.model.loadPhotoperiod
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
    private var sensorRange = SensorRange(0f)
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

    private var light by mutableStateOf(LightSettings())
    private var calibration by mutableStateOf<Calibration>(Calibration.None)
    private var photoperiod by mutableStateOf(Photoperiod())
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
        sensorRange = SensorRange(lightSensor?.maximumRange ?: 0f)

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
                    light = light,
                    calibration = calibration,
                    photoperiod = photoperiod,
                    selectedPlantId = selectedPlantId,
                    selectedStageId = selectedStageId,
                    themeMode = themeMode,
                    onToggleFreeze = ::toggleFreeze,
                    onSelectPlantAndStage = { plant, stage ->
                        selectedPlantId = plant.id
                        if (stage != null) {
                            selectedStageId = stage.id
                        }
                        savePlantSelection(plant.id, selectedStageId)
                    },
                    onSelectStage = { stage ->
                        selectedStageId = stage.id
                        savePlantSelection(selectedPlantId, stage.id)
                    },
                    onChangeHours = { newHours -> applyPhotoperiod(photoperiod.chosen(newHours)) },
                    onToggleAutoHours = { enabled ->
                        applyPhotoperiod(
                            photoperiod.copy(auto = enabled, manualHours = photoperiod.hours(plantHours())),
                        )
                    },
                    onSelectMode = { mode -> applyLight(light.copy(mode = mode)) },
                    onSelectLamp = { id -> applyLight(light.copy(lampId = id)) },
                    onSetWindowCalibrated = { on -> applyLight(light.copy(windowCalibrated = on)) },
                    onMoveCalibrationToWindow = ::moveCalibrationToWindow,
                    onCheckCalibration = { reference ->
                        checkCalibration(
                            referencePpfd = reference,
                            reading = reading,
                            nowMs = SystemClock.elapsedRealtime(),
                            maximumRange = sensorRange.maximum,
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

        val stored = prefs.all
        calibration = loadCalibration(stored)
        light = loadLightSettings(stored, calibration)
        photoperiod = loadPhotoperiod(stored, plantHours())
        // Written at once so the v1.1 keys are interpreted only one time.
        applyPhotoperiod(photoperiod)
        applyLight(light)
    }

    private fun plantHours(): Int =
        (findPlantById(selectedPlantId) ?: PLANTS.first()).resolveTarget(selectedStageId).hours

    private fun applyLight(settings: LightSettings) {
        light = settings
        prefs.edit()
            .putString(PrefKeys.MODE, settings.mode.key)
            .putString(PrefKeys.LAMP, settings.lampId)
            .putBoolean(PrefKeys.WINDOW_CALIBRATED, settings.windowCalibrated)
            .remove(PrefKeys.LEGACY_LIGHT)
            .apply()
    }

    private fun applyPhotoperiod(value: Photoperiod) {
        photoperiod = value
        prefs.edit()
            .putBoolean(PrefKeys.AUTO_HOURS, value.auto)
            .putInt(PrefKeys.HOURS, value.hours(plantHours()))
            .apply()
    }

    private fun savePlantSelection(plantId: String, stageId: String) {
        prefs.edit()
            .putString("plant_id", plantId)
            .putString("stage_id", stageId)
            .apply()
        // Keeps the stored hours in step with the plant while they are automatic.
        applyPhotoperiod(photoperiod)
    }

    private fun saveCalibration(factor: Double) {
        val savedAt = System.currentTimeMillis()
        calibration = Calibration.Valid(factor.toFloat(), savedAt, light.mode)
        prefs.edit()
            .putFloat(PrefKeys.CUSTOM, factor.toFloat())
            .putLong(PrefKeys.CUSTOM_DATE, savedAt)
            .putString(PrefKeys.CUSTOM_FOR, light.mode.key)
            .apply()
        applyLight(afterCalibration(light))
    }

    private fun resetCalibration() {
        calibration = Calibration.None
        prefs.edit()
            .remove(PrefKeys.CUSTOM)
            .remove(PrefKeys.CUSTOM_DATE)
            .remove(PrefKeys.CUSTOM_FOR)
            .apply()
        applyLight(afterCalibrationRemoved(light))
    }

    private fun moveCalibrationToWindow() {
        val saved = calibration as? Calibration.Valid ?: return
        calibration = saved.copy(madeFor = LightMode.WINDOW)
        prefs.edit().putString(PrefKeys.CUSTOM_FOR, LightMode.WINDOW.key).apply()
        applyLight(afterMovedToWindow(light))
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
        val maximumRange = sensorRange.maximum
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
        sensorRange.observe(lux)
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
    light: LightSettings,
    calibration: Calibration,
    photoperiod: Photoperiod,
    selectedPlantId: String,
    selectedStageId: String,
    themeMode: ThemeMode,
    onToggleFreeze: () -> Unit,
    onSelectPlantAndStage: (Plant, GrowthStage?) -> Unit,
    onSelectStage: (GrowthStage) -> Unit,
    onChangeHours: (Int) -> Unit,
    onToggleAutoHours: (Boolean) -> Unit,
    onSelectMode: (LightMode) -> Unit,
    onSelectLamp: (String) -> Unit,
    onSetWindowCalibrated: (Boolean) -> Unit,
    onMoveCalibrationToWindow: () -> Unit,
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
    val activeLightSource = activeLight(light, calibration)
    val hours = photoperiod.hours(activeTarget.hours)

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
                mode = light.mode,
                lightSource = activeLightSource,
                lamps = availableLamps(calibration),
                hours = hours,
                autoHours = photoperiod.auto,
                isFrozen = isFrozen,
                onToggleFreeze = onToggleFreeze,
                onSelectStage = onSelectStage,
                onSelectHours = onChangeHours,
                onUseAutoHours = { onToggleAutoHours(true) },
                onSelectMode = onSelectMode,
                onSelectLamp = onSelectLamp,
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
                light = light,
                calibration = calibration,
                hours = hours,
                autoHours = photoperiod.auto,
                lux = lux,
                hasSensor = hasSensor,
                onSelectTheme = onSelectTheme,
                onSelectMode = onSelectMode,
                onSelectLamp = onSelectLamp,
                onSetWindowCalibrated = onSetWindowCalibrated,
                onMoveCalibrationToWindow = onMoveCalibrationToWindow,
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
