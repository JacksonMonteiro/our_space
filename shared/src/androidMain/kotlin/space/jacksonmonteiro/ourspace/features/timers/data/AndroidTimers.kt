package space.jacksonmonteiro.ourspace.features.timers.data

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import space.jacksonmonteiro.ourspace.features.timers.domain.*
import java.util.UUID

/** Serializa mutações e agendamentos em um único DataStore privado da instalação. */
internal class AndroidTimers private constructor(private val context: Context) : TimerRepository {
    private val store = PreferenceDataStoreFactory.create {
        context.noBackupFilesDir.resolve("timers.preferences_pb")
    }
    private val key = stringPreferencesKey("timers")
    private val lock = Mutex()
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val ringing = MutableStateFlow<Set<String>>(emptySet())
    override val ringingIds = ringing.asStateFlow()
    override val timers = store.data.map { decode(it[key]) }

    override fun nowMs(): Long = System.currentTimeMillis()

    override fun access(): TimerAccessEnum {
        if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) return TimerAccessEnum.ExactAlarms
        TimerAlarmService.ensureChannel(notifications)
        if (!notifications.areNotificationsEnabled() || (Build.VERSION.SDK_INT >= 26 && notifications.getNotificationChannel(TimerAlarmService.CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE)
        ) return TimerAccessEnum.Notifications
        return TimerAccessEnum.Ready
    }

