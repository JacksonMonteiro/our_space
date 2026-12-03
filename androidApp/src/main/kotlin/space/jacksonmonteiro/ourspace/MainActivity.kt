package space.jacksonmonteiro.ourspace

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf

/** Hospeda a interface compartilhada e recebe links de convite do piloto. */
class MainActivity : ComponentActivity() {
    private val inviteStore by lazy { getSharedPreferences("pending_invite", MODE_PRIVATE) }
    private val inviteRevision = mutableStateOf(0)
    private val pendingInvite = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingInvite.value = inviteStore.getString("token", null)
        if (savedInstanceState == null && !intent.getBooleanExtra("invite_handled", false)) receiveInvite(intent)
        setContent {
            AndroidApp(
                pendingInvite.value,
                inviteRevision = inviteRevision.value,
                useEmulator = BuildConfig.FIREBASE_EMULATOR,
                emulatorHost = BuildConfig.FIREBASE_EMULATOR_HOST,
                clearInvite = { storeInvite(null) },
                saveInvite = ::storeInvite,
                shareInvite = { link ->
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                    startActivity(Intent.createChooser(share, "Compartilhar convite"))
                },
            )
        }
    }

    /** Processa links recebidos com o aplicativo aberto. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveInvite(intent)
    }

    /** Preserva o token entre reaberturas e remove a chave ao concluir o fluxo. */
    private fun storeInvite(token: String?) {
        pendingInvite.value = token
        inviteStore.edit().putString("token", token).apply()
    }

    /** Registra cada abertura de link, inclusive quando o token já está pendente. */
    private fun receiveInvite(intent: Intent) {
        val uri = intent.data ?: return
        if (intent.action != Intent.ACTION_VIEW || uri.scheme != "ourspace" || uri.host != "invite") return
        val token = uri.pathSegments.singleOrNull()?.takeIf { Regex("[A-Za-z0-9_-]{43}").matches(it) } ?: return
        intent.putExtra("invite_handled", true)
        setIntent(intent)
        storeInvite(token)
        inviteRevision.value++
    }
}
