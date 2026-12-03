package space.jacksonmonteiro.ourspace.features.timers.data

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Despacha alarmes exatos e recupera agendamentos após o boot ou concessão de acesso. */
class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            FIRE -> {
                val service = Intent(context, TimerAlarmService::class.java).setData(intent.data)
                try {
                    if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service)
                    else context.startService(service)
                } catch (e: IllegalStateException) {
                    Log.w("TimerAlarm", "O Android não iniciou o serviço de alarme", e)
                }
            }
            Intent.ACTION_BOOT_COMPLETED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        AndroidTimers.get(context).recover(boot = intent.action == Intent.ACTION_BOOT_COMPLETED)
                    } catch (e: Exception) {
                        Log.w("TimerAlarm", "Falha ao restaurar temporizadores", e)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    internal companion object {
        const val FIRE = "space.jacksonmonteiro.ourspace.TIMER_ALARM"
    }
}
