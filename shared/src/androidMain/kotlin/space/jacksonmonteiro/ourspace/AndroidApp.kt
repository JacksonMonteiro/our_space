package space.jacksonmonteiro.ourspace

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.util.Log
import space.jacksonmonteiro.ourspace.features.timers.data.AndroidTimers
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.functions.FirebaseFunctions
import space.jacksonmonteiro.ourspace.features.auth.data.FirebaseAuthRepository
import space.jacksonmonteiro.ourspace.features.lists.data.FirestoreListRepository
import space.jacksonmonteiro.ourspace.features.spaces.data.FirestoreSpaceRepository

/** Entrega os adaptadores Android de Firebase e temporizadores à interface compartilhada. */
@Composable
fun AndroidApp(
    pendingInvite: String?, useEmulator: Boolean, clearInvite: () -> Unit,
    emulatorHost: String, saveInvite: (String) -> Unit, shareInvite: (String) -> Unit,
    inviteRevision: Int = 0,
) {
    val context = LocalContext.current.applicationContext
    val services = remember(useEmulator) { FirebaseServices.get(context, useEmulator, emulatorHost) }
    val timers = remember(context) { AndroidTimers.get(context) }
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            try {
                timers.recover()
                delay(AndroidTimers.DELIVERY_GRACE_MS)
                timers.recover()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("TimerAlarm", "Falha ao restaurar temporizadores", e)
            }
        }
    }
    App(services.auth, services.spaces, services.lists, pendingInvite, clearInvite, saveInvite, shareInvite,
        timers, timers::openSettings, inviteRevision)
}

/** Configura os SDKs uma vez antes de registrar os primeiros listeners. */
private class FirebaseServices(
    val auth: FirebaseAuthRepository,
    val spaces: FirestoreSpaceRepository,
    val lists: FirestoreListRepository,
) {
    companion object {
        private var current: FirebaseServices? = null

        fun get(context: Context, emulator: Boolean, emulatorHost: String): FirebaseServices = current ?: run {
            val app = if (emulator) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:123456789:android:1234567890abcdef")
                        .setApiKey("demo-ourspace-key")
                        .setProjectId("demo-ourspace")
                        .build(),
                    "ourspace-emulator",
                )
            } else FirebaseApp.getInstance()
            val auth = FirebaseAuth.getInstance(app)
            val db = FirebaseFirestore.getInstance(app)
            val functions = FirebaseFunctions.getInstance(app)
            if (emulator) {
                auth.useEmulator(emulatorHost, 9099)
                db.useEmulator(emulatorHost, 8080)
                functions.useEmulator(emulatorHost, 5001)
            }
            db.firestoreSettings = FirebaseFirestoreSettings.Builder(db.firestoreSettings)
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
            FirebaseServices(
                FirebaseAuthRepository(auth),
                FirestoreSpaceRepository(db, functions),
                FirestoreListRepository(db),
            ).also { current = it }
        }
    }
}