    /** Abre a configuração de alarme ou de notificações do app. */
    fun openSettings(access: TimerAccessEnum) {
        if (access == TimerAccessEnum.Ready) return
        val intent = when {
            access == TimerAccessEnum.ExactAlarms && Build.VERSION.SDK_INT >= 31 ->
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
            Build.VERSION.SDK_INT >= 26 -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override suspend fun perform(action: ITimerAction) {
        when (action) {
            ITimerAction.Refresh -> recover()
            ITimerAction.StopSound -> silence()
            is ITimerAction.Create -> lock.withLock {
                require(action.seconds in 1..86399)
                save(timers.first() + Timer(UUID.randomUUID().toString(), action.name.trim(), action.seconds * 1000L))
            }
            is ITimerAction.Start -> change(action.id) { timer ->
                if (timer.deadlineMs != null || access() != TimerAccessEnum.Ready) timer
                else timer.running(timer.remainingMs.takeIf { it > 0 } ?: timer.durationMs)
            }
            is ITimerAction.Pause -> change(action.id) { timer ->
                if (timer.deadlineMs == null) timer
                else timer.copy(remainingMs = timer.remainingAt(nowMs()), deadlineMs = null, runId = null)
            }
            is ITimerAction.Reset -> change(action.id) { timer ->
                if (timer.deadlineMs != null && access() == TimerAccessEnum.Ready) timer.running(timer.durationMs)
                else timer.copy(remainingMs = timer.durationMs, deadlineMs = null, runId = null)
            }
            is ITimerAction.Delete -> change(action.id) { null }
        }
    }

    /** Vincula a nova contagem a um identificador que invalida disparos anteriores. */
    private fun Timer.running(ms: Long): Timer =
        copy(remainingMs = ms, deadlineMs = nowMs() + ms, runId = UUID.randomUUID().toString())

    /** Grava a nova execução antes de agendar e restaura o estado anterior caso o Android recuse. */
    private suspend fun change(id: String, transform: (Timer) -> Timer?) = withContext(NonCancellable) {
        lock.withLock {
            val all = timers.first()
            val before = all.firstOrNull { it.id == id } ?: return@withLock
            val after = transform(before)
            if (before == after) return@withLock
            save(all.mapNotNull { if (it.id == id) after else it })
            try {
                if (after?.runId != null) schedule(after)
            } catch (e: SecurityException) {
                save(all)
                throw e
            }
            if (before.runId != null) cancel(before)
            ringing.value = ringing.value - id
        }
    }

    /** Restaura alarmes futuros e finaliza os vencidos que perderam a janela de entrega. */
    suspend fun recover(boot: Boolean = false) = lock.withLock {
        val all = timers.first()
        val now = nowMs()
        val recovered = all.map { timer ->
            val deadline = timer.deadlineMs ?: return@map timer
            if (deadline <= now && (boot || now - deadline >= DELIVERY_GRACE_MS)) {
                cancel(timer)
                timer.finished()
            } else {
                if (deadline > now && access() == TimerAccessEnum.Ready) schedule(timer)
                timer
            }
        }
        if (all != recovered) save(recovered)
    }

    /** Valida a execução que acordou o serviço e encerra todas as contagens já vencidas. */
    suspend fun finish(id: String, run: String): List<Timer> = lock.withLock {
        val all = timers.first()
        val now = nowMs()
        if (all.none { it.id == id && it.runId == run && (it.deadlineMs ?: Long.MAX_VALUE) <= now }) {
            return@withLock emptyList()
        }
        val due = all.filter { (it.deadlineMs ?: Long.MAX_VALUE) <= now }
        val ids = due.map { it.id }.toSet()
        save(all.map { if (it.id in ids) it.finished() else it })
        due.forEach(::cancel)
        if (access() != TimerAccessEnum.Ready) return@withLock emptyList()
        ringing.value = ringing.value + ids
        due
    }

    /** Remove todos os alertas ou apenas os indicados, preservando as durações salvas. */
    suspend fun silence(ids: Set<String>? = null) = lock.withLock {
        ringing.value = if (ids == null) emptySet() else ringing.value - ids
    }

    /** Representa uma contagem concluída e pronta para ser iniciada novamente. */
    private fun Timer.finished() = copy(remainingMs = 0, deadlineMs = null, runId = null)

    /** Agenda a execução atual, mesmo quando o dispositivo está ocioso. */
    private fun schedule(timer: Timer) {
        val launch = requireNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
        val show = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
        val info = AlarmManager.AlarmClockInfo(requireNotNull(timer.deadlineMs), show)
        alarms.setAlarmClock(info, requireNotNull(alarmIntent(timer)))
    }

    /** Cancela exclusivamente a execução identificada no PendingIntent. */
    private fun cancel(timer: Timer) {
        val pending = alarmIntent(timer, PendingIntent.FLAG_NO_CREATE) ?: return
        alarms.cancel(pending)
        pending.cancel()
    }

    /** Usa a URI para distinguir execuções independentemente dos extras. */
    private fun alarmIntent(timer: Timer, mode: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, TimerAlarmReceiver::class.java)
                .setAction(TimerAlarmReceiver.FIRE)
                .setData(Uri.parse("ourspace-timer://alarm/${timer.id}/${timer.runId}")),
            mode or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Atualiza a coleção em uma única edição atômica. */
    private suspend fun save(timers: List<Timer>) {
        val payload = JSONArray()
        timers.forEach { timer ->
            payload.put(JSONObject().put("id", timer.id).put("name", timer.name)
                .put("durationMs", timer.durationMs).put("remainingMs", timer.remainingMs)
                .put("deadlineMs", timer.deadlineMs).put("runId", timer.runId))
        }
        store.edit { it[key] = payload.toString() }
    }

    /** Restaura a coleção sem depender de Firebase ou da sessão. */
    private fun decode(payload: String?): List<Timer> {
        val array = JSONArray(payload ?: "[]")
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            Timer(item.getString("id"), item.getString("name"), item.getLong("durationMs"),
                item.getLong("remainingMs"), item.optLong("deadlineMs").takeIf { it > 0 },
                item.optString("runId").takeIf { it.isNotEmpty() })
        }
    }

    companion object {
        const val DELIVERY_GRACE_MS = 10_000L
        private var instance: AndroidTimers? = null

        /** Compartilha o mesmo DataStore com a UI, o receptor e o serviço. */
        @Synchronized
        fun get(context: Context): AndroidTimers = instance ?: AndroidTimers(context.applicationContext).also { instance = it }
    }
}
