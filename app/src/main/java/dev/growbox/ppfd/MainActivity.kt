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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.content.edit
import dev.growbox.ppfd.model.Calibration
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSettings
import dev.growbox.ppfd.model.LONG_WAIT_MS
import dev.growbox.ppfd.model.Measurement
import dev.growbox.ppfd.model.addRecent
import dev.growbox.ppfd.model.formatOwned
import dev.growbox.ppfd.model.parseOwned
import dev.growbox.ppfd.model.withCount
import dev.growbox.ppfd.model.parseRecents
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
import dev.growbox.ppfd.ui.screens.MeterActions
import dev.growbox.ppfd.ui.screens.MeterScreen
import dev.growbox.ppfd.ui.screens.MeterState
import dev.growbox.ppfd.ui.screens.PlantPickerScreen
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
    private var hasSensor by mutableStateOf(false)

    private var light by mutableStateOf(LightSettings())
    private var calibration by mutableStateOf<Calibration>(Calibration.None)
    private var photoperiod by mutableStateOf(Photoperiod())
    private var selectedPlantId by mutableStateOf("monstera")
    private var selectedStageId by mutableStateOf(DEFAULT_STAGE_ID)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    private var measurement by mutableStateOf<Measurement>(Measurement.Idle)
    private var longWait by mutableStateOf(false)
    private var canShowNow by mutableStateOf(false)
    private var introSeen by mutableStateOf(false)
    private var helpRequested by mutableStateOf(false)
    private var detailsOpen by mutableStateOf(false)
    private var recentPlants by mutableStateOf<String?>(null)
    private var owned by mutableStateOf(emptyMap<String, Int>())
    /** Plants removed from the user's own that can still be restored, with their counts; newest last. */
    private var removed by mutableStateOf(emptyMap<String, Int>())

    private var currentTab by mutableStateOf(AppTab.METER)
    private var detailPlantId by mutableStateOf<String?>(null)
    private var pickerOpen by mutableStateOf(false)
    private var advancedOpen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefs = getSharedPreferences("ppfd", Context.MODE_PRIVATE)
        loadPreferences()
        savedInstanceState?.let(::restoreState)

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
                App()
            }
        }
    }

    @Composable
    private fun App() {
        val plant = findPlantById(selectedPlantId) ?: PLANTS.first()
        val target = plant.resolveTarget(selectedStageId)
        val lightSource = activeLight(light, calibration)
        val lamps = availableLamps(calibration)
        val hours = photoperiod.hours(target.hours)
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        // Keeps each tab's filter, search text and scroll position while it is not on screen.
        val tabStates = rememberSaveableStateHolder()

        // One message at a time, newest first. An older removal gets its own message, for its full
        // time, once the newer ones are undone or gone, so none is lost.
        val latestRemoved = removed.entries.lastOrNull()?.toPair()
        LaunchedEffect(latestRemoved) {
            val (id, count) = latestRemoved ?: return@LaunchedEffect
            val gone = findPlantById(id) ?: return@LaunchedEffect
            val result = snackbarHostState.showSnackbar(
                message = "Usunięto: ${gone.name}",
                actionLabel = "Cofnij",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) setCount(gone, count) else removed = removed - id
        }

        val detailPlant = detailPlantId?.let(::findPlantById)
        if (detailPlant != null) {
            BackHandler { closeDetail() }
            PlantDetailScreen(
                plant = detailPlant,
                initialStageId = if (detailPlant.id == plant.id) selectedStageId else null,
                count = owned[detailPlant.id] ?: 0,
                onSetCount = { setCount(detailPlant, it) },
                snackbarHostState = snackbarHostState,
                onBack = ::closeDetail,
                onApplyForMeter = { chosen, stage ->
                    selectPlant(chosen, stage)
                    detailPlantId = null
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
            bottomBar = { TabBar(currentTab, ::openTab) },
        ) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)
            when (currentTab) {
                AppTab.METER -> if (pickerOpen) {
                    BackHandler { closePicker() }
                    PlantPickerScreen(
                        activePlantId = plant.id,
                        recents = parseRecents(recentPlants),
                        nowMs = System.currentTimeMillis(),
                        owned = owned,
                        mode = light.mode,
                        lightSource = lightSource,
                        lamps = lamps,
                        onSelectMode = ::selectMode,
                        onSelectLamp = ::selectLamp,
                        onSelect = { selectPlant(it, null) },
                        onClose = ::closePicker,
                        modifier = contentModifier,
                    )
                } else {
                    BackHandler(enabled = measurement is Measurement.Waiting || helpRequested) {
                        cancelWaiting()
                        helpRequested = false
                    }
                    tabStates.SaveableStateProvider(AppTab.METER.name) {
                        MeterScreen(
                            state = MeterState(
                                plant = plant,
                                target = target,
                                hasSensor = hasSensor,
                                measurement = measurement,
                                longWait = longWait,
                                canShowNow = canShowNow,
                                calibrationInvalid = calibration == Calibration.Invalid,
                                mode = light.mode,
                                lightSource = lightSource,
                                lamps = lamps,
                                hours = hours,
                                autoHours = photoperiod.auto,
                                showInstructions = !introSeen || helpRequested,
                                detailsOpen = detailsOpen,
                            ),
                            actions = MeterActions(
                                onMeasure = ::startMeasuring,
                                onCancel = ::cancelWaiting,
                                onShowNow = ::showNow,
                                onShowInstructions = {
                                    cancelWaiting()
                                    measurement = Measurement.Idle
                                    helpRequested = true
                                },
                                onToggleDetails = { detailsOpen = !detailsOpen },
                                onSelectStage = ::selectStage,
                                onSelectHours = ::changeHours,
                                onUseAutoHours = ::useAutoHours,
                                onSelectMode = ::selectMode,
                                onSelectLamp = ::selectLamp,
                                onChangePlant = ::openPicker,
                                onNextPlant = ::openPicker,
                                onOpenPlantDetail = {
                                    cancelWaiting()
                                    detailPlantId = plant.id
                                },
                                onOpenPlants = { openTab(AppTab.PLANTS) },
                                onOpenCalibration = {
                                    advancedOpen = true
                                    // Opened for the calibration, so it starts from the top.
                                    tabStates.removeState(AppTab.SETTINGS.name)
                                    openTab(AppTab.SETTINGS)
                                },
                            ),
                            modifier = contentModifier,
                        )
                    }
                }

                AppTab.PLANTS -> {
                    BackHandler { openTab(AppTab.METER) }
                    tabStates.SaveableStateProvider(AppTab.PLANTS.name) {
                        PlantListScreen(
                            activePlantId = plant.id,
                            activeStageId = selectedStageId,
                            owned = owned,
                            onSetCount = ::setCount,
                            onOpenDetail = { detailPlantId = it.id },
                            onSelectStageForMeter = ::selectPlant,
                            modifier = contentModifier,
                        )
                    }
                }

                AppTab.SETTINGS -> {
                    BackHandler { openTab(AppTab.METER) }
                    tabStates.SaveableStateProvider(AppTab.SETTINGS.name) {
                        SettingsScreen(
                            themeMode = themeMode,
                            light = light,
                            calibration = calibration,
                            hours = hours,
                            autoHours = photoperiod.auto,
                            lux = shownLux,
                            hasSensor = hasSensor,
                            advancedOpen = advancedOpen,
                            onToggleAdvanced = { advancedOpen = !advancedOpen },
                            onSelectTheme = { mode ->
                                themeMode = mode
                                prefs.edit().putString("theme_mode", mode.key).apply()
                            },
                            onSelectMode = ::selectMode,
                            onSelectLamp = ::selectLamp,
                            onSetWindowCalibrated = { on -> applyLight(light.copy(windowCalibrated = on)) },
                            onMoveCalibrationToWindow = ::moveCalibrationToWindow,
                            onChangeHours = ::changeHours,
                            onUseAutoHours = ::useAutoHours,
                            onCheckCalibration = { reference ->
                                checkCalibration(
                                    referencePpfd = reference,
                                    reading = reading,
                                    nowMs = SystemClock.elapsedRealtime(),
                                    maximumRange = sensorRange.maximum,
                                )
                            },
                            onSaveCalibration = ::saveCalibration,
                            onResetCalibration = ::resetCalibration,
                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    private fun openTab(tab: AppTab) {
        if (tab != AppTab.METER) {
            cancelWaiting()
            pickerOpen = false
            helpRequested = false
        }
        currentTab = tab
        if (tab == AppTab.METER) dropOldResult()
    }

    private fun closeDetail() {
        detailPlantId = null
        dropOldResult()
    }

    private fun closePicker() {
        pickerOpen = false
        dropOldResult()
    }

    private fun openPicker() {
        cancelWaiting()
        pickerOpen = true
    }

    /** A result belongs to the plant it was taken for, so another choice starts over. */
    private fun selectPlant(plant: Plant, stage: GrowthStage?) {
        selectedPlantId = plant.id
        if (stage != null) selectedStageId = stage.id
        savePlantSelection(plant.id, selectedStageId)
        clearMeasurement()
        pickerOpen = false
        currentTab = AppTab.METER
    }

    private fun setCount(plant: Plant, count: Int) {
        val before = owned[plant.id]
        owned = withCount(owned, plant, count)
        removed = when {
            // Taken out first, so that it goes to the end as the newest.
            count < 1 && before != null -> removed - plant.id + (plant.id to before)
            // Marked again, so there is nothing left to undo.
            count >= 1 -> removed - plant.id
            else -> removed
        }
        prefs.edit { putString(PREF_OWNED, formatOwned(owned)) }
    }

    private fun selectStage(stage: GrowthStage) {
        selectedStageId = stage.id
        savePlantSelection(selectedPlantId, stage.id)
    }

    private fun selectMode(mode: LightMode) = applyLight(light.copy(mode = mode))

    private fun selectLamp(id: String) = applyLight(light.copy(lampId = id))

    private fun changeHours(hours: Int) = applyPhotoperiod(photoperiod.chosen(hours))

    private fun useAutoHours() =
        applyPhotoperiod(photoperiod.copy(auto = true, manualHours = photoperiod.hours(plantHours())))

    private fun startMeasuring() {
        val now = SystemClock.elapsedRealtime()
        // Stability is counted from the tap: a value that was already steady does not count.
        reading.restartFromLatest(now)
        measurement = Measurement.Waiting(now)
        longWait = false
        canShowNow = false
        detailsOpen = false
        helpRequested = false
        if (!introSeen) {
            introSeen = true
            prefs.edit { putBoolean(PREF_INTRO_SEEN, true) }
        }
    }

    private fun advanceMeasurement() {
        val waiting = measurement as? Measurement.Waiting ?: return
        val now = SystemClock.elapsedRealtime()
        val stable = reading.stableLux(now)
        if (stable != null) {
            hold(stable, early = false)
        } else {
            longWait = now - waiting.sinceMs >= LONG_WAIT_MS
            canShowNow = reading.value(now) != null
        }
    }

    private fun showNow() {
        reading.value(SystemClock.elapsedRealtime())?.let { hold(it, early = true) }
    }

    private fun hold(lux: Float, early: Boolean) {
        measurement = Measurement.Held(lux, isAtMaximum(lux), early, SystemClock.elapsedRealtime())
        recentPlants = addRecent(recentPlants, selectedPlantId, System.currentTimeMillis())
        prefs.edit { putString(PREF_RECENTS, recentPlants) }
    }

    private fun cancelWaiting() {
        if (measurement is Measurement.Waiting) measurement = Measurement.Idle
    }

    private fun clearMeasurement() {
        measurement = Measurement.Idle
        detailsOpen = false
        helpRequested = false
    }

    private fun dropOldResult() {
        val held = measurement as? Measurement.Held ?: return
        if (!held.isCurrent(SystemClock.elapsedRealtime())) clearMeasurement()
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
        selectedStageId = savedStageId?.takeIf { id -> GUIDE_STAGES.any { it.id == id } } ?: DEFAULT_STAGE_ID

        introSeen = prefs.getBoolean(PREF_INTRO_SEEN, false)
        recentPlants = prefs.getString(PREF_RECENTS, null)

        val stored = prefs.all
        owned = parseOwned(stored[PREF_OWNED] as? String)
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
        // A window reading says nothing about a lamp, and the other way round.
        if (settings.mode != light.mode) clearMeasurement()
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

    private fun publishReading() {
        val lux = reading.value(SystemClock.elapsedRealtime())
        shownLux = lux
        advanceMeasurement()
    }

    private fun isAtMaximum(lux: Float): Boolean {
        val maximumRange = sensorRange.maximum
        return isSaturated(lux, maximumRange) || isSaturated(reading.latest() ?: 0f, maximumRange)
    }

    override fun onResume() {
        super.onResume()
        dropOldResult()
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

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) cancelWaiting()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_TAB, currentTab.name)
        outState.putString(STATE_REMOVED, formatOwned(removed))
        outState.putString(STATE_DETAIL, detailPlantId)
        outState.putBoolean(STATE_PICKER, pickerOpen)
        outState.putBoolean(STATE_ADVANCED, advancedOpen)
        outState.putBoolean(STATE_DETAILS, detailsOpen)
        outState.putBoolean(STATE_HELP, helpRequested)
        when (val current = measurement) {
            is Measurement.Held -> {
                outState.putFloat(STATE_LUX, current.lux)
                outState.putBoolean(STATE_SATURATED, current.saturated)
                outState.putBoolean(STATE_EARLY, current.early)
                outState.putLong(STATE_HELD_AT, current.atMs)
            }
            // A measurement carries on through rotation, but not after the app was left.
            is Measurement.Waiting ->
                if (isChangingConfigurations) outState.putLong(STATE_WAITING_SINCE, current.sinceMs)
            Measurement.Idle -> Unit
        }
    }

    private fun restoreState(state: Bundle) {
        currentTab = AppTab.entries.firstOrNull { it.name == state.getString(STATE_TAB) } ?: AppTab.METER
        detailPlantId = state.getString(STATE_DETAIL)
        removed = parseOwned(state.getString(STATE_REMOVED))
        pickerOpen = state.getBoolean(STATE_PICKER)
        advancedOpen = state.getBoolean(STATE_ADVANCED)
        detailsOpen = state.getBoolean(STATE_DETAILS)
        helpRequested = state.getBoolean(STATE_HELP)
        measurement = when {
            state.containsKey(STATE_HELD_AT) -> Measurement.Held(
                lux = state.getFloat(STATE_LUX),
                saturated = state.getBoolean(STATE_SATURATED),
                early = state.getBoolean(STATE_EARLY),
                atMs = state.getLong(STATE_HELD_AT),
            )
            state.containsKey(STATE_WAITING_SINCE) -> Measurement.Waiting(state.getLong(STATE_WAITING_SINCE))
            else -> Measurement.Idle
        }
        dropOldResult()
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

private const val PREF_INTRO_SEEN = "intro_seen"
private const val PREF_RECENTS = "recent_plants"

private const val PREF_OWNED = "owned_plants"

private const val STATE_REMOVED = "removed"
private const val STATE_TAB = "tab"
private const val STATE_DETAIL = "detail"
private const val STATE_PICKER = "picker"
private const val STATE_ADVANCED = "advanced"
private const val STATE_DETAILS = "details"
private const val STATE_HELP = "help"
private const val STATE_LUX = "lux"
private const val STATE_SATURATED = "saturated"
private const val STATE_EARLY = "early"
private const val STATE_HELD_AT = "held_at"
private const val STATE_WAITING_SINCE = "waiting_since"

/** Tab names stay readable at any font size: their labels stop growing at 130 %. */
@Composable
private fun TabBar(current: AppTab, onSelect: (AppTab) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f)),
    ) {
        NavigationBar(containerColor = cs.surface) {
            AppTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == current,
                    onClick = { onSelect(tab) },
                    // The label under the icon already names the tab.
                    icon = { Icon(imageVector = tab.icon, contentDescription = null) },
                    label = { Text(text = tab.label, style = MaterialTheme.typography.labelMedium) },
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
    }
}
