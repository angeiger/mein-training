package de.meintraining.app.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.meintraining.app.TrainingApp
import de.meintraining.app.catalog.Exercise
import de.meintraining.app.catalog.Kind
import de.meintraining.app.data.MachineSettings
import de.meintraining.app.studio.Studio
import de.meintraining.app.workout.Session
import de.meintraining.app.workout.SessionStore
import de.meintraining.app.workout.Workout
import de.meintraining.app.workout.WorkoutItem
import de.meintraining.app.workout.bringForward
import de.meintraining.app.workout.itemsOf
import de.meintraining.app.workout.setKey
import de.meintraining.app.workout.swap
import de.meintraining.app.workout.withSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A running countdown. Times are [SystemClock.elapsedRealtime] milliseconds. */
sealed interface WorkoutTimer {
    val totalMs: Long

    data class Rest(val endsAt: Long, override val totalMs: Long) : WorkoutTimer
    data class Hold(val itemId: Long, val set: Int, val endsAt: Long, override val totalMs: Long) : WorkoutTimer
    data class Cardio(
        val itemId: Long,
        val endsAt: Long,
        val remainingMs: Long,
        val running: Boolean,
        override val totalMs: Long,
    ) : WorkoutTimer
}

/**
 * The running workout. It lives as long as the app is open, not just as long as the
 * workout screen, so she can minimise it and look something up; it is also saved on
 * every change and survives the app being closed. Running timers do not survive that;
 * she just taps again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel(private val app: TrainingApp) : ViewModel() {

    private val repo = app.repository
    private val store = SessionStore(app)

    private val places: Map<String, String> =
        Studio.load(app)?.stations.orEmpty().flatMap { s -> s.exercises.map { it to s.id } }.toMap()

    private val _session = MutableStateFlow(store.load()?.takeUnless { it.isStale() })
    /** Null when no workout is running. Known at once, unlike [workout], which waits for the database. */
    val session: StateFlow<Session?> = _session.asStateFlow()

    val workout: StateFlow<Workout?> = combine(_session, repo.plans, repo.exercises) { s, plans, all ->
        val plan = plans.firstOrNull { it.id == s?.planId }
        if (s == null || plan == null) return@combine null
        val exercises = all.associateBy { it.id }
        Workout(s, plan.name, s.itemsOf(plan, exercises), exercises, places)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<Map<String, MachineSettings>> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _timer = MutableStateFlow<WorkoutTimer?>(null)
    val timer: StateFlow<WorkoutTimer?> = _timer.asStateFlow()
    private var timerJob: Job? = null

    init {
        // The plan was deleted while its workout was minimised.
        viewModelScope.launch {
            _session.map { it?.planId }.distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) emptyFlow() else repo.plan(id) }
                .collect { if (it == null) end() }
        }
    }

    fun start(planId: Long) {
        stopTimer()
        val now = System.currentTimeMillis()
        store.save(Session(planId, startedAt = now).also { _session.value = it })
    }

    /** Leaves the workout for good. */
    fun end() {
        stopTimer()
        _session.value = null
        store.save(null)
    }

    /** Forgets a workout that was minimised hours ago and never ended. */
    fun dropIfStale() {
        if (_session.value?.isStale() == true) end()
    }

    private fun Session.isStale() = System.currentTimeMillis() - touchedAt > STALE_AFTER_MS

    private fun update(change: (Session) -> Session) {
        val s = _session.value ?: return
        val new = change(s).copy(touchedAt = System.currentTimeMillis())
        _session.value = new
        store.save(new)
    }

    private val tones: ToneGenerator? by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()
    }

    private fun isDone(itemId: Long, set: Int) = _session.value?.done?.containsKey(setKey(itemId, set)) == true

    private fun doneSets(item: WorkoutItem): Int = (0 until item.setCount).count { isDone(item.id, it) }

    /** Tap on a set circle. */
    fun tapSet(item: WorkoutItem, set: Int) {
        if (isDone(item.id, set)) {
            setDone(item, set, false)
            return
        }
        when (item.exercise.kind) {
            Kind.REPS -> {
                setDone(item, set, true)
                afterSet(item)
            }
            Kind.HOLD -> startHold(item, set)
            Kind.CARDIO -> toggleCardioDone(item)
        }
    }

    private fun afterSet(item: WorkoutItem) {
        val rest = item.planned.restSeconds
        if (doneSets(item) < item.setCount && rest > 0) startRest(rest)
        else if (_timer.value is WorkoutTimer.Rest) stopTimer()
    }

    private fun startRest(seconds: Int) {
        val total = seconds * 1000L
        run(WorkoutTimer.Rest(now() + total, total), total) {
            _timer.value = null
            alert()
        }
    }

    private fun startHold(item: WorkoutItem, set: Int) {
        val total = item.item.amount * 1000L
        run(WorkoutTimer.Hold(item.id, set, now() + total, total), total) {
            _timer.value = null
            setDone(item, set, true)
            alert()
            afterSet(item)
        }
    }

    /** Start, pause or continue the countdown of a cardio exercise. */
    fun cardioStartPause(item: WorkoutItem) {
        val t = _timer.value
        if (t is WorkoutTimer.Cardio && t.itemId == item.id) {
            if (t.running) {
                timerJob?.cancel()
                _timer.value = t.copy(running = false, remainingMs = (t.endsAt - now()).coerceAtLeast(0))
            } else {
                runCardio(item, t.remainingMs, t.totalMs)
            }
        } else {
            val total = item.item.amount * 60_000L
            runCardio(item, total, total)
        }
    }

    private fun runCardio(item: WorkoutItem, remaining: Long, total: Long) {
        run(WorkoutTimer.Cardio(item.id, now() + remaining, remaining, true, total), remaining) {
            _timer.value = null
            setDone(item, 0, true)
            alert()
        }
    }

    fun toggleCardioDone(item: WorkoutItem) {
        val nowDone = !isDone(item.id, 0)
        setDone(item, 0, nowDone)
        val t = _timer.value
        if (nowDone && t is WorkoutTimer.Cardio && t.itemId == item.id) stopTimer()
    }

    fun stopTimer() {
        timerJob?.cancel()
        _timer.value = null
    }

    fun goTo(index: Int) {
        val item = workout.value?.items?.getOrNull(index) ?: return
        stopExerciseTimer()
        update { it.copy(currentId = item.id) }
    }

    /** The current machine is occupied: do [exercise] instead, only today. */
    fun swapCurrent(exercise: Exercise) {
        val item = workout.value?.current ?: return
        stopExerciseTimer()
        update { it.swap(item, exercise) }
    }

    /** The current machine is occupied: do the next exercise first and come back to it. */
    fun bringNextForward() {
        val w = workout.value ?: return
        stopExerciseTimer()
        update { w.copy(session = it).bringForward() }
    }

    /** A rest keeps running when she walks to the next machine; holds and cardio stop. */
    private fun stopExerciseTimer() {
        if (_timer.value !is WorkoutTimer.Rest) stopTimer()
    }

    fun finish() {
        stopTimer()
        update { it.copy(endedAt = System.currentTimeMillis()) }
    }

    /** Minutes from the start until "Training beenden" (or until now, while still training). */
    fun minutesSoFar(): Int {
        val s = _session.value ?: return 1
        val end = s.endedAt ?: System.currentTimeMillis()
        return ((end - s.startedAt) / 60_000).toInt().coerceAtLeast(1)
    }

    private fun run(timer: WorkoutTimer, durationMs: Long, onEnd: () -> Unit) {
        timerJob?.cancel()
        _timer.value = timer
        val end = now() + durationMs
        timerJob = viewModelScope.launch {
            // In short steps: delay() stands still while the phone sleeps, the clock does not.
            while (now() < end) delay((end - now()).coerceIn(1, 1000))
            onEnd()
        }
    }

    private fun setDone(item: WorkoutItem, set: Int, value: Boolean) =
        update { it.withSet(item, set, value) }

    /** Buzz twice and beep, so she notices in a noisy gym. */
    private fun alert() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                app.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 200, 350), -1))
        }
        runCatching { tones?.startTone(ToneGenerator.TONE_PROP_BEEP2, 500) }
    }

    override fun onCleared() {
        tones?.release()
    }

    companion object {
        private const val STALE_AFTER_MS = 6 * 60 * 60_000L

        fun now() = SystemClock.elapsedRealtime()

        val factory = viewModelFactory {
            initializer { WorkoutViewModel(this[APPLICATION_KEY] as TrainingApp) }
        }
    }
}
