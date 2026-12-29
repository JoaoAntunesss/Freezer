package com.example.congelador

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Ajuda (pedido enviado de dentro da app) e sinal de que a app está aberta, para o painel da AW. */
object Ajuda {
    private const val API = "https://europe-west1-aw-sites-e31c3.cloudfunctions.net/"
    private val fundo = CoroutineScope(Dispatchers.IO)
    private var sinal: Job? = null

    private val aparelho: String get() = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(40)

    /** Sem Firebase ou sem conta não há sinal: devolve null. */
    private suspend fun token(): String? =
        try { FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.aguardar()?.token } catch (e: Exception) { null }

    private suspend fun dizer(sair: Boolean) {
        val tok = token() ?: return
        try {
            val c = (URL(API + "appSinal?app=freezer&nome=" + URLEncoder.encode(aparelho, "UTF-8") + (if (sair) "&sair=1" else "")).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000; readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $tok")
            }
            try { c.responseCode } finally { c.disconnect() }
        } catch (_: Exception) {}
    }

    /** A app veio para a frente: diz já e repete de 2 em 2 minutos. */
    fun entrou() {
        sinal?.cancel()
        sinal = fundo.launch { while (isActive) { dizer(false); delay(120_000) } }
    }

    fun saiu() {
        sinal?.cancel(); sinal = null
        fundo.launch { dizer(true) }
    }

    private fun id(ctx: Context): String {
        val p = ctx.getSharedPreferences("ajuda", Context.MODE_PRIVATE)
        return p.getString("id", null) ?: java.util.UUID.randomUUID().toString().replace("-", "").take(16).also { p.edit().putString("id", it).apply() }
    }

    /** Null se correu bem; senão, o que dizer à pessoa. */
    suspend fun enviar(ctx: Context, texto: String, contacto: String): String? = withContext(Dispatchers.IO) {
        val falhou = "Não deu para enviar. Confirma a internet e tenta outra vez."
        try {
            val corpo = JSONObject().put("texto", texto).put("contacto", contacto).put("dev", id(ctx)).put(
                "diag", JSONObject().put("app", "Freezer ${BuildConfig.VERSION_NAME}").put("aparelho", aparelho).put("android", Build.VERSION.RELEASE)
            )
            val tok = token()
            val c = (URL(API + "playerSuporte?app=freezer").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 10_000; readTimeout = 20_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (tok != null) setRequestProperty("Authorization", "Bearer $tok")
            }
            try {
                c.outputStream.use { it.write(corpo.toString().toByteArray()) }
                if (c.responseCode == 200) null
                else runCatching { JSONObject(c.errorStream.bufferedReader().readText()).optString("erro") }.getOrNull()?.takeIf { it.isNotBlank() } ?: falhou
            } finally { c.disconnect() }
        } catch (e: Exception) { falhou }
    }
}

@Composable
fun AjudaDialogo(email: String?, onFechar: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var texto by rememberSaveable { mutableStateOf("") }
    var contacto by rememberSaveable { mutableStateOf(email.orEmpty()) }
    var aEnviar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var feito by remember { mutableStateOf(false) }
    AlertDialog(
        containerColor = SurfaceDark, titleContentColor = TextPrimary, textContentColor = TextSecondary,
        onDismissRequest = { if (!aEnviar) onFechar() },
        title = { Text(if (feito) "Recebido, obrigado" else "Ajuda e sugestões") },
        text = {
            if (feito) Text("Vamos ver e respondemos-te pelo contacto que deixaste.")
            else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    texto, { texto = it.take(3000); erro = null }, Modifier.fillMaxWidth(), minLines = 4, maxLines = 8,
                    label = { Text("O que aconteceu ou o que falta?") },
                )
                OutlinedTextField(
                    contacto, { contacto = it.take(120) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Email ou telemóvel para te respondermos") },
                )
                Text(
                    erro ?: "Vai junto a versão da app e o modelo do telemóvel. Nada do que tens guardado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (erro != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            if (feito) TextButton(onClick = onFechar) { Text("Fechar") }
            else TextButton(enabled = !aEnviar && texto.trim().length >= 5, onClick = {
                aEnviar = true
                scope.launch { erro = Ajuda.enviar(ctx, texto.trim(), contacto.trim()); aEnviar = false; feito = erro == null }
            }) { Text(if (aEnviar) "A enviar…" else "Enviar") }
        },
        dismissButton = { if (!feito) TextButton(enabled = !aEnviar, onClick = onFechar) { Text("Cancelar") } },
    )
}
