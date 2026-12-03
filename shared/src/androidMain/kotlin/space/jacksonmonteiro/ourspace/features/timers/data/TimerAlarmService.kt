package space.jacksonmonteiro.ourspace.features.timers.data

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.*
import space.jacksonmonteiro.ourspace.features.timers.domain.Timer

/** Mantém o áudio de alarme sob controle do sistema e oferece uma ação de parada. */
class TimerAlarmService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val active = mutableMapOf<String, Timer>()
    private var player: MediaPlayer? = null
    private var inFlight = 0
    private var latestStart = 0
    private val repository by lazy { AndroidTimers.get(this) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }

    override fun onCreate() {
        super.onCreate()
        ensureChannel(notifications)
        scope.launch {
            repository.ringingIds.collect { refresh() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStart = startId
        inFlight++
        startForeground(NOTIFICATION, notification())
        scope.launch {
            try {
                if (intent?.action == STOP) {
                    repository.silence()
                } else {
                    val parts = intent?.data?.pathSegments.orEmpty()
                    if (parts.size == 2) {
                        val due = repository.finish(parts[0], parts[1])
                        val ids = due.map { it.id }.toSet()
                        due.filter { it.id in repository.ringingIds.value }.forEach { active[it.id] = it }
                        if (ids.isNotEmpty()) launch {
                            delay(120_000)
                            val stillActive = due.filter { active[it.id]?.runId == it.runId }.map { it.id }.toSet()
                            repository.silence(stillActive)
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w("TimerAlarm", "Falha ao processar o alarme", e)
            } finally {
                inFlight--
                refresh()
            }
        }
        return START_NOT_STICKY
    }

    /** Sincroniza a notificação e o áudio com os alertas ainda ativos. */
    private fun refresh() {
        active.keys.retainAll(repository.ringingIds.value)
        if (active.isEmpty()) {
            player?.release()
            player = null
            if (inFlight == 0 && latestStart != 0) stopSelf(latestStart)
            return
        }
        notifications.notify(NOTIFICATION, notification())
        if (player == null) startAudio()
    }

    /** Reproduz o toque padrão no canal de volume de alarmes. */
    private fun startAudio() {
        val media = MediaPlayer()
        try {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            media.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            media.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            media.setDataSource(this, uri)
            media.isLooping = true
            media.setOnPreparedListener {
                if (player === it) runCatching { it.start() }.onFailure { error ->
                    Log.w("TimerAlarm", "Falha ao iniciar o toque", error)
                }
            }
            player = media
            media.prepareAsync()
        } catch (e: Exception) {
            media.release()
            player = null
            Log.w("TimerAlarm", "Falha ao reproduzir o toque", e)
        }
    }

    /** Lista os alarmes ativos e permite encerrá-los sem desbloquear o aparelho. */
    @Suppress("DEPRECATION")
    private fun notification(): Notification {
        val stop = PendingIntent.getService(this, 0, Intent(this, javaClass).setAction(STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        val names = active.values.joinToString(", ") { it.name.ifBlank { "${it.durationMs / 1000} s" } }
        return builder.setContentTitle(if (active.isEmpty()) "Temporizadores" else "Temporizador concluído")
            .setContentText(names.ifEmpty { "Verificando alarme" })
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(Notification.BigTextStyle().bigText(names))
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Parar", stop).build())
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        player?.release()
        super.onDestroy()
    }

    internal companion object {
        const val CHANNEL = "timer_alarms"
        private const val STOP = "stop_timer_alarms"
        private const val NOTIFICATION = 6201

        /** Cria um canal visual, pois o áudio é controlado pelo serviço. */
        fun ensureChannel(manager: NotificationManager) {
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(NotificationChannel(CHANNEL, "Alarmes de temporizadores",
                    NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
            }
        }
    }
}
