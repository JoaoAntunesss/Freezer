package com.example.congelador

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import androidx.navigation.navOptions
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.Query
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// --- MODELOS DE DADOS ---
data class Arca(
    val id: String = UUID.randomUUID().toString(),
    val nome: String = "",
    val tipo: String = "Arca",
    val capacidadeLitros: Float = 0f,
    val criador: String = "",
    val membros: String = ""
)

data class ItemArca(
    val id: String = UUID.randomUUID().toString(),
    val arcaId: String = "",
    val nome: String = "",
    val quantidade: Int = 0,
    val litrosVolume: Float? = null,
    val dataValidade: Long? = null,
    val categoria: String = "Geral",
    val preco: Float? = null,
    val codigoBarras: String? = null,
    val dataRegisto: Long = System.currentTimeMillis(),
    // peso (g) ou volume (ml) de UMA embalagem; o total é × quantidade
    val pesoUnidade: Float? = null,
    val unidadePeso: String = "g",
    // foto pequena em JPEG (base64), tirada ao adicionar o artigo
    val foto: String? = null
)

data class ListaCompras(
    val id: String = UUID.randomUUID().toString(),
    val nome: String = "",
    val dataCriacao: Long = System.currentTimeMillis(),
    val criador: String = "",
    val membros: String = "",
    val concluida: Boolean = false,
    val valorGlobal: Float? = null
)

data class ItemCompra(
    val id: String = UUID.randomUUID().toString(),
    val listaId: String = "",
    val nome: String = "",
    val quantidade: String = "1",
    val comprado: Boolean = false,
    val preco: Float? = null,
    val loja: String = "Geral",
    val categoria: String = "Geral"
)

data class RegistoDesperdicio(
    val id: String = UUID.randomUUID().toString(),
    val nomeItem: String = "",
    val dataExpiracao: Long = System.currentTimeMillis(),
    val utilizador: String = ""
)

data class EmentaMensal(
    val id: String = UUID.randomUUID().toString(),
    val mesAno: String = "Outubro 2026",
    val diaMes: String = "1",
    val regimeRefeicao: String = "Almoço",
    val prato: String = "",
    val ingredientesNecessarios: String = "",
    val requerDescongelamento: Boolean = false,
    val criador: String = "",
    val membros: String = ""
)

data class Emprestimo(
    val id: String = UUID.randomUUID().toString(),
    val oQue: String = "",
    val aQuem: String = "",
    val dataEmprestimo: Long = System.currentTimeMillis(),
    val devolvido: Boolean = false,
    val criador: String = ""
)

data class HistoricoPreco(
    val id: String = UUID.randomUUID().toString(),
    val nomeProduto: String = "",
    val preco: Float = 0f,
    val loja: String = "",
    val dataRegisto: Long = System.currentTimeMillis()
)

// A chave vem do local.properties (GROQ_API_KEY=...) via BuildConfig; nunca fica no código nem no Git.
private val GROQ_API_KEY: String = BuildConfig.GROQ_API_KEY
// Os modelos antigos (llama3-8b-8192, llama-3.2-11b-vision-preview) foram desligados pelo Groq e a IA deixou de funcionar.
// Agora a app pergunta ao Groq que modelos existem e usa o primeiro desta lista que estiver disponível.
internal val MODELOS_TEXTO = listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b", "qwen/qwen3.8-27b", "qwen/qwen3.6-27b", "llama-3.1-8b-instant")
private val MODELOS_VISAO = listOf("qwen/qwen3.8-27b", "qwen/qwen3.6-27b", "meta-llama/llama-4-scout-17b-16e-instruct", "meta-llama/llama-4-maverick-17b-128e-instruct")
@Volatile private var modelosDisponiveis: Set<String>? = null

internal suspend fun escolherModelo(preferidos: List<String>): String = withContext(Dispatchers.IO) {
    val disponiveis = modelosDisponiveis ?: try {
        val conn = URL("https://api.groq.com/openai/v1/models").openConnection() as HttpURLConnection
        conn.setRequestProperty("Authorization", "Bearer $GROQ_API_KEY")
        conn.connectTimeout = 10_000; conn.readTimeout = 10_000
        val dados = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONArray("data")
        (0 until dados.length()).map { dados.getJSONObject(it).getString("id") }.toSet().also { modelosDisponiveis = it }
    } catch (_: Exception) { emptySet() }
    preferidos.firstOrNull { it in disponiveis } ?: preferidos.first()
}

/** Tira o raciocínio interno que alguns modelos devolvem (<think>...</think>). */
private fun limparResposta(texto: String): String = texto.replace(Regex("(?s)<think>.*?</think>"), "").trim()

/** Aceita "1,50" e "1.50". */
private fun numero(texto: String): Float? = texto.replace(",", ".").replace("€", "").trim().toFloatOrNull()
private const val RTDB_URL = "https://congelador-bdba6-default-rtdb.europe-west1.firebasedatabase.app"

private fun mensagemErroIa(e: Exception): String = "Não foi possível usar a IA. Verifica a ligação e tenta de novo. (${e.message})"

internal suspend fun chamarGroqApi(payload: JSONObject): String = withContext(Dispatchers.IO) {
    if (GROQ_API_KEY.isBlank()) throw IllegalStateException("Chave da IA não configurada")
    val url = URL("https://api.groq.com/openai/v1/chat/completions")
    val conn = url.openConnection() as HttpURLConnection
    conn.requestMethod = "POST"
    conn.setRequestProperty("Authorization", "Bearer $GROQ_API_KEY")
    conn.setRequestProperty("Content-Type", "application/json")
    conn.doOutput = true
    conn.connectTimeout = 15_000; conn.readTimeout = 60_000

    OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }

    val reader = if (conn.responseCode in 200..299) {
        BufferedReader(InputStreamReader(conn.inputStream))
    } else {
        BufferedReader(InputStreamReader(conn.errorStream))
    }
    val response = reader.readText()
    reader.close()

    if (conn.responseCode !in 200..299) {
        throw Exception("Erro Groq (${conn.responseCode}): $response")
    }

    val jsonResponse = JSONObject(response)
    limparResposta(jsonResponse.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content"))
}

private fun bitmapToBase64(bitmap: Bitmap): String {
    val outputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
    return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
}

private fun fimDoDiaLocal(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}

private fun inicioDoDia(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

internal fun diasAte(validade: Long): Int =
    Math.round((inicioDoDia(validade) - inicioDoDia(System.currentTimeMillis())) / 86_400_000.0).toInt()

internal fun textoValidade(dias: Int): String = when {
    dias < 0 -> "Expirado"
    dias == 0 -> "Expira hoje"
    dias == 1 -> "Expira amanhã"
    else -> "Expira em $dias dias"
}

// --- WIDGETS DECLARADOS ANTES DO USO ---
class WidgetEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Transparent)) {
                var textoNota by rememberSaveable { mutableStateOf("") }
                var grupoIdAtual by rememberSaveable { mutableStateOf<String?>(null) }
                var criadorAtual by rememberSaveable { mutableStateOf<String?>(null) }
                var membrosAtuaisStr by rememberSaveable { mutableStateOf(FirebaseAuth.getInstance().currentUser?.email ?: "") }
                val emailAtual = FirebaseAuth.getInstance().currentUser?.email
                val context = LocalContext.current

                LaunchedEffect(Unit) {
                    if (emailAtual != null) {
                        runCatching { lerMeus(FirebaseDatabase.getInstance(RTDB_URL).reference, "quadro_notas_isolado", emailAtual) }.getOrNull()
                            ?.entries?.firstOrNull()?.let { (id, nota) ->
                                grupoIdAtual = id
                                criadorAtual = nota.child("criador").getValue(String::class.java) ?: emailAtual
                                membrosAtuaisStr = nota.child("membros").getValue(String::class.java) ?: ""
                                textoNota = nota.child("texto").getValue(String::class.java) ?: ""
                            }
                    }
                }

                AlertDialog(
                    onDismissRequest = { finish() },
                    containerColor = SurfaceDark,
                    title = { Text("Quadro de Notas", color = TextPrimary, fontWeight = FontWeight.Bold) },
                    text = {
                        OutlinedTextField(
                            value = textoNota,
                            onValueChange = { textoNota = it },
                            modifier = Modifier.fillMaxWidth().height(150.dp),
                            shape = RoundedCornerShape(12.dp)
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (emailAtual != null) {
                                    val grupoId = grupoIdAtual ?: "nota_${emailAtual.replace(".", "_")}"
                                    val dados = mapOf("criador" to (criadorAtual ?: emailAtual), "membros" to membrosAtuaisStr.ifBlank { emailAtual }, "texto" to textoNota)
                                    FirebaseDatabase.getInstance(RTDB_URL).reference.child("quadro_notas_isolado").child(grupoId).setValue(dados)
                                        .addOnSuccessListener {
                                            val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
                                            prefs.edit().putString("nota_widget", textoNota.ifBlank { "Sem notas. Clica para adicionar!" }).apply()

                                            val intent = Intent(context, QuadroNotasWidget::class.java).apply {
                                                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                                            }
                                            context.sendBroadcast(intent)
                                            finish()
                                        }
                                } else {
                                    finish()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentStart)
                        ) { Text("Gravar", color = Color.White) }
                    },
                    dismissButton = {
                        TextButton(onClick = { finish() }) { Text("Cancelar", color = Color.Gray) }
                    }
                )
            }
        }
    }
}

class QuadroNotasWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
            val nota = prefs.getString("nota_widget", "Clica para adicionar recado...") ?: ""

            val views = RemoteViews(context.packageName, R.layout.widget_notas_layout).apply {
                setTextViewText(R.id.widgetNotaText, nota)

                val intentEdit = Intent(context, WidgetEditActivity::class.java)
                val pendingIntentEdit = android.app.PendingIntent.getActivity(
                    context, 0, intentEdit,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widgetNotaLayout, pendingIntentEdit)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, QuadroNotasWidget::class.java))
            onUpdate(context, appWidgetManager, ids)
        }
    }
}

class ListaComprasWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_compras_layout).apply {
                val intentService = Intent(context, FreezerWidgetService::class.java)
                setRemoteAdapter(R.id.widgetListView, intentService)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, ListaComprasWidget::class.java))
            appWidgetManager.notifyAppWidgetViewDataChanged(ids, R.id.widgetListView)
        }
    }
}

class FreezerWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return FreezerWidgetFactory(applicationContext)
    }
}

class FreezerWidgetFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {
    private val itensList = mutableListOf<String>()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
        val pendentes = prefs.getStringSet("widget_compras_list", setOf()) ?: setOf()

        itensList.clear()
        if (pendentes.isEmpty()) {
            itensList.add("Lista Vazia! 🎉")
        } else {
            pendentes.forEach { item ->
                itensList.add("🛒 $item")
            }
        }
    }

    override fun onDestroy() { itensList.clear() }
    override fun getCount(): Int = itensList.size
    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, android.R.layout.simple_list_item_1)
        views.setTextViewText(android.R.id.text1, itensList[position])
        views.setTextColor(android.R.id.text1, android.graphics.Color.WHITE)
        return views
    }
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = true
}

// --- VIEWMODEL ---
class ArcaViewModel : ViewModel() {
    init {
        try {
            FirebaseDatabase.getInstance(RTDB_URL).setPersistenceEnabled(true)
        } catch (_: Exception) { }
    }

    private val rtdb = FirebaseDatabase.getInstance(RTDB_URL).reference
    val auth = FirebaseAuth.getInstance()

    var arcas by mutableStateOf(listOf<Arca>())
    var arcaSelecionadaIndex by mutableIntStateOf(0)
    var listaItens by mutableStateOf(listOf<ItemArca>())
    var listasCompras by mutableStateOf(listOf<ListaCompras>())
    var itensCompra by mutableStateOf(listOf<ItemCompra>())
    var desperdicios by mutableStateOf(listOf<RegistoDesperdicio>())
    var ementasMensais by mutableStateOf(listOf<EmentaMensal>())
    var emprestimos by mutableStateOf(listOf<Emprestimo>())
    var historicoPrecos by mutableStateOf(listOf<HistoricoPreco>())

    var notaPartilhada by mutableStateOf("")
    var membrosNotaAtual by mutableStateOf(listOf<String>())
    var idNotaAtual by mutableStateOf("")
    private var criadorNotaAtual = ""

    var utilizadorAtualEmail by mutableStateOf(auth.currentUser?.email)
    var diasAvisoValidade by mutableIntStateOf(7)

    var aProcessarTalao by mutableStateOf(false)
    var resultadoTalaoIa by mutableStateOf<String?>(null)
    var aGerarPrevisaoCompras by mutableStateOf(false)
    var erroIa by mutableStateOf<String?>(null)

    private var todosItens = listOf<ItemArca>()
    private val listeners = mutableListOf<Pair<Query, ValueEventListener>>()
    private val ouvintesMeus = mutableListOf<OuvinteMeus>()
    private val ouvinteItens = OuvinteArtigos(rtdb, "itens_arca", "arcaId") { l -> todosItens = l.mapNotNull { it.getValue(ItemArca::class.java) }; recalcularItens() }
    private val ouvinteCompras = OuvinteArtigos(rtdb, "itens_compra", "listaId") { l -> itensCompra = l.mapNotNull { it.getValue(ItemCompra::class.java) } }

    init {
        if (utilizadorAtualEmail != null) ouvirRealtimeDatabase()
    }

    fun carregarConfigs(context: Context) {
        val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
        diasAvisoValidade = prefs.getInt("dias_aviso", 7)
    }

    fun guardarDiasAviso(context: Context, dias: Int) {
        val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
        prefs.edit { putInt("dias_aviso", dias) }
        diasAvisoValidade = dias
    }

    fun autenticarComGoogle(idToken: String, onResult: (Boolean) -> Unit) {
        val credencial = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credencial)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    utilizadorAtualEmail = auth.currentUser?.email
                    ouvirRealtimeDatabase()
                    onResult(true)
                } else {
                    onResult(false)
                }
            }
    }

    /** Contas criadas pela AW para quem não usa conta Google. Devolve a mensagem de erro, ou null se entrou. */
    fun autenticarComUtilizador(utilizador: String, palavra: String, onResult: (String?) -> Unit) {
        val email = emailDeUtilizador(utilizador) ?: return onResult("Esse utilizador não é válido. Para contas Gmail usa o botão Continuar com o Google.")
        auth.signInWithEmailAndPassword(email, palavra).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                utilizadorAtualEmail = auth.currentUser?.email
                ouvirRealtimeDatabase()
                onResult(null)
            } else onResult(when (task.exception) {
                is com.google.firebase.FirebaseNetworkException -> "Sem ligação à internet. Tenta outra vez."
                is com.google.firebase.FirebaseTooManyRequestsException -> "Demasiadas tentativas. Espera uns minutos e tenta outra vez."
                is com.google.firebase.auth.FirebaseAuthException -> "Utilizador ou palavra-passe errados."
                else -> "Não deu para entrar. Tenta outra vez."
            })
        }
    }

    fun logout() {
        pararListeners()
        todosItens = emptyList()
        auth.signOut()
        utilizadorAtualEmail = null
        arcas = emptyList()
        listaItens = emptyList()
        listasCompras = emptyList()
        itensCompra = emptyList()
        desperdicios = emptyList()
        ementasMensais = emptyList()
        emprestimos = emptyList()
        historicoPrecos = emptyList()
        notaPartilhada = ""
        membrosNotaAtual = emptyList()
        idNotaAtual = ""
        criadorNotaAtual = ""
    }

    /** Apaga primeiro os dados e só depois o login: sem sessão, as regras já não deixam apagar nada. */
    fun apagarContaDefinitivamente(onResult: (Boolean) -> Unit) {
        val user = auth.currentUser ?: return onResult(false)
        val email = user.email ?: return onResult(false)
        // O Firebase só apaga contas com sessão recente. Vê-se antes, para não ficar sem dados e com a conta.
        val entrou = user.metadata?.lastSignInTimestamp ?: 0L
        if (System.currentTimeMillis() - entrou > 4 * 60_000L) return onResult(false)
        viewModelScope.launch {
            try {
                pararListeners()
                apagarDadosDe(email)
                user.delete().aguardar()
                logout()
                onResult(true)
            } catch (_: Exception) {
                if (auth.currentUser != null) ouvirRealtimeDatabase()
                onResult(false)
            }
        }
    }

    private suspend fun apagarDadosDe(email: String) {
        val eu = chaveEmail(email)
        val apagar = mutableMapOf<String, Any?>()
        suspend fun doMeuNo(no: String, artigos: String? = null, campo: String = "") {
            for ((id, s) in lerMeus(rtdb, no, email)) {
                val membros = s.child("membros").getValue(String::class.java) ?: ""
                if (s.child("criador").getValue(String::class.java).equals(email, true)) {
                    if (artigos != null) rtdb.child(artigos).orderByChild(campo).equalTo(id).get().aguardar().children.forEach { apagar["$artigos/${it.key}"] = null }
                    apagar["$no/$id"] = null
                    membrosDe(membros).map(::chaveEmail).filter { it.isNotEmpty() }.forEach { apagar["partilhas/$it/$no/$id"] = null }
                } else {
                    // é de outra pessoa: saio, o resto fica
                    apagar["$no/$id/membros"] = membrosDe(membros).filterNot { it.equals(email, true) }.joinToString(",")
                    if (eu.isNotEmpty()) apagar["partilhas/$eu/$no/$id"] = null
                }
            }
        }
        doMeuNo("arcas", "itens_arca", "arcaId")
        doMeuNo("listas_compras", "itens_compra", "listaId")
        doMeuNo("ementas_mensais")
        doMeuNo("quadro_notas_isolado")
        for ((no, campo) in listOf("emprestimos" to "criador", "desperdicios" to "utilizador"))
            rtdb.child(no).orderByChild(campo).equalTo(email).get().aguardar().children.forEach { apagar["$no/${it.key}"] = null }
        if (apagar.isNotEmpty()) rtdb.updateChildren(apagar).aguardar()
    }

    private fun ouvir(consulta: Query, aoMudar: (DataSnapshot) -> Unit) {
        val l = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) = aoMudar(snapshot)
            override fun onCancelled(error: DatabaseError) {}
        }
        consulta.addValueEventListener(l)
        listeners.add(consulta to l)
    }

    private fun ouvirMeus(no: String, email: String, aoMudar: (Map<String, DataSnapshot>, Boolean) -> Unit) {
        OuvinteMeus(rtdb, no, email, aoMudar).also { ouvintesMeus.add(it); it.iniciar() }
    }

    private fun pararListeners() {
        listeners.forEach { (ref, l) -> ref.removeEventListener(l) }
        listeners.clear()
        ouvintesMeus.forEach { it.parar() }
        ouvintesMeus.clear()
        ouvinteItens.parar()
        ouvinteCompras.parar()
    }

    private fun recalcularItens() {
        val meusIds = getMinhasArcas().map { it.id }.toSet()
        // Antes, um artigo fora da validade era apagado do stock automaticamente. Agora fica na lista, marcado
        // a vermelho como "Expirado", e és tu que decides: "Deitar fora" (conta como desperdício) ou continuar a usar.
        listaItens = todosItens.filter { it.arcaId in meusIds }.sortedWith(compareBy(nullsLast()) { it.dataValidade })
    }

    private fun ouvirRealtimeDatabase() {
        pararListeners()
        val meuEmail = utilizadorAtualEmail ?: return

        ouvirMeus("quadro_notas_isolado", meuEmail) { notas, completo ->
            val (id, nota) = notas.entries.firstOrNull()?.let { it.key to it.value } ?: (null to null)
            if (id != null && nota != null) {
                idNotaAtual = id
                criadorNotaAtual = nota.child("criador").getValue(String::class.java) ?: meuEmail
                notaPartilhada = nota.child("texto").getValue(String::class.java) ?: ""
                membrosNotaAtual = membrosDe(nota.child("membros").getValue(String::class.java) ?: "")
            } else if (completo) {
                val novoId = "nota_${meuEmail.replace(".", "_")}"
                idNotaAtual = novoId
                criadorNotaAtual = meuEmail
                notaPartilhada = ""
                membrosNotaAtual = listOf(meuEmail)
                rtdb.child("quadro_notas_isolado").child(novoId).setValue(mapOf("criador" to meuEmail, "membros" to meuEmail, "texto" to ""))
            }
        }
        ouvirMeus("arcas", meuEmail) { l, _ ->
            arcas = l.values.mapNotNull { it.getValue(Arca::class.java) }
            if (arcaSelecionadaIndex >= getMinhasArcas().size) arcaSelecionadaIndex = 0
            ouvinteItens.seguir(getMinhasArcas().map { it.id }.toSet())
            recalcularItens()
        }
        ouvirMeus("listas_compras", meuEmail) { l, _ ->
            listasCompras = l.values.mapNotNull { it.getValue(ListaCompras::class.java) }
            ouvinteCompras.seguir(getMinhasListas().map { it.id }.toSet())
        }
        ouvirMeus("ementas_mensais", meuEmail) { l, _ -> ementasMensais = l.values.mapNotNull { it.getValue(EmentaMensal::class.java) } }
        ouvir(rtdb.child("desperdicios").orderByChild("utilizador").equalTo(meuEmail)) { s -> desperdicios = s.children.mapNotNull { it.getValue(RegistoDesperdicio::class.java) } }
        ouvir(rtdb.child("emprestimos").orderByChild("criador").equalTo(meuEmail)) { s -> emprestimos = s.children.mapNotNull { it.getValue(Emprestimo::class.java) } }
        // preços por loja, sem nada que identifique quem os registou
        ouvir(rtdb.child("historico_precos")) { s -> historicoPrecos = s.children.mapNotNull { it.getValue(HistoricoPreco::class.java) } }
    }

    /** Dá (ou tira) a uma pessoa o acesso a um espaço, lista, ementa ou nota. */
    private fun indexarPartilha(email: String, no: String, id: String, dar: Boolean) {
        val k = chaveEmail(email)
        if (k.isNotEmpty() && id.isNotBlank()) rtdb.child("partilhas").child(k).child(no).child(id).setValue(if (dar) true else null)
    }

    /** Apaga um espaço ou lista com os artigos e as partilhas, tudo de uma vez. */
    private fun apagarComArtigos(no: String, id: String, membros: String, caminhosArtigos: List<String>) {
        val apagar = mutableMapOf<String, Any?>("$no/$id" to null)
        caminhosArtigos.forEach { apagar[it] = null }
        membrosDe(membros).map(::chaveEmail).filter { it.isNotEmpty() }.forEach { apagar["partilhas/$it/$no/$id"] = null }
        rtdb.updateChildren(apagar)
    }

    fun deitarFora(item: ItemArca) {
        val desp = RegistoDesperdicio(id = item.id, nomeItem = item.nome, dataExpiracao = item.dataValidade ?: System.currentTimeMillis(), utilizador = utilizadorAtualEmail ?: "")
        rtdb.child("desperdicios").child(desp.id).setValue(desp)
        rtdb.child("itens_arca").child(item.id).removeValue()
    }

    fun limparDesperdicios() {
        desperdicios.forEach { desp ->
            rtdb.child("desperdicios").child(desp.id).removeValue()
        }
    }

    fun gerarTextoInventario(): String {
        if (listaItens.isEmpty()) return "O inventário está vazio."
        val texto = StringBuilder("📦 *Inventário Atual - Freezer*\n\n")
        val arcasAgrupadas = listaItens.groupBy { it.arcaId }

        arcasAgrupadas.forEach { (arcaId, itens) ->
            val nomeArca = arcas.find { it.id == arcaId }?.nome ?: "Desconhecido"
            texto.append("📍 *$nomeArca*\n")
            itens.forEach { item ->
                texto.append(" • ${item.quantidade}x ${item.nome}")
                if (item.dataValidade != null) {
                    val strData = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(item.dataValidade))
                    texto.append(" (Validade: $strData)")
                }
                texto.append("\n")
            }
            texto.append("\n")
        }
        return texto.toString()
    }

    fun atualizarQuadroNotas(context: Context, novoTexto: String) {
        val meuEmail = utilizadorAtualEmail ?: return
        val targetId = idNotaAtual.ifBlank { "nota_${meuEmail.replace(".", "_")}" }
        val membrosAtuais = membrosNotaAtual.toMutableSet()
        membrosAtuais.add(meuEmail)

        val dadosNota = mapOf(
            "criador" to criadorNotaAtual.ifBlank { meuEmail },
            "membros" to membrosAtuais.joinToString(","),
            "texto" to novoTexto
        )
        rtdb.child("quadro_notas_isolado").child(targetId).setValue(dadosNota).addOnSuccessListener {
            val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
            prefs.edit().putString("nota_widget", novoTexto.ifBlank { "Sem notas. Clica para adicionar!" }).apply()

            val intent = Intent(context, QuadroNotasWidget::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            }
            context.sendBroadcast(intent)
        }
    }

    fun adicionarMembroNota(emailConvidado: String) {
        val meuEmail = utilizadorAtualEmail ?: return
        val targetId = idNotaAtual.ifBlank { "nota_${meuEmail.replace(".", "_")}" }
        val membrosAtuais = membrosNotaAtual.toMutableSet()
        membrosAtuais.add(emailConvidado.trim().lowercase())

        val dadosNota = mapOf(
            "criador" to criadorNotaAtual.ifBlank { meuEmail },
            "membros" to membrosAtuais.joinToString(","),
            "texto" to notaPartilhada
        )
        rtdb.child("quadro_notas_isolado").child(targetId).setValue(dadosNota)
        indexarPartilha(emailConvidado, "quadro_notas_isolado", targetId, true)
    }

    fun removerMembroNota(emailParaRemover: String) {
        val meuEmail = utilizadorAtualEmail ?: return
        val targetId = idNotaAtual.ifBlank { "nota_${meuEmail.replace(".", "_")}" }
        val membrosAtuais = membrosNotaAtual.toMutableList()
        membrosAtuais.remove(emailParaRemover)
        if (!membrosAtuais.contains(meuEmail)) membrosAtuais.add(meuEmail)

        val dadosNota = mapOf(
            "criador" to criadorNotaAtual.ifBlank { meuEmail },
            "membros" to membrosAtuais.joinToString(","),
            "texto" to notaPartilhada
        )
        indexarPartilha(emailParaRemover, "quadro_notas_isolado", targetId, false)
        rtdb.child("quadro_notas_isolado").child(targetId).setValue(dadosNota)
    }

    fun getMinhasArcas(): List<Arca> {
        val meuEmail = utilizadorAtualEmail ?: return emptyList()
        return arcas.filter { temAcesso(it.criador, it.membros, meuEmail) }
    }

    fun getMinhasListas(): List<ListaCompras> {
        val meuEmail = utilizadorAtualEmail ?: return emptyList()
        return listasCompras.filter { temAcesso(it.criador, it.membros, meuEmail) }
    }

    fun getMinhasEmentas(): List<EmentaMensal> {
        val meuEmail = utilizadorAtualEmail ?: return emptyList()
        return ementasMensais.filter { temAcesso(it.criador, it.membros, meuEmail) }
    }

    fun getMeusEmprestimos(): List<Emprestimo> {
        val meuEmail = utilizadorAtualEmail ?: return emptyList()
        return emprestimos.filter { it.criador == meuEmail }
    }

    fun guardarArca(arca: Arca, onResult: (Boolean) -> Unit) {
        val arcaFinal = arca.copy(criador = arca.criador.ifBlank { utilizadorAtualEmail ?: "" })
        rtdb.child("arcas").child(arcaFinal.id).setValue(arcaFinal).addOnCompleteListener { onResult(it.isSuccessful) }
    }

    fun partilharArcaIndividual(arca: Arca, emailConvidado: String) {
        val membrosAtuais = arca.membros.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        emailConvidado.trim().lowercase().let { e -> if (e.isNotBlank() && !membrosAtuais.contains(e)) membrosAtuais.add(e) }
        rtdb.child("arcas").child(arca.id).child("membros").setValue(membrosAtuais.joinToString(","))
        indexarPartilha(emailConvidado, "arcas", arca.id, true)
    }

    fun partilharLista(lista: ListaCompras, emailConvidado: String) {
        val membrosAtuais = lista.membros.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        emailConvidado.trim().lowercase().let { e -> if (e.isNotBlank() && !membrosAtuais.contains(e)) membrosAtuais.add(e) }
        rtdb.child("listas_compras").child(lista.id).child("membros").setValue(membrosAtuais.joinToString(","))
        indexarPartilha(emailConvidado, "listas_compras", lista.id, true)
    }

    fun partilharEmentaIndividual(ementa: EmentaMensal, emailConvidado: String) {
        val emailNorm = emailConvidado.trim().lowercase()
        val membrosEmenta = ementa.membros.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        if (emailNorm.isNotBlank() && !membrosEmenta.contains(emailNorm)) membrosEmenta.add(emailNorm)
        val novosMembros = membrosEmenta.joinToString(",")
        rtdb.child("ementas_mensais").child(ementa.id).child("membros").setValue(novosMembros)
        indexarPartilha(emailNorm, "ementas_mensais", ementa.id, true)
    }

    fun apagarOuSairArca(arca: Arca) {
        val meuEmail = utilizadorAtualEmail ?: return
        if (arca.criador == meuEmail) {
            apagarComArtigos("arcas", arca.id, arca.membros, todosItens.filter { it.arcaId == arca.id }.map { "itens_arca/${it.id}" })
        } else {
            val restantes = membrosDe(arca.membros).filterNot { it.equals(meuEmail, true) }
            rtdb.child("arcas").child(arca.id).child("membros").setValue(restantes.joinToString(","))
            indexarPartilha(meuEmail, "arcas", arca.id, false)
        }
    }

    fun apagarOuSairLista(lista: ListaCompras) {
        val meuEmail = utilizadorAtualEmail ?: return
        if (lista.criador == meuEmail) {
            apagarComArtigos("listas_compras", lista.id, lista.membros, itensCompra.filter { it.listaId == lista.id }.map { "itens_compra/${it.id}" })
        } else {
            val restantes = membrosDe(lista.membros).filterNot { it.equals(meuEmail, true) }
            rtdb.child("listas_compras").child(lista.id).child("membros").setValue(restantes.joinToString(","))
            indexarPartilha(meuEmail, "listas_compras", lista.id, false)
        }
    }

    fun atualizarValorGlobalLista(listaId: String, valor: Float?) {
        rtdb.child("listas_compras").child(listaId).child("valorGlobal").setValue(valor)
    }

    /** Mensagem para mostrar quando o servidor recusa gravar; sem ela o artigo desaparecia sem explicação. */
    var avisoGravar by mutableStateOf<String?>(null)

    private fun gravarArtigos(mudancas: Map<String, Any?>, oQue: String) {
        rtdb.child("itens_arca").updateChildren(mudancas).addOnFailureListener {
            avisoGravar = "Não deu para $oQue. Confirma se ainda tens acesso a este espaço, ou termina a sessão e volta a entrar."
        }.addOnSuccessListener { ouvinteItens.confirmar() }
    }

    fun adicionarItem(item: ItemArca) = gravarArtigos(mapOf(item.id to item), "guardar ${item.nome}")
    fun atualizarItemArca(item: ItemArca) = gravarArtigos(mapOf(item.id to item), "atualizar ${item.nome}")
    fun removerItem(item: ItemArca) = gravarArtigos(mapOf(item.id to null), "retirar ${item.nome}")

    /** Passa vários artigos inteiros para outro espaço, todos ou nenhum. */
    fun moverItens(itens: List<ItemArca>, destino: Arca) =
        gravarArtigos(itens.flatMap { moverArtigo(it, destino, it.quantidade) }.associateBy { it.id }, if (itens.size == 1) "mover ${itens[0].nome}" else "mover os ${itens.size} artigos")

    /** Passa [quantidade] unidades para outro espaço; o resto, se houver, fica onde estava. */
    fun moverItem(item: ItemArca, destino: Arca, quantidade: Int) =
        gravarArtigos(moverArtigo(item, destino, quantidade).associateBy { it.id }, "mover ${item.nome}")

    fun criarListaCompras(nome: String): String {
        val formatoData = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
        val nomeFinal = nome.ifBlank { "Lista de ${formatoData.format(Date())}" }
        val novaLista = ListaCompras(nome = nomeFinal, dataCriacao = System.currentTimeMillis(), criador = utilizadorAtualEmail ?: "")
        rtdb.child("listas_compras").child(novaLista.id).setValue(novaLista)
        return novaLista.id
    }

    private fun registarHistoricoColaborativo(nome: String, preco: Float?, loja: String) {
        if (preco != null && preco > 0 && loja.isNotBlank() && loja != "Geral" && nome.isNotBlank()) {
            val nomeKey = nome.trim().lowercase(Locale.getDefault()).replace("[^a-z0-9]".toRegex(), "")
            val lojaKey = loja.trim().lowercase(Locale.getDefault()).replace("[^a-z0-9]".toRegex(), "")
            val idHistorico = "${nomeKey}_${lojaKey}"
            val registo = HistoricoPreco(id = idHistorico, nomeProduto = nome.trim(), preco = preco, loja = loja.trim(), dataRegisto = System.currentTimeMillis())
            rtdb.child("historico_precos").child(idHistorico).setValue(registo)
        }
    }

    fun adicionarItemCompra(item: ItemCompra) {
        rtdb.child("itens_compra").child(item.id).setValue(item)
        registarHistoricoColaborativo(item.nome, item.preco, item.loja)
    }

    fun atualizarItemCompra(item: ItemCompra) {
        rtdb.child("itens_compra").child(item.id).setValue(item)
        registarHistoricoColaborativo(item.nome, item.preco, item.loja)
    }

    fun alternarEstadoCompra(item: ItemCompra) { rtdb.child("itens_compra").child(item.id).child("comprado").setValue(!item.comprado) }
    fun apagarCompra(item: ItemCompra) { rtdb.child("itens_compra").child(item.id).removeValue() }

    fun guardarEmentaMensal(ementa: EmentaMensal) {
        val ementaFinal = ementa.copy(criador = ementa.criador.ifBlank { utilizadorAtualEmail ?: "" })
        rtdb.child("ementas_mensais").child(ementaFinal.id).setValue(ementaFinal)
    }
    fun apagarEmentaMensal(ementa: EmentaMensal) {
        val meuEmail = utilizadorAtualEmail ?: return
        if (ementa.criador.equals(meuEmail, true)) apagarComArtigos("ementas_mensais", ementa.id, ementa.membros, emptyList())
        else {
            rtdb.child("ementas_mensais").child(ementa.id).child("membros").setValue(membrosDe(ementa.membros).filterNot { it.equals(meuEmail, true) }.joinToString(","))
            indexarPartilha(meuEmail, "ementas_mensais", ementa.id, false)
        }
    }

    fun adicionarEmprestimo(oQue: String, aQuem: String) {
        val emp = Emprestimo(oQue = oQue, aQuem = aQuem, criador = utilizadorAtualEmail ?: "")
        rtdb.child("emprestimos").child(emp.id).setValue(emp)
    }
    fun alternarEstadoEmprestimo(emp: Emprestimo) { rtdb.child("emprestimos").child(emp.id).child("devolvido").setValue(!emp.devolvido) }
    fun apagarEmprestimo(emp: Emprestimo) { rtdb.child("emprestimos").child(emp.id).removeValue() }

    fun getVolumeOcupadoNum(arcaId: String): Float {
        return listaItens.filter { it.arcaId == arcaId }.sumOf { (it.litrosVolume ?: 0f).toDouble() }.toFloat()
    }

    fun getOcupacaoAtual(arca: Arca?): Float {
        if (arca == null) return 0f
        val volumeOcupado = getVolumeOcupadoNum(arca.id)
        return if (arca.capacidadeLitros > 0) (volumeOcupado / arca.capacidadeLitros).coerceIn(0f, 1f) else 0f
    }

    fun processarVozComGemini(textoFalado: String, onPreenchido: (nome: String, qtd: Int, diasValidade: Int?, pesoPorEmbalagem: String?) -> Unit) {
        viewModelScope.launch {
            try {
                val prompt = """
                    Analisa o seguinte pedido de voz para adicionar um item: "$textoFalado".
                    Extrai o nome do produto, a quantidade de embalagens (número inteiro, padrão 1), os dias até à validade a partir de hoje (número inteiro ou null)
                    e o peso ou volume de UMA embalagem com a unidade (ex.: "400 g", "1 kg", "330 ml", ou null se não for dito).
                    Exemplo: "9 embalagens de panados de 400 gramas" → Panados | 9 | null | 400 g
                    Responde estritamente no formato: Nome | Quantidade | DiasValidade | PesoPorEmbalagem
                """.trimIndent()

                val json = JSONObject().apply {
                    put("model", escolherModelo(MODELOS_TEXTO))
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    }))
                }

                val resposta = chamarGroqApi(json)
                val partes = (resposta.lines().firstOrNull { it.contains("|") } ?: resposta).trim().split("|")
                if (partes.size >= 2) {
                    val nome = partes[0].trim()
                    val qtd = partes[1].trim().toIntOrNull() ?: 1
                    val dias = partes.getOrNull(2)?.trim()?.filter { it.isDigit() || it == '-' }?.toIntOrNull()
                    val peso = partes.getOrNull(3)?.trim()?.takeIf { it.any(Char::isDigit) }
                    onPreenchido(nome, qtd, dias, peso)
                }
            } catch (_: Exception) {
                onPreenchido(textoFalado, 1, null, null)
            }
        }
    }

    fun gerarPrevisaoComprasGemini(listaId: String) {
        aGerarPrevisaoCompras = true
        viewModelScope.launch {
            try {
                val stockAtual = listaItens.joinToString(", ") { it.nome }
                val ementas = getMinhasEmentas().joinToString("; ") { "Dia ${it.diaMes}: ${it.prato} (${it.ingredientesNecessarios})" }
                val prompt = "Com base no stock: [$stockAtual] e ementas: [$ementas], indica o que falta comprar no formato: Nome | Quantidade | Categoria"

                val json = JSONObject().apply {
                    put("model", escolherModelo(MODELOS_TEXTO))
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    }))
                }

                val resposta = chamarGroqApi(json)
                resposta.lines().forEach { linha ->
                    val partes = linha.split("|")
                    if (partes.size >= 2) {
                        val nome = partes[0].trim()
                        val qtd = partes[1].trim()
                        val cat = partes.getOrNull(2)?.trim() ?: "Geral"
                        if (nome.isNotBlank() && !nome.startsWith("-") && !nome.equals("Nome", true) && !nome.equals("Nenhum", true) && qtd != "0") adicionarItemCompra(ItemCompra(listaId = listaId, nome = nome, quantidade = qtd, categoria = cat, loja = "Sugerido por IA"))
                    }
                }
            } catch (e: Exception) {
                erroIa = mensagemErroIa(e)
            } finally { aGerarPrevisaoCompras = false }
        }
    }

    fun processarTalaoComGemini(bitmap: Bitmap, listaId: String) {
        aProcessarTalao = true
        resultadoTalaoIa = null
        viewModelScope.launch {
            try {
                val maxDim = 1600
                val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                val resizedBitmap = if (scale < 1) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true) else bitmap

                val base64Image = bitmapToBase64(resizedBitmap)

                val json = JSONObject().apply {
                    put("model", escolherModelo(MODELOS_VISAO))
                    put("temperature", 0.0)
                    put("max_tokens", 1024)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", JSONArray().apply {
                            put(JSONObject().apply {
                                put("type", "text")
                                put("text", "Analisa este talão de supermercado. Extrai estritamente os produtos, quantidades e preços unitários ou totais no formato exato por linha: Nome | Quantidade | Preço. Exemplo: Leite Meio Gordo | 2 | 1.50. Não adiciones texto introdutório, cabeçalhos ou notas.")
                            })
                            put(JSONObject().apply {
                                put("type", "image_url")
                                put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Image"))
                            })
                        })
                    }))
                }

                val resposta = chamarGroqApi(json)

                var itensAdicionados = 0
                resposta.lines().forEach { linha ->
                    val partes = linha.split("|")
                    if (partes.size >= 3) {
                        val nome = partes[0].replace("-", "").trim()
                        val qtd = partes[1].trim()
                        val preco = partes[2].replace("€", "").replace(",", ".").trim().toFloatOrNull()

                        if (nome.isNotBlank() && !nome.contains("Nome", ignoreCase = true) && !nome.contains("Produto", ignoreCase = true) && preco != null) {
                            adicionarItemCompra(
                                ItemCompra(
                                    listaId = listaId,
                                    nome = nome,
                                    quantidade = qtd,
                                    preco = preco,
                                    loja = "Supermercado (Talão)",
                                    categoria = "Geral"
                                )
                            )
                            itensAdicionados++
                        }
                    }
                }

                if (itensAdicionados == 0) {
                    erroIa = "A IA não conseguiu detetar produtos legíveis neste talão. Tenta uma foto mais iluminada."
                }
            } catch (e: Exception) {
                erroIa = "Erro no Talão IA: ${e.localizedMessage ?: "Falha desconhecida"}"
            } finally {
                aProcessarTalao = false
            }
        }
    }
}

fun verificarValidadesENotificar(context: Context, viewModel: ArcaViewModel) {
    val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
    val hojeStr = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
    val ultimaNotificacao = prefs.getString("ultima_notificacao", "")
    if (hojeStr == ultimaNotificacao) return

    val minhasArcas = viewModel.getMinhasArcas()
    val meusItens = viewModel.listaItens
    val itensFrigorificoOuDespensa = meusItens.filter { item ->
        val arca = minhasArcas.find { it.id == item.arcaId }
        arca != null
    }

    val hoje = System.currentTimeMillis()
    val limiteDias = prefs.getInt("dias_aviso", 7)
    val msLimite = limiteDias * 24L * 60 * 60 * 1000
    val aExpirar = itensFrigorificoOuDespensa.filter { it.dataValidade != null && diasAte(it.dataValidade) in 0..limiteDias }

    if (aExpirar.isNotEmpty() && mostrarNotificacaoValidade(context, aExpirar, limiteDias)) {
        prefs.edit { putString("ultima_notificacao", hojeStr) }
    }
}

@android.annotation.SuppressLint("MissingPermission")
fun mostrarNotificacaoValidade(context: Context, aExpirar: List<ItemArca>, limiteDias: Int): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return false

    val channelId = "freezer_validade_channel"
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        notificationManager.createNotificationChannel(NotificationChannel(channelId, "Validades", NotificationManager.IMPORTANCE_HIGH))
    }

    val abrirApp = android.app.PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
    )
    val detalhes = aExpirar.sortedBy { it.dataValidade }.take(6).joinToString("\n") {
        "• ${it.nome} — ${textoValidade(diasAte(it.dataValidade ?: 0L))}"
    }
    val builder = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Atenção à Validade!")
        .setContentText("Tens ${aExpirar.size} produto(s) a expirar nos próximos $limiteDias dias.")
        .setStyle(NotificationCompat.BigTextStyle().bigText(detalhes))
        .setContentIntent(abrirApp)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
    NotificationManagerCompat.from(context).notify(101, builder.build())
    return true
}

class ValidadeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val email = FirebaseAuth.getInstance().currentUser?.email ?: return Result.success()
        val prefs = applicationContext.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
        val hojeStr = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
        if (prefs.getString("ultima_notificacao", "") == hojeStr) return Result.success()

        return try {
            try { FirebaseDatabase.getInstance(RTDB_URL).setPersistenceEnabled(true) } catch (_: Exception) { }
            val db = FirebaseDatabase.getInstance(RTDB_URL).reference

            val meusIds = lerMeus(db, "arcas", email).keys
            if (meusIds.isEmpty()) return Result.success()

            val limiteDias = prefs.getInt("dias_aviso", 7)
            val aExpirar = meusIds.flatMap { id -> db.child("itens_arca").orderByChild("arcaId").equalTo(id).get().aguardar().children }
                .mapNotNull { it.getValue(ItemArca::class.java) }
                .filter { it.dataValidade != null && diasAte(it.dataValidade) in 0..limiteDias }

            if (aExpirar.isNotEmpty() && mostrarNotificacaoValidade(applicationContext, aExpirar, limiteDias)) {
                prefs.edit().putString("ultima_notificacao", hojeStr).apply()
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

fun agendarVerificacaoDiaria(context: Context) {
    val agora = Calendar.getInstance()
    val proxima = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        if (before(agora)) add(Calendar.DAY_OF_YEAR, 1)
    }
    val pedido = PeriodicWorkRequestBuilder<ValidadeWorker>(24, TimeUnit.HOURS)
        .setInitialDelay(proxima.timeInMillis - agora.timeInMillis, TimeUnit.MILLISECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("validade_diaria", ExistingPeriodicWorkPolicy.UPDATE, pedido)
}

// Paleta "gelo": fundo azul-ardósia, superfícies em camadas, um só acento (céu -> turquesa).
internal val BgDark = Color(0xFF0A0F1A)
internal val SurfaceDark = Color(0xFF121A29)
private val SurfaceHigh = Color(0xFF1A2438)
internal val AccentStart = Color(0xFF38BDF8)
private val AccentEnd = Color(0xFF2DD4BF)
internal val ErrorColor = Color(0xFFF87171)
internal val WarnColor = Color(0xFFFBBF24)
private val OkColor = Color(0xFF34D399)
internal val TextPrimary = Color(0xFFF1F5F9)
internal val TextSecondary = Color(0xFF94A3B8)
private val OutlineColor = Color(0xFF2B3A55)
internal val GlassBorder = Color.White.copy(alpha = 0.07f)
val AestheticGradient = Brush.horizontalGradient(listOf(AccentStart, AccentEnd))

private val FreezerColors = darkColorScheme(
    primary = AccentStart, onPrimary = BgDark,
    primaryContainer = AccentStart.copy(alpha = 0.18f), onPrimaryContainer = AccentStart,
    secondary = AccentEnd, onSecondary = BgDark,
    secondaryContainer = SurfaceHigh, onSecondaryContainer = TextPrimary,
    tertiary = OkColor, onTertiary = BgDark,
    background = BgDark, onBackground = TextPrimary,
    surface = SurfaceDark, onSurface = TextPrimary,
    surfaceVariant = SurfaceHigh, onSurfaceVariant = TextSecondary,
    surfaceTint = AccentStart,
    surfaceContainerLowest = BgDark, surfaceContainerLow = SurfaceDark, surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceHigh, surfaceContainerHighest = SurfaceHigh,
    outline = OutlineColor, outlineVariant = OutlineColor.copy(alpha = 0.6f),
    error = ErrorColor, onError = BgDark
)

private val FreezerShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun FreezerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = FreezerColors, shapes = FreezerShapes, content = content)
}

/** Pequeno rótulo colorido (categoria, validade...). */
@Composable
private fun Etiqueta(texto: String, cor: Color, modifier: Modifier = Modifier) {
    Surface(color = cor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Text(texto, color = cor, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
    }
}/** Estado vazio com ícone num círculo suave, título e sugestão. */
@Composable
private fun EstadoVazio(icone: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, dica: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(88.dp).clip(CircleShape).background(AccentStart.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = null, tint = AccentStart, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(titulo, color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(dica, color = TextSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Cartão de um artigo: faixa de estado, etiquetas, contador -/+ e menu. */
@Composable
private fun CartaoArtigo(item: ItemArca, expirou: Boolean, expiraBreve: Boolean, onMenos: () -> Unit, onMais: () -> Unit, onEditar: () -> Unit, onApagar: () -> Unit, onDeitarFora: () -> Unit = {}, onMover: (() -> Unit)? = null) {
    val estado = when {
        expirou -> ErrorColor
        expiraBreve -> WarnColor
        item.dataValidade != null -> OkColor
        else -> OutlineColor
    }
    var menu by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (expirou || expiraBreve) estado.copy(alpha = 0.45f) else GlassBorder)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(estado))
            if (!item.foto.isNullOrBlank()) MiniaturaFoto(item.foto, Modifier.padding(start = 10.dp).size(52.dp))
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(item.nome, fontWeight = FontWeight.SemiBold, color = TextPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Etiqueta(item.categoria, AccentStart)
                    if (item.dataValidade != null) Etiqueta(textoValidade(diasAte(item.dataValidade)), if (estado == OutlineColor) TextSecondary else estado)
                }
                val partes = mutableListOf<String>()
                textoPeso(item)?.let { partes.add(it) }
                if (item.litrosVolume != null && item.litrosVolume > 0f) partes.add("${item.litrosVolume} L")
                if (item.preco != null && item.preco > 0f) partes.add(String.format(Locale.getDefault(), "%.2f €", item.preco))
                if (item.dataValidade != null) partes.add(SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(item.dataValidade)))
                if (partes.isNotEmpty()) Text(partes.joinToString("  ·  "), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.padding(end = 2.dp).clip(RoundedCornerShape(14.dp)).background(BgDark),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onMenos, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Remove, contentDescription = "Retirar uma unidade", tint = TextSecondary, modifier = Modifier.size(18.dp)) }
                Text("${item.quantidade}", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onMais, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Add, contentDescription = "Adicionar uma unidade", tint = AccentStart, modifier = Modifier.size(18.dp)) }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Mais opções", tint = TextSecondary) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = SurfaceHigh) {
                    DropdownMenuItem(text = { Text("Editar", color = TextPrimary) }, leadingIcon = { Icon(Icons.Default.Edit, null, tint = AccentStart) }, onClick = { menu = false; onEditar() })
                    if (onMover != null) DropdownMenuItem(text = { Text("Mover para outro espaço", color = TextPrimary) }, leadingIcon = { Icon(Icons.Default.MoveToInbox, null, tint = AccentStart) }, onClick = { menu = false; onMover() })
                    if (item.dataValidade != null) DropdownMenuItem(text = { Text("Deitar fora (desperdício)", color = WarnColor) }, leadingIcon = { Icon(Icons.Default.DeleteSweep, null, tint = WarnColor) }, onClick = { menu = false; onDeitarFora() })
                    DropdownMenuItem(text = { Text("Apagar", color = ErrorColor) }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = ErrorColor) }, onClick = { menu = false; onApagar() })
                }
            }
        }
    }
}

/** Escolher vários artigos e o espaço para onde vão. */
@Composable
private fun MoverVarios(origem: Arca, artigos: List<ItemArca>, destinos: List<Arca>, onFechar: () -> Unit, onMover: (List<ItemArca>, Arca) -> Unit) {
    var marcados by remember(origem.id) { mutableStateOf(setOf<String>()) }
    var destinoId by remember(origem.id) { mutableStateOf(destinos.singleOrNull()?.id) }
    val escolhidos = artigos.filter { it.id in marcados }
    val destino = destinos.find { it.id == destinoId }
    val todos = artigos.isNotEmpty() && escolhidos.size == artigos.size
    AlertDialog(
        onDismissRequest = onFechar, containerColor = SurfaceDark,
        title = { Text("Mover de ${origem.nome}", color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Para onde?", color = TextSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    destinos.forEach { d ->
                        FilterChip(
                            selected = d.id == destinoId, onClick = { destinoId = d.id }, label = { Text(d.nome, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = BgDark, labelColor = TextPrimary)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("O quê?", color = TextSecondary)
                    TextButton(onClick = { marcados = if (todos) emptySet() else artigos.map { it.id }.toSet() }) { Text(if (todos) "Nenhum" else "Todos", color = AccentStart) }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(artigos, key = { it.id }) { a ->
                        val marcar = { marcados = if (a.id in marcados) marcados - a.id else marcados + a.id }
                        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable { marcar() }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = a.id in marcados, onCheckedChange = { marcar() }, colors = CheckboxDefaults.colors(checkedColor = AccentStart))
                            Text(if (a.quantidade > 1) "${a.quantidade} × ${a.nome}" else a.nome, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { destino?.let { onMover(escolhidos, it) } }, enabled = destino != null && escolhidos.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) {
                Text(if (escolhidos.isEmpty()) "Mover" else "Mover ${escolhidos.size}")
            }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar", color = TextSecondary) } }
    )
}

class MainActivity : ComponentActivity() {
    // muda sempre que a app volta ao ecrã (por exemplo, depois de pagar no navegador) para voltar a ver o plano
    private val retomar = mutableStateOf(0)

    override fun onStart() {
        super.onStart()
        Ajuda.entrou()
    }

    override fun onStop() {
        super.onStop()
        Ajuda.saiu()
    }

    override fun onResume() {
        super.onResume()
        retomar.value = retomar.value + 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FreezerTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    val viewModel: ArcaViewModel = viewModel()
                    if (viewModel.utilizadorAtualEmail == null) EcraLogin(viewModel)
                    else PortaoPlano(viewModel, retomar.value) { AppNavegacao(viewModel) }
                }
            }
        }
    }
}

/** "ana" ou "ana@awdigital.pt"; outros domínios entram com o Google. */
fun emailDeUtilizador(utilizador: String): String? {
    val u = utilizador.trim().lowercase().removeSuffix("@awdigital.pt")
    return if (u.matches(Regex("[a-z0-9](?:[a-z0-9._-]{0,28}[a-z0-9])?"))) "$u@awdigital.pt" else null
}

/** Fica fechada, para a maioria continuar a entrar com um toque no Google. */
@Composable
private fun EntradaUtilizador(viewModel: ArcaViewModel) {
    var aberta by rememberSaveable { mutableStateOf(false) }
    var utilizador by rememberSaveable { mutableStateOf("") }
    var palavra by remember { mutableStateOf("") }
    var ver by remember { mutableStateOf(false) }
    var aEntrar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    if (!aberta) {
        TextButton(onClick = { aberta = true }, modifier = Modifier.fillMaxWidth()) { Text("Entrar com utilizador e palavra-passe", color = TextPrimary) }
        return
    }
    val pronto = utilizador.isNotBlank() && palavra.length >= 6 && !aEntrar
    val foco = androidx.compose.ui.platform.LocalFocusManager.current
    val entrar = {
        if (pronto) {
            foco.clearFocus()
            aEntrar = true; erro = null
            viewModel.autenticarComUtilizador(utilizador, palavra) { aEntrar = false; erro = it }
        }
    }
    OutlinedTextField(
        value = utilizador, onValueChange = { utilizador = it; erro = null }, readOnly = aEntrar, singleLine = true,
        label = { Text("Utilizador", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None, keyboardType = androidx.compose.ui.text.input.KeyboardType.Email, imeAction = androidx.compose.ui.text.input.ImeAction.Next)
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = palavra, onValueChange = { palavra = it; erro = null }, readOnly = aEntrar, singleLine = true,
        label = { Text("Palavra-passe", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (ver) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
        trailingIcon = { TextButton(onClick = { ver = !ver }) { Text(if (ver) "Esconder" else "Mostrar", color = AccentStart) } },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { entrar() })
    )
    erro?.let { Spacer(modifier = Modifier.height(8.dp)); Text(it, color = ErrorColor, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth()) }
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedButton(onClick = { entrar() }, enabled = pronto, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(if (aEntrar) "A entrar…" else "Entrar", fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EcraLogin(viewModel: ArcaViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(AccentStart.copy(alpha = 0.16f), BgDark, BgDark), endY = 1400f))
    ) {
    Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).heightIn(min = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            modifier = Modifier.size(112.dp).clip(RoundedCornerShape(32.dp)).background(SurfaceDark).border(1.dp, AestheticGradient, RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = Icons.Default.AcUnit, contentDescription = "Logo", tint = AccentStart, modifier = Modifier.size(60.dp))
        }
        Spacer(modifier = Modifier.height(28.dp))
        Text("Freezer", fontWeight = FontWeight.Bold, color = TextPrimary, style = MaterialTheme.typography.displaySmall)
        Spacer(modifier = Modifier.height(8.dp))
        Text("O teu stock, sempre sob controlo.", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Etiqueta("Validades", AccentStart); Etiqueta("Compras", AccentEnd); Etiqueta("Ementas", OkColor)
        }
        Spacer(modifier = Modifier.height(56.dp))
        Button(
            onClick = {
                coroutineScope.launch {
                    try {
                        val googleIdOption = GetGoogleIdOption.Builder().setFilterByAuthorizedAccounts(false).setServerClientId("761914486599-e9ib4ppkimo74sbv7r3b93okvm2infeq.apps.googleusercontent.com").setAutoSelectEnabled(true).build()
                        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
                        val result = CredentialManager.create(context).getCredential(context, request)
                        if (result.credential is androidx.credentials.CustomCredential && result.credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                            val cred = GoogleIdTokenCredential.createFrom(result.credential.data)
                            viewModel.autenticarComGoogle(cred.idToken) { success -> if (!success) Toast.makeText(context, "Erro na autenticação.", Toast.LENGTH_SHORT).show() }
                        }
                    } catch (_: Exception) { Toast.makeText(context, "Adiciona uma conta Google ao dispositivo!", Toast.LENGTH_LONG).show() }
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent), contentPadding = PaddingValues()
        ) {
            Box(modifier = Modifier.fillMaxSize().background(AestheticGradient, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.AccountCircle, contentDescription = "Google", tint = BgDark)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continuar com o Google", fontWeight = FontWeight.Bold, color = BgDark)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        EntradaUtilizador(viewModel)
    }
    }
}

/** Ação da barra de cima, com o nome por baixo do ícone para se perceber sem ter de experimentar. */
@Composable
private fun AcaoTopo(nome: String, icone: androidx.compose.ui.graphics.vector.ImageVector, avisos: Int, onClick: () -> Unit) {
    val tamanho = with(androidx.compose.ui.platform.LocalDensity.current) { 11.dp.toSp() }
    Column(
        modifier = Modifier.size(68.dp, 52.dp).clip(RoundedCornerShape(14.dp)).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        if (avisos > 0) BadgedBox(badge = { Badge(containerColor = ErrorColor) { Text("$avisos", color = BgDark) } }) { Icon(icone, contentDescription = null, tint = AccentStart, modifier = Modifier.size(22.dp)) }
        else Icon(icone, contentDescription = null, tint = AccentStart, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(nome, color = TextSecondary, fontSize = tamanho, lineHeight = tamanho, maxLines = 1, softWrap = false)
    }
}

/** Separador da barra de baixo. O nome tem tamanho fixo para caber sempre inteiro, mesmo com a letra do telemóvel grande. */
@Composable
private fun RowScope.BotaoBarra(nome: String, icone: androidx.compose.ui.graphics.vector.ImageVector, ativo: Boolean, avisos: Int = 0, onClick: () -> Unit) {
    val cor = if (ativo) AccentStart else TextSecondary
    val tamanho = with(androidx.compose.ui.platform.LocalDensity.current) { 11.5.dp.toSp() }
    Column(
        modifier = Modifier.weight(1f).height(66.dp).clip(RoundedCornerShape(14.dp)).selectable(selected = ativo, role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(modifier = Modifier.size(52.dp, 30.dp).clip(RoundedCornerShape(15.dp)).background(if (ativo) AccentStart.copy(alpha = 0.16f) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (avisos > 0) BadgedBox(badge = { Badge(containerColor = ErrorColor) { Text("$avisos", color = BgDark) } }) { Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(23.dp)) }
            else Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(nome, color = if (ativo) TextPrimary else cor, fontSize = tamanho, lineHeight = tamanho, maxLines = 1, softWrap = false, fontWeight = if (ativo) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavegacao(viewModel: ArcaViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val rotaAtual = navBackStackEntry?.destination?.route ?: "equipamentos"
    val context = LocalContext.current
    val launcherPermissoes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var mostrarEmprestimos by rememberSaveable { mutableStateOf(false) }
    var mostrarQuadroNotas by rememberSaveable { mutableStateOf(false) }
    val irPara: (String) -> Unit = { rota ->
        navController.navigate(rota, navOptions {
            popUpTo("equipamentos") { saveState = true }
            launchSingleTop = true
            restoreState = true
        })
    }

    LaunchedEffect(viewModel.avisoGravar) {
        viewModel.avisoGravar?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); viewModel.avisoGravar = null }
    }

    var novaVersao by remember { mutableStateOf<NovaVersao?>(null) }
    LaunchedEffect(Unit) { novaVersao = procurarAtualizacao() }
    novaVersao?.let { DialogoAtualizacao(it) { novaVersao = null } }

    LaunchedEffect(Unit) {
        viewModel.carregarConfigs(context)
        agendarVerificacaoDiaria(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcherPermissoes.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(viewModel.listaItens) {
        if (viewModel.listaItens.isNotEmpty()) verificarValidadesENotificar(context, viewModel)
    }

    LaunchedEffect(viewModel.notaPartilhada) {
        val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
        prefs.edit().putString("nota_widget", viewModel.notaPartilhada.ifBlank { "Sem notas. Clica para adicionar!" }).apply()

        val intent = Intent(context, QuadroNotasWidget::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
        }
        context.sendBroadcast(intent)
    }

    LaunchedEffect(viewModel.itensCompra, viewModel.listasCompras) {
        val prefs = context.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
        val listaWidgetId = prefs.getString("widget_lista_selecionada_id", "") ?: ""
        val listaAtiva = viewModel.listasCompras.find { it.id == listaWidgetId } ?: viewModel.getMinhasListas().firstOrNull()

        val pendentes = if (listaAtiva != null) {
            viewModel.itensCompra.filter { it.listaId == listaAtiva.id && !it.comprado }.map { "${it.quantidade}x ${it.nome}" }.toSet()
        } else {
            emptySet()
        }

        prefs.edit().putStringSet("widget_compras_list", pendentes).apply()

        val intent = Intent(context, ListaComprasWidget::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
        }
        context.sendBroadcast(intent)
    }

    val msLimite = viewModel.diasAvisoValidade * 24L * 60 * 60 * 1000
    val hoje = System.currentTimeMillis()
    val itensAExpirar = viewModel.listaItens.count { it.dataValidade != null && diasAte(it.dataValidade) <= viewModel.diasAvisoValidade }
    val marmitasPendentes = viewModel.getMeusEmprestimos().count { !it.devolvido }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AcUnit, contentDescription = null, tint = AccentStart, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Freezer", fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                },
                actions = {
                    AcaoTopo("Notas", Icons.AutoMirrored.Filled.StickyNote2, 0) { mostrarQuadroNotas = true }
                    AcaoTopo("Marmitas", Icons.Default.TakeoutDining, marmitasPendentes) { mostrarEmprestimos = true }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = {
            if (!rotaAtual.startsWith("detalhe_lista")) {
                Row(modifier = Modifier.fillMaxWidth().background(SurfaceDark).navigationBarsPadding().padding(horizontal = 4.dp)) {
                    BotaoBarra("Stock", Icons.Default.Kitchen, rotaAtual == "equipamentos", itensAExpirar) { irPara("equipamentos") }
                    BotaoBarra("Ementas", Icons.Default.CalendarMonth, rotaAtual == "ementas") { irPara("ementas") }
                    BotaoBarra("Compras", Icons.Default.ShoppingCart, rotaAtual == "compras") { irPara("compras") }
                    BotaoBarra("Gastos", Icons.Default.PieChart, rotaAtual == "gastos") { irPara("gastos") }
                    BotaoBarra("Definições", Icons.Default.Settings, rotaAtual == "configs") { irPara("configs") }
                }
            }
        },
        containerColor = BgDark
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            NavHost(navController = navController, startDestination = "equipamentos") {
                composable("equipamentos") { EcraEquipamentos(viewModel) }
                composable("ementas") { EcraEmentas(viewModel) }
                composable("compras") { EcraCompras(viewModel, navController) }
                composable("gastos") { EcraGastos(viewModel) }
                composable(
                    route = "detalhe_lista/{listaId}/{listaNome}",
                    arguments = listOf(
                        navArgument("listaId") { type = NavType.StringType; defaultValue = "geral"; nullable = true },
                        navArgument("listaNome") { type = NavType.StringType; defaultValue = "Lista Geral"; nullable = true }
                    ),
                    deepLinks = listOf(
                        navDeepLink { uriPattern = "congelador://lista/{listaId}/{listaNome}" },
                        navDeepLink { uriPattern = "congelador://lista/{thing.name}" }
                    )
                ) { backStackEntry ->
                    val idArg = backStackEntry.arguments?.getString("listaId") ?: "geral"
                    val nomeArg = backStackEntry.arguments?.getString("listaNome") ?: backStackEntry.arguments?.getString("thing.name") ?: "Lista Geral"
                    EcraDetalheLista(navController, viewModel, idArg, nomeArg)
                }
                composable("configs") { EcraConfiguracoes(viewModel) }
            }
        }
        if (mostrarEmprestimos) {
            DialogoEmprestimos(viewModel = viewModel, onDismiss = { mostrarEmprestimos = false })
        }
        if (mostrarQuadroNotas) {
            DialogoQuadroNotas(viewModel = viewModel, onDismiss = { mostrarQuadroNotas = false })
        }
    }
}

@Composable
fun DialogoEmprestimos(viewModel: ArcaViewModel, onDismiss: () -> Unit) {
    var oQueInput by rememberSaveable { mutableStateOf("") }
    var aQuemInput by rememberSaveable { mutableStateOf("") }
    val meusEmprestimos = viewModel.getMeusEmprestimos()

    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TakeoutDining, contentDescription = null, tint = AccentStart)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Marmitas & Empréstimos", color = TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 400.dp)) {
                OutlinedTextField(
                    value = oQueInput, onValueChange = { oQueInput = it },
                    label = { Text("O que levaste/deste?", color = TextSecondary) },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = aQuemInput, onValueChange = { aQuemInput = it },
                        label = { Text("A quem?", color = TextSecondary) },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (oQueInput.isNotBlank() && aQuemInput.isNotBlank()) {
                                viewModel.adicionarEmprestimo(oQueInput, aQuemInput)
                                oQueInput = ""; aQuemInput = ""
                            }
                        },
                        modifier = Modifier.background(AccentStart, CircleShape)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = BgDark)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (meusEmprestimos.isEmpty()) {
                    Text("Nenhum tupperware pendente.", color = TextSecondary)
                } else {
                    LazyColumn {
                        items(meusEmprestimos) { emp ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).background(BgDark, RoundedCornerShape(8.dp)).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = emp.devolvido, onCheckedChange = { viewModel.alternarEstadoEmprestimo(emp) }, colors = CheckboxDefaults.colors(checkedColor = AccentStart))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(emp.oQue, color = TextPrimary, textDecoration = if (emp.devolvido) TextDecoration.LineThrough else null)
                                    Text("Com: ${emp.aQuem}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { viewModel.apagarEmprestimo(emp) }) { Icon(Icons.Default.Close, contentDescription = null, tint = ErrorColor) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar", color = AccentStart) } }
    )
}

@Composable
fun DialogoQuadroNotas(viewModel: ArcaViewModel, onDismiss: () -> Unit) {
    var textoNota by rememberSaveable { mutableStateOf(viewModel.notaPartilhada) }
    var emailConvidado by rememberSaveable { mutableStateOf("") }
    val contextoApp = LocalContext.current
    val meusMembrosNota = viewModel.membrosNotaAtual

    AlertDialog(
        onDismissRequest = {
            viewModel.atualizarQuadroNotas(contextoApp, textoNota)
            onDismiss()
        },
        containerColor = SurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.StickyNote2, contentDescription = null, tint = AccentStart)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Quadro de Notas Partilhado", color = TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 450.dp).verticalScroll(rememberScrollState())) {
                Text("Aparência direta no ecrã inicial através do Widget.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = textoNota, onValueChange = { textoNota = it },
                    placeholder = { Text("Ex: A Salomé já deu a ração à cadela.", color = TextSecondary) },
                    modifier = Modifier.fillMaxWidth().height(110.dp), shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text("Partilhado atualmente com:", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(6.dp))

                if (meusMembrosNota.isEmpty()) {
                    Text("Apenas tu tens acesso.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        meusMembrosNota.forEach { membro ->
                            Row(
                                modifier = Modifier.fillMaxWidth().background(BgDark, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(membro, color = TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                if (membro != viewModel.utilizadorAtualEmail) {
                                    IconButton(onClick = {
                                        viewModel.removerMembroNota(membro)
                                        Toast.makeText(contextoApp, "Acesso removido para $membro", Toast.LENGTH_SHORT).show()
                                    }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = ErrorColor)
                                    }
                                } else {
                                    Text("(Tu)", color = AccentStart, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Adicionar novo email à nota:", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = emailConvidado, onValueChange = { emailConvidado = it },
                        placeholder = { Text("email@exemplo.com", color = TextSecondary) },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (emailConvidado.isNotBlank()) {
                                viewModel.adicionarMembroNota(emailConvidado.trim())
                                emailConvidado = ""
                                Toast.makeText(contextoApp, "Convidado adicionado à nota!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.background(AccentStart, CircleShape)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, tint = BgDark)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.atualizarQuadroNotas(contextoApp, textoNota)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)
            ) { Text("Gravar e Fechar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcraEquipamentos(viewModel: ArcaViewModel) {
    val todasArcas = viewModel.getMinhasArcas()
    var tipoFiltroVisual by rememberSaveable { mutableStateOf("Todos") }
    var categoriaFiltro by rememberSaveable { mutableStateOf("Todas") }
    var pesquisaStock by rememberSaveable { mutableStateOf("") }
    var vistaDesenho by rememberSaveable { mutableStateOf(true) }
    var itemUsado by remember { mutableStateOf<ItemArca?>(null) }
    var itemParaApagar by remember { mutableStateOf<ItemArca?>(null) }
    var itemParaMover by remember { mutableStateOf<ItemArca?>(null) }
    var qtdMover by remember { mutableIntStateOf(1) }
    var moverVarios by rememberSaveable { mutableStateOf(false) }
    var novoNomeEditado by rememberSaveable { mutableStateOf("") }
    var novoPrecoEditado by rememberSaveable { mutableStateOf("") }
    val lifecycleOwner = LocalLifecycleOwner.current

    val minhasArcas = when (tipoFiltroVisual) {
        "Arcas" -> todasArcas.filter { it.tipo == "Arca" }
        "Frigoríficos" -> todasArcas.filter { it.tipo == "Frigorífico" }
        "Despensa" -> todasArcas.filter { it.tipo == "Despensa" }
        else -> todasArcas
    }

    if (viewModel.arcaSelecionadaIndex >= minhasArcas.size) viewModel.arcaSelecionadaIndex = 0
    val arcaAtual = minhasArcas.getOrNull(viewModel.arcaSelecionadaIndex)

    var mostrarDialogo by rememberSaveable { mutableStateOf(false) }
    var mostrarScannerCamera by rememberSaveable { mutableStateOf(false) }

    var itemExistenteScanneado by remember { mutableStateOf<ItemArca?>(null) }
    var operacaoStock by rememberSaveable { mutableStateOf("adicionar") }
    var qtdOperacaoInput by rememberSaveable { mutableStateOf("1") }

    var nomeItem by rememberSaveable { mutableStateOf("") }
    var qtdItem by rememberSaveable { mutableStateOf("") }
    var litrosItem by rememberSaveable { mutableStateOf("") }
    var precoItemStock by rememberSaveable { mutableStateOf("") }
    var codigoBarrasItem by rememberSaveable { mutableStateOf("") }
    var categoriaItem by rememberSaveable { mutableStateOf("Carnes") }
    var pesoItem by rememberSaveable { mutableStateOf("") }
    var unidadePesoItem by rememberSaveable { mutableStateOf("g") }
    var fotoItem by remember { mutableStateOf<String?>(null) }

    var itemParaEditar by remember { mutableStateOf<ItemArca?>(null) }
    var novoPesoEditado by rememberSaveable { mutableStateOf("") }
    var novaUnidadeEditada by rememberSaveable { mutableStateOf("g") }
    var novaFotoEditada by remember { mutableStateOf<String?>(null) }
    var novaQtdEditada by rememberSaveable { mutableStateOf("") }
    var novosLitrosEditados by rememberSaveable { mutableStateOf("") }

    var mostrarDataPicker by rememberSaveable { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()
    var dataSelecionada by rememberSaveable { mutableStateOf<Long?>(null) }

    var mostrarCriarEquipamento by rememberSaveable { mutableStateOf(false) }
    var nomeNovaArca by rememberSaveable { mutableStateOf("") }
    var capArca by rememberSaveable { mutableStateOf("") }
    var tipoSelecionado by rememberSaveable { mutableStateOf("Arca") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    val categoriasDisponiveis = listOf("Todas") + categoriasDe(arcaAtual?.tipo)
    val contextoApp = LocalContext.current

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) mostrarScannerCamera = true else Toast.makeText(contextoApp, "Permissão da câmara negada!", Toast.LENGTH_SHORT).show()
    }

    val launcherVozAvancada = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val falado = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.getOrNull(0) ?: ""
            if (falado.isNotBlank()) {
                Toast.makeText(contextoApp, "A interpretar...", Toast.LENGTH_SHORT).show()
                viewModel.processarVozComGemini(falado) { nome, qtd, dias, peso ->
                    nomeItem = nome
                    qtdItem = qtd.toString()
                    pesoItem = peso?.let { lerPeso(it, unidadePesoItem).first?.let { v -> if (v == v.toLong().toFloat()) v.toLong().toString() else v.toString() } } ?: ""
                    peso?.let { unidadePesoItem = lerPeso(it, unidadePesoItem).second }
                    fotoItem = null
                    if (categoriaItem !in categoriasDe(arcaAtual?.tipo)) categoriaItem = categoriasDe(arcaAtual?.tipo).first()
                    if (dias != null && dias > 0) {
                        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dias) }
                        dataSelecionada = cal.timeInMillis
                    }
                    mostrarDialogo = true
                }
            }
        }
    }

    val editarArtigo: (ItemArca) -> Unit = { item ->
        itemUsado = null
        itemParaEditar = item
        novaQtdEditada = item.quantidade.toString()
        novosLitrosEditados = item.litrosVolume?.toString() ?: ""
        novoPesoEditado = pesoParaCampo(item); novaUnidadeEditada = item.unidadePeso; novaFotoEditada = item.foto
        novoNomeEditado = item.nome; novoPrecoEditado = item.preco?.toString() ?: ""; dataSelecionada = item.dataValidade
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (minhasArcas.size == 1) minhasArcas[0].nome else "Espaços", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { mostrarCriarEquipamento = true }, colors = ButtonDefaults.filledTonalButtonColors(containerColor = AccentStart.copy(alpha = 0.16f), contentColor = AccentStart)) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Novo espaço", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            if (todasArcas.isNotEmpty()) {
                // Desenho para arcas, frigoríficos e despensas (prateleiras)
                val modoDesenho = vistaDesenho && arcaAtual != null
                val itensDaArca = arcaAtual?.let { a -> viewModel.itensItemFiltradoPorCategoria(a.id, if (modoDesenho) "Todas" else categoriaFiltro)
                    .filter { pesquisaStock.isBlank() || it.nome.contains(pesquisaStock.trim(), ignoreCase = true) } } ?: emptyList()
                // Tudo desliza em conjunto: ao puxar para cima, a lista de artigos fica com o ecrã inteiro.
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
                    item {
                        Column {
                val tipos = todasArcas.map { it.tipo }.distinct()
                // O filtro por tipo só aparece quando há espaços de tipos diferentes e já são muitos para caber numa linha
                if (tipoFiltroVisual != "Todos" || (tipos.size > 1 && todasArcas.size > 3)) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Todos" to "", "Arcas" to "Arca", "Frigoríficos" to "Frigorífico", "Despensa" to "Despensa").filter { it.second.isEmpty() || it.second in tipos }.forEach { (filtro, _) ->
                            FilterChip(
                                selected = tipoFiltroVisual == filtro, onClick = { tipoFiltroVisual = filtro; viewModel.arcaSelecionadaIndex = 0 },
                                label = { Text(filtro) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = SurfaceDark, labelColor = TextPrimary),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = tipoFiltroVisual == filtro, borderColor = GlassBorder, selectedBorderColor = AccentStart)
                            )
                        }
                    }
                }
                // Trocar de espaço
                if (minhasArcas.size > 1) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        minhasArcas.forEachIndexed { index, arca ->
                            val selecionado = viewModel.arcaSelecionadaIndex == index
                            FilterChip(
                                selected = selecionado, onClick = { viewModel.arcaSelecionadaIndex = index },
                                label = { Text(arca.nome, maxLines = 1) },
                                leadingIcon = {
                                    Icon(when (arca.tipo) { "Frigorífico" -> Icons.Default.Kitchen; "Despensa" -> Icons.Default.Home; else -> Icons.Default.AcUnit }, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart.copy(alpha = 0.18f), selectedLabelColor = AccentStart, selectedLeadingIconColor = AccentStart, containerColor = SurfaceDark, labelColor = TextPrimary, iconColor = TextSecondary),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selecionado, borderColor = GlassBorder, selectedBorderColor = Color.Transparent)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (arcaAtual != null) {
                    val todosDaArca = viewModel.listaItens.filter { it.arcaId == arcaAtual.id }
                    PainelEspaco(arcaAtual, todosDaArca, viewModel.getVolumeOcupadoNum(arcaAtual.id), viewModel.getOcupacaoAtual(arcaAtual), viewModel.diasAvisoValidade)
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(contextoApp, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) mostrarScannerCamera = true
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1.3f).height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = AccentStart), shape = RoundedCornerShape(26.dp), contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.QrCodeScanner, contentDescription = null, tint = BgDark, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ler código", color = BgDark, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-PT")
                                }
                                try { launcherVozAvancada.launch(intent) } catch (_: Exception) { Toast.makeText(contextoApp, "Voz não disponível.", Toast.LENGTH_SHORT).show() }
                            },
                            modifier = Modifier.weight(1f).height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark),
                            shape = RoundedCornerShape(26.dp), contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Mic, contentDescription = null, tint = AccentStart, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Dizer", color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    if (todosDaArca.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (todasArcas.size > 1) moverVarios = true
                                else Toast.makeText(contextoApp, "Só tens este espaço. Cria outro em \"Novo espaço\" e depois já podes mover.", Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp), border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Icon(Icons.Default.MoveToInbox, contentDescription = null, tint = AccentStart, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mover artigos para outro espaço", color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (modoDesenho && pesquisaStock.isBlank()) UsaPrimeiro(todosDaArca, viewModel.diasAvisoValidade) { editarArtigo(it) }

                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = pesquisaStock, onValueChange = { pesquisaStock = it },
                        placeholder = { Text("Pesquisar artigo...", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = SurfaceDark, unfocusedContainerColor = SurfaceDark, focusedBorderColor = AccentStart, unfocusedBorderColor = Color.Transparent)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "Por categoria", false to "Lista").forEach { (desenho, rotulo) ->
                            FilterChip(
                                selected = vistaDesenho == desenho, onClick = { vistaDesenho = desenho },
                                label = { Text(rotulo) },
                                leadingIcon = if (vistaDesenho == desenho) ({ Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }) else null,
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, selectedLeadingIconColor = BgDark, containerColor = SurfaceDark, labelColor = TextPrimary)
                            )
                        }
                    }
                    if (!modoDesenho) {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            categoriasDisponiveis.forEach { cat ->
                                FilterChip(
                                    selected = categoriaFiltro == cat, onClick = { categoriaFiltro = cat },
                                    label = { Text(cat, style = MaterialTheme.typography.bodySmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = SurfaceDark, labelColor = TextSecondary),
                                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = categoriaFiltro == cat, borderColor = GlassBorder, selectedBorderColor = AccentStart)
                                )
                            }
                        }
                    }
                }
                        }
                    }
                    val cartaoDoArtigo: @Composable (ItemArca) -> Unit = { item ->
                        val dias = item.dataValidade?.let { diasAte(it) }
                        val expirou = dias != null && dias < 0
                        val expiraBreve = dias != null && dias in 0..viewModel.diasAvisoValidade

                        CartaoArtigo(
                            item = item, expirou = expirou, expiraBreve = expiraBreve,
                            onMenos = {
                                itemUsado = item
                                if (item.quantidade <= 1) viewModel.removerItem(item)
                                else viewModel.atualizarItemArca(item.copy(quantidade = item.quantidade - 1))
                            },
                            onMais = { itemUsado = null; viewModel.atualizarItemArca(item.copy(quantidade = item.quantidade + 1)) },
                            onEditar = { editarArtigo(item) },
                            onApagar = { itemUsado = null; itemParaApagar = item },
                            onMover = if (todasArcas.size > 1) ({ itemUsado = null; itemParaMover = item; qtdMover = item.quantidade }) else null,
                            onDeitarFora = { itemUsado = null; viewModel.deitarFora(item); Toast.makeText(contextoApp, "${item.nome} registado como desperdício.", Toast.LENGTH_SHORT).show() }
                        )
                    }
                    if (arcaAtual != null) {
                        itemUsado?.let { antes ->
                            item(key = "desfazer") {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Usaste 1: ${antes.nome}", color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.atualizarItemArca(antes); itemUsado = null }) { Text("Anular", color = AccentStart) }
                                }
                            }
                        }
                        if (modoDesenho && pesquisaStock.isBlank()) {
                            item(key = "desenho") {
                                VistaEspaco(arcaAtual, itensDaArca, viewModel.diasAvisoValidade) { artigo ->
                                    Column {
                                        cartaoDoArtigo(artigo)
                                        if (itemUsado?.id == artigo.id) {
                                            TextButton(onClick = { itemUsado?.let { viewModel.atualizarItemArca(it) }; itemUsado = null }) { Text("Anular", color = AccentStart) }
                                        }
                                    }
                                }
                            }
                        } else if (itensDaArca.isEmpty()) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                                    EstadoVazio(Icons.Default.Inventory2, if (pesquisaStock.isBlank() && categoriaFiltro == "Todas") "Ainda sem artigos" else "Nada encontrado",
                                if (pesquisaStock.isBlank() && categoriaFiltro == "Todas") "Toca no + para adicionar o primeiro artigo, por voz ou código de barras." else "Experimenta outra categoria ou outra pesquisa.")
                                }
                            }
                        } else {
                            items(itensDaArca) { cartaoDoArtigo(it) }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    EstadoVazio(Icons.Default.Kitchen, "Ainda não tens espaços", "Toca em \"Novo espaço\" para criar uma arca, frigorífico ou despensa.")
                }
            }
        }

        if (arcaAtual != null) {
            Box(modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).size(60.dp).clip(RoundedCornerShape(20.dp)).background(AestheticGradient).clickable { dataSelecionada = null; mostrarDialogo = true }, contentAlignment = Alignment.Center) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Adicionar artigo", tint = BgDark, modifier = Modifier.size(30.dp))
            }
        }

        if (mostrarScannerCamera && arcaAtual != null) {
            AlertDialog(
                onDismissRequest = { mostrarScannerCamera = false }, containerColor = SurfaceDark,
                title = { Text("Scan / Leitura de Stock", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    val ctxCamara = LocalContext.current
                    DisposableEffect(Unit) {
                        onDispose { try { ProcessCameraProvider.getInstance(ctxCamara).get().unbindAll() } catch (_: Exception) { } }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(12.dp))) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                val executor = Executors.newSingleThreadExecutor()
                                val jaLido = java.util.concurrent.atomic.AtomicBoolean(false)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                                    val scanner = BarcodeScanning.getClient()
                                    val imageAnalysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()

                                    @androidx.camera.core.ExperimentalGetImage
                                    fun processImageProxy(imageProxy: androidx.camera.core.ImageProxy) {
                                        val mediaImage = imageProxy.image
                                        if (mediaImage != null && !jaLido.get()) {
                                            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                            scanner.process(image).addOnSuccessListener { barcodes ->
                                                for (barcode in barcodes) {
                                                    val rawValue = barcode.rawValue
                                                    if (!rawValue.isNullOrBlank() && jaLido.compareAndSet(false, true)) {
                                                        executor.shutdown()
                                                        val itemExistente = viewModel.listaItens.find { it.arcaId == arcaAtual.id && it.codigoBarras == rawValue }
                                                        if (itemExistente != null) {
                                                            itemExistenteScanneado = itemExistente
                                                            dataSelecionada = null
                                                            operacaoStock = "adicionar"
                                                            qtdOperacaoInput = "1"
                                                            mostrarScannerCamera = false
                                                        } else {
                                                            codigoBarrasItem = rawValue
                                                            nomeItem = ""
                                                            qtdItem = "1"
                                                            litrosItem = ""
                                                            precoItemStock = ""
                                                            pesoItem = ""; fotoItem = null
                                                            mostrarScannerCamera = false
                                                            mostrarDialogo = true
                                                            Toast.makeText(ctx, "Novo produto! Preencha os dados.", Toast.LENGTH_LONG).show()
                                                        }
                                                        break
                                                    }
                                                }
                                            }.addOnFailureListener { }.addOnCompleteListener { imageProxy.close() }
                                        } else { imageProxy.close() }
                                    }
                                    imageAnalysis.setAnalyzer(executor, ::processImageProxy)
                                    try {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalysis)
                                    } catch (_: Exception) { }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            }
                        )
                    }
                },
                confirmButton = { TextButton(onClick = { mostrarScannerCamera = false }) { Text("Fechar", color = AccentStart) } }
            )
        }

        itemExistenteScanneado?.let { selItemExistenteScanneado ->
            AlertDialog(
                onDismissRequest = { itemExistenteScanneado = null }, containerColor = SurfaceDark,
                title = { Text("Gerir Stock (FIFO): ${selItemExistenteScanneado.nome}", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Quantidade atual em stock: ${selItemExistenteScanneado.quantidade}", color = TextSecondary)
                        Text("O que pretendes fazer?", color = TextPrimary, fontWeight = FontWeight.Medium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = operacaoStock == "adicionar", onClick = { operacaoStock = "adicionar" },
                                label = { Text("Adicionar (+)", fontWeight = FontWeight.Bold) }, modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = BgDark, labelColor = TextSecondary)
                            )
                            FilterChip(
                                selected = operacaoStock == "retirar", onClick = { operacaoStock = "retirar" },
                                label = { Text("Retirar (-)", fontWeight = FontWeight.Bold) }, modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = BgDark, labelColor = TextSecondary)
                            )
                        }
                        OutlinedTextField(
                            value = qtdOperacaoInput, onValueChange = { qtdOperacaoInput = it },
                            label = { Text(if (operacaoStock == "adicionar") "Quantidade a acrescentar" else "Quantidade a retirar", color = TextSecondary) },
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                        )
                        if (operacaoStock == "adicionar") {
                            OutlinedButton(onClick = { mostrarDataPicker = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, GlassBorder)) {
                                Text(
                                    "Validade do novo lote: " + (dataSelecionada?.let { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it)) } ?: "igual ao lote atual"),
                                    color = if (dataSelecionada != null) AccentStart else TextSecondary
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val qtdInput = qtdOperacaoInput.toIntOrNull() ?: 1
                            val item = selItemExistenteScanneado
                            if (operacaoStock == "adicionar") {
                                viewModel.adicionarItem(item.copy(id = UUID.randomUUID().toString(), quantidade = qtdInput, dataValidade = dataSelecionada ?: item.dataValidade, dataRegisto = System.currentTimeMillis()))
                                Toast.makeText(contextoApp, "Adicionado novo lote de $qtdInput unidades.", Toast.LENGTH_SHORT).show()
                            } else {
                                if (qtdInput >= item.quantidade) {
                                    viewModel.removerItem(item)
                                    Toast.makeText(contextoApp, "Lote consumido totalmente.", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.atualizarItemArca(item.copy(quantidade = item.quantidade - qtdInput))
                                    Toast.makeText(contextoApp, "Retiradas $qtdInput unidades do lote mais antigo.", Toast.LENGTH_SHORT).show()
                                }
                            }
                            itemExistenteScanneado = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)
                    ) { Text("Confirmar") }
                },
                dismissButton = { TextButton(onClick = { itemExistenteScanneado = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        // a despensa tem categorias próprias (mercearia, enlatados…): ao abrir o formulário escolhe uma que exista neste espaço
        LaunchedEffect(mostrarDialogo, arcaAtual?.tipo) {
            if (mostrarDialogo && categoriaItem !in categoriasDe(arcaAtual?.tipo)) categoriaItem = categoriasDe(arcaAtual?.tipo).first()
        }
        if (mostrarDialogo) {
            AlertDialog(
                onDismissRequest = { mostrarDialogo = false }, containerColor = SurfaceDark,
                title = { Text("Adicionar Item", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        OutlinedTextField(value = nomeItem, onValueChange = { nomeItem = it }, label = { Text("Nome", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())

                        Text("Categoria:", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            categoriasDe(arcaAtual?.tipo).forEach { cat ->
                                FilterChip(
                                    selected = categoriaItem == cat, onClick = { categoriaItem = cat },
                                    label = { Text(cat, style = MaterialTheme.typography.bodySmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = BgDark, labelColor = TextSecondary)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtdItem, onValueChange = { qtdItem = it }, label = { Text("Qtd", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                            if (arcaAtual?.tipo != "Despensa") {
                                OutlinedTextField(value = litrosItem, onValueChange = { litrosItem = it }, label = { Text("Litros", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                            }
                        }

                        CampoPeso(pesoItem, { pesoItem = it }, unidadePesoItem, { unidadePesoItem = it }, qtdItem.toIntOrNull() ?: 1)
                        OutlinedTextField(value = precoItemStock, onValueChange = { precoItemStock = it }, label = { Text("Preço / Custo (€) - Opcional", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = codigoBarrasItem, onValueChange = { codigoBarrasItem = it }, label = { Text("Código de Barras", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())

                        val strDataExibicao = if (dataSelecionada != null) SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(dataSelecionada!!)) else "Sem Validade"
                        OutlinedButton(onClick = { mostrarDataPicker = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, GlassBorder)) {
                            Text("Validade: $strDataExibicao", color = if (dataSelecionada != null) AccentStart else TextSecondary)
                        }
                        Text("Foto (para o reconhecer depois):", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        CampoFoto(fotoItem) { fotoItem = it }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (nomeItem.isBlank()) Toast.makeText(contextoApp, "Escreve o nome do artigo para o guardar.", Toast.LENGTH_SHORT).show()
                        else if (arcaAtual == null) Toast.makeText(contextoApp, "Escolhe primeiro um espaço.", Toast.LENGTH_SHORT).show()
                        else {
                            val (pesoLido, unidadeLida) = lerPeso(pesoItem, unidadePesoItem)
                            val categoriaFinal = if (categoriaItem in categoriasDe(arcaAtual.tipo)) categoriaItem else "Geral"
                            viewModel.adicionarItem(ItemArca(arcaId = arcaAtual.id, nome = nomeItem, quantidade = (qtdItem.toIntOrNull() ?: 1).coerceAtLeast(1), litrosVolume = numero(litrosItem), dataValidade = dataSelecionada, categoria = categoriaFinal, preco = numero(precoItemStock), codigoBarras = codigoBarrasItem.ifBlank { null }, pesoUnidade = pesoLido?.takeIf { it > 0f }, unidadePeso = unidadeLida, foto = fotoItem))
                            nomeItem = ""; qtdItem = ""; litrosItem = ""; precoItemStock = ""; codigoBarrasItem = ""; pesoItem = ""; fotoItem = null; dataSelecionada = null; mostrarDialogo = false
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { mostrarDialogo = false; dataSelecionada = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        itemParaEditar?.let { selItemParaEditar ->
            AlertDialog(
                onDismissRequest = { itemParaEditar = null }, containerColor = SurfaceDark,
                title = { Text("Editar Artigo: ${selItemParaEditar.nome}", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        OutlinedTextField(value = novoNomeEditado, onValueChange = { novoNomeEditado = it }, label = { Text("Nome", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = novaQtdEditada, onValueChange = { novaQtdEditada = it }, label = { Text("Quantidade", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        CampoPeso(novoPesoEditado, { novoPesoEditado = it }, novaUnidadeEditada, { novaUnidadeEditada = it }, novaQtdEditada.toIntOrNull() ?: selItemParaEditar.quantidade)
                        if (arcaAtual?.tipo != "Despensa") OutlinedTextField(value = novosLitrosEditados, onValueChange = { novosLitrosEditados = it }, label = { Text("Litros de Volume", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = novoPrecoEditado, onValueChange = { novoPrecoEditado = it }, label = { Text("Preço (€)", color = TextSecondary) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedButton(onClick = { mostrarDataPicker = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, GlassBorder)) {
                            Text(
                                "Validade: " + (dataSelecionada?.let { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it)) } ?: "Sem validade"),
                                color = if (dataSelecionada != null) AccentStart else TextSecondary
                            )
                        }
                        CampoFoto(novaFotoEditada) { novaFotoEditada = it }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val (novoPeso, novaUn) = lerPeso(novoPesoEditado, novaUnidadeEditada)
                        val novaQtd = (novaQtdEditada.toIntOrNull() ?: selItemParaEditar.quantidade).coerceAtLeast(1)
                        val novosLitros = numero(novosLitrosEditados)
                        viewModel.atualizarItemArca(selItemParaEditar.copy(
                            nome = novoNomeEditado.trim().ifBlank { selItemParaEditar.nome },
                            quantidade = novaQtd, litrosVolume = novosLitros,
                            pesoUnidade = novoPeso?.takeIf { it > 0f }, unidadePeso = novaUn, foto = novaFotoEditada,
                            preco = numero(novoPrecoEditado),
                            dataValidade = dataSelecionada
                        ))
                        dataSelecionada = null
                        itemParaEditar = null
                    }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) { Text("Atualizar") }
                },
                dismissButton = { TextButton(onClick = { itemParaEditar = null; dataSelecionada = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        if (moverVarios && arcaAtual != null) {
            MoverVarios(
                origem = arcaAtual, artigos = viewModel.listaItens.filter { it.arcaId == arcaAtual.id }, destinos = todasArcas.filter { it.id != arcaAtual.id },
                onFechar = { moverVarios = false }
            ) { escolhidos, destino ->
                viewModel.moverItens(escolhidos, destino)
                Toast.makeText(contextoApp, if (escolhidos.size == 1) "${escolhidos[0].nome} passou para ${destino.nome}." else "${escolhidos.size} artigos passaram para ${destino.nome}.", Toast.LENGTH_SHORT).show()
                moverVarios = false
            }
        }

        itemParaMover?.let { mover ->
            AlertDialog(
                onDismissRequest = { itemParaMover = null }, containerColor = SurfaceDark,
                title = { Text("Mover ${mover.nome}", color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mover.quantidade > 1) Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Quantas", color = TextSecondary, modifier = Modifier.weight(1f))
                            IconButton(onClick = { qtdMover-- }, enabled = qtdMover > 1) { Icon(Icons.Default.Remove, contentDescription = "Mover menos uma", tint = TextPrimary) }
                            Text("$qtdMover de ${mover.quantidade}", color = TextPrimary, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { qtdMover++ }, enabled = qtdMover < mover.quantidade) { Icon(Icons.Default.Add, contentDescription = "Mover mais uma", tint = AccentStart) }
                        }
                        Text("Para onde?", color = TextSecondary)
                        todasArcas.filter { it.id != mover.arcaId }.forEach { destino ->
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(BgDark).clickable {
                                    viewModel.moverItem(mover, destino, qtdMover)
                                    Toast.makeText(contextoApp, "${mover.nome} passou para ${destino.nome}.", Toast.LENGTH_SHORT).show()
                                    itemParaMover = null
                                }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(when (destino.tipo) { "Frigorífico" -> Icons.Default.Kitchen; "Despensa" -> Icons.Default.Home; else -> Icons.Default.AcUnit }, contentDescription = null, tint = AccentStart, modifier = Modifier.size(20.dp))
                                Text(destino.nome, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { itemParaMover = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        itemParaApagar?.let { selItemParaApagar ->
            AlertDialog(
                onDismissRequest = { itemParaApagar = null }, containerColor = SurfaceDark,
                title = { Text("Apagar artigo?", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("Queres mesmo apagar ${selItemParaApagar.nome}?", color = TextSecondary) },
                confirmButton = {
                    Button(onClick = { viewModel.removerItem(selItemParaApagar); itemParaApagar = null }, colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)) { Text("Apagar", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { itemParaApagar = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        if (mostrarDataPicker) {
            DatePickerDialog(
                onDismissRequest = { mostrarDataPicker = false },
                confirmButton = { TextButton(onClick = { dataSelecionada = datePickerState.selectedDateMillis?.let { fimDoDiaLocal(it) }; mostrarDataPicker = false }) { Text("Confirmar", color = AccentStart) } },
                dismissButton = { TextButton(onClick = { mostrarDataPicker = false }) { Text("Cancelar", color = TextSecondary) } },
                colors = DatePickerDefaults.colors(containerColor = SurfaceDark)
            ) { DatePicker(state = datePickerState, colors = DatePickerDefaults.colors(titleContentColor = AccentStart, headlineContentColor = TextPrimary, selectedDayContainerColor = AccentStart, selectedDayContentColor = BgDark, todayContentColor = AccentStart)) }
        }

        if (mostrarCriarEquipamento) {
            ModalBottomSheet(
                onDismissRequest = { mostrarCriarEquipamento = false }, sheetState = sheetState, containerColor = SurfaceDark
            ) {
                Column(modifier = Modifier.padding(24.dp).padding(bottom = 32.dp)) {
                    Text("Adicionar Espaço", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth().height(48.dp).background(BgDark, RoundedCornerShape(12.dp)).border(1.dp, GlassBorder, RoundedCornerShape(12.dp))) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(if (tipoSelecionado == "Arca") AccentStart else Color.Transparent, RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)).clickable { tipoSelecionado = "Arca" }, contentAlignment = Alignment.Center) {
                            Text("Arca", color = if (tipoSelecionado == "Arca") BgDark else TextSecondary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(if (tipoSelecionado == "Frigorífico") AccentStart else Color.Transparent).clickable { tipoSelecionado = "Frigorífico" }, contentAlignment = Alignment.Center) {
                            Text("Frigorífico", color = if (tipoSelecionado == "Frigorífico") BgDark else TextSecondary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(if (tipoSelecionado == "Despensa") AccentStart else Color.Transparent, RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)).clickable { tipoSelecionado = "Despensa" }, contentAlignment = Alignment.Center) {
                            Text("Despensa", color = if (tipoSelecionado == "Despensa") BgDark else TextSecondary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(value = nomeNovaArca, onValueChange = { nomeNovaArca = it }, label = { Text("Nome (ex: Despensa da Cozinha)", color = TextSecondary) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

                    if (tipoSelecionado != "Despensa") {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(value = capArca, onValueChange = { capArca = it }, label = { Text("Capacidade (Litros)", color = TextSecondary) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            if (nomeNovaArca.isNotBlank()) {
                                viewModel.guardarArca(Arca(nome = nomeNovaArca, tipo = tipoSelecionado, capacidadeLitros = numero(capArca) ?: 0f)) { sucesso ->
                                    if (sucesso) {
                                        nomeNovaArca = ""; capArca = ""; Toast.makeText(contextoApp, "Criado!", Toast.LENGTH_SHORT).show()
                                        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) mostrarCriarEquipamento = false }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent), contentPadding = PaddingValues()
                    ) {
                        Box(modifier = Modifier.fillMaxSize().background(AestheticGradient, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Text("CRIAR ESPAÇO", fontWeight = FontWeight.ExtraBold, color = BgDark)
                        }
                    }
                }
            }
        }
    }
}

fun ArcaViewModel.itensItemFiltradoPorCategoria(arcaId: String, categoria: String): List<ItemArca> {
    val itens = listaItens.filter { it.arcaId == arcaId }
    return if (categoria == "Todas") itens else itens.filter { it.categoria == categoria }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcraEmentas(viewModel: ArcaViewModel) {
    var mostrarDialogo by rememberSaveable { mutableStateOf(false) }
    var mostrarReceitas by rememberSaveable { mutableStateOf(false) }

    val calendarAtual = Calendar.getInstance()
    val anoAtualNum = calendarAtual.get(Calendar.YEAR)
    val mesAtualNum = calendarAtual.get(Calendar.MONTH)
    val diaHojeNum = calendarAtual.get(Calendar.DAY_OF_MONTH)

    val mesesNomes = listOf("Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho", "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro")

    var anoSelecionado by rememberSaveable { mutableStateOf(anoAtualNum) }
    var mesSelecionadoIndex by rememberSaveable { mutableStateOf(mesAtualNum) }

    val mesAnoStr = "${mesesNomes[mesSelecionadoIndex]} $anoSelecionado"
    var diaSelecionadoParaVer by rememberSaveable { mutableStateOf<String?>(diaHojeNum.toString()) }

    var ementaParaPartilhar by remember { mutableStateOf<EmentaMensal?>(null) }
    var emailPartilhaEmenta by rememberSaveable { mutableStateOf("") }
    var mensagemPartilhaEmenta by rememberSaveable { mutableStateOf("") }

    var pratoInput by rememberSaveable { mutableStateOf("") }
    var ingredientesInput by rememberSaveable { mutableStateOf("") }
    var regimeInput by rememberSaveable { mutableStateOf("Almoço") }
    var requerDescongelamento by rememberSaveable { mutableStateOf(false) }

    val minhasEmentas = viewModel.getMinhasEmentas()
    val contextoApp = LocalContext.current

    val calTemp = Calendar.getInstance().apply {
        set(Calendar.YEAR, anoSelecionado)
        set(Calendar.MONTH, mesSelecionadoIndex)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val totalDiasNoMes = calTemp.getActualMaximum(Calendar.DAY_OF_MONTH)
    val primeiroDiaSemana = (calTemp.get(Calendar.DAY_OF_WEEK) + 5) % 7

    // A página rola inteira, para o mês aparecer sempre completo
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Ementas", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = { mostrarDialogo = true }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nova refeição", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        // Um só controlo para o mês e o ano: setas para andar, e o nome leva de volta a hoje
        val mudarMes: (Int) -> Unit = { passo ->
            val total = anoSelecionado * 12 + mesSelecionadoIndex + passo
            anoSelecionado = total / 12; mesSelecionadoIndex = total % 12
            diaSelecionadoParaVer = if (anoSelecionado == anoAtualNum && mesSelecionadoIndex == mesAtualNum) diaHojeNum.toString() else "1"
        }
        val noMesAtual = anoSelecionado == anoAtualNum && mesSelecionadoIndex == mesAtualNum
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${mesesNomes[mesSelecionadoIndex]} de $anoSelecionado", color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (!noMesAtual) TextButton(onClick = { anoSelecionado = anoAtualNum; mesSelecionadoIndex = mesAtualNum; diaSelecionadoParaVer = diaHojeNum.toString() }) { Text("Hoje", color = AccentStart, fontWeight = FontWeight.SemiBold) }
            IconButton(onClick = { mudarMes(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mês anterior", tint = AccentStart, modifier = Modifier.size(30.dp)) }
            IconButton(onClick = { mudarMes(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mês seguinte", tint = AccentStart, modifier = Modifier.size(30.dp)) }
        }
        Spacer(modifier = Modifier.height(4.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom").forEach { diaSem ->
                Text(diaSem, color = TextSecondary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        val ementasDoMes = minhasEmentas.filter { it.mesAno.equals(mesAnoStr, true) }
        (0 until (primeiroDiaSemana + totalDiasNoMes + 6) / 7).forEach { semana ->
            Row(modifier = Modifier.fillMaxWidth()) {
                (0..6).forEach { coluna ->
                    val diaNum = semana * 7 + coluna - primeiroDiaSemana + 1
                    if (diaNum !in 1..totalDiasNoMes) Spacer(Modifier.weight(1f))
                    else {
                        val diaStr = diaNum.toString()
                        val doDia = ementasDoMes.filter { it.diaMes == diaStr }
                        val descongelar = doDia.any { it.requerDescongelamento }
                        val selecionado = diaSelecionadoParaVer == diaStr
                        val hoje = noMesAtual && diaNum == diaHojeNum
                        Box(
                            modifier = Modifier.weight(1f).height(48.dp).padding(3.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (selecionado) AccentStart else if (doDia.isNotEmpty()) SurfaceDark else Color.Transparent)
                                .then(if (hoje && !selecionado) Modifier.border(1.5.dp, AccentStart, RoundedCornerShape(12.dp)) else Modifier)
                                .clickable(onClickLabel = "Ver o dia $diaStr") { diaSelecionadoParaVer = diaStr },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(diaStr, color = if (selecionado) BgDark else TextPrimary, fontWeight = if (hoje || selecionado) FontWeight.Bold else FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                                if (doDia.isNotEmpty()) Box(modifier = Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape).background(if (selecionado) BgDark else if (descongelar) ErrorColor else AccentStart))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (diaSelecionadoParaVer != null) if (noMesAtual && diaSelecionadoParaVer == diaHojeNum.toString()) "Hoje" else "Dia $diaSelecionadoParaVer de ${mesesNomes[mesSelecionadoIndex].lowercase()}" else "Todas as ementas de $mesAnoStr",
            color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))

        val ementasFiltradas = minhasEmentas.filter { e ->
            val mesmoMes = e.mesAno.equals(mesAnoStr, true)
            if (diaSelecionadoParaVer != null) mesmoMes && e.diaMes == diaSelecionadoParaVer else mesmoMes
        }

        if (ementasFiltradas.isEmpty()) {
            Text("Ainda sem refeições neste dia.", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ementasFiltradas.sortedWith(compareBy<EmentaMensal>({ it.diaMes.toIntOrNull() ?: 0 }, { it.regimeRefeicao })).forEach { ementa ->
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SurfaceDark).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)) {
                        Text(ementa.regimeRefeicao, color = AccentStart, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(ementa.prato, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        if (ementa.ingredientesNecessarios.isNotBlank()) Text(ementa.ingredientesNecessarios, color = TextSecondary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
                        if (ementa.requerDescongelamento) Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AcUnit, contentDescription = null, tint = WarnColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("É preciso descongelar antes", color = WarnColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { ementaParaPartilhar = ementa; mensagemPartilhaEmenta = "Olá! Para o ${ementa.regimeRefeicao} do dia ${ementa.diaMes} temos: ${ementa.prato}." }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Partilhar", color = AccentStart) }
                            Spacer(Modifier.width(12.dp))
                            TextButton(onClick = {
                                val intent = Intent(Intent.ACTION_INSERT).apply {
                                    data = CalendarContract.Events.CONTENT_URI
                                    putExtra(CalendarContract.Events.TITLE, "Refeição: ${ementa.prato} (${ementa.regimeRefeicao})")
                                    putExtra(CalendarContract.Events.DESCRIPTION, "Ingredientes: ${ementa.ingredientesNecessarios}.")
                                }
                                try { contextoApp.startActivity(intent) } catch (_: Exception) { Toast.makeText(contextoApp, "Não foi possível abrir o calendário.", Toast.LENGTH_SHORT).show() }
                            }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Pôr no calendário", color = AccentStart, maxLines = 1) }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { viewModel.apagarEmentaMensal(ementa) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Apagar ${ementa.prato}", tint = TextSecondary) }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { mostrarReceitas = true }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark, contentColor = AccentStart)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Receitas com o que tens", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(24.dp))

        if (mostrarDialogo) {
            AlertDialog(
                onDismissRequest = { mostrarDialogo = false }, containerColor = SurfaceDark,
                title = { Text("Nova refeição, dia ${diaSelecionadoParaVer ?: "1"} de ${mesesNomes[mesSelecionadoIndex].lowercase()}", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Refeição", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Almoço", "Jantar").forEach { reg ->
                                FilterChip(
                                    selected = regimeInput == reg, onClick = { regimeInput = reg }, label = { Text(reg) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = BgDark, labelColor = TextSecondary)
                                )
                            }
                        }
                        OutlinedTextField(value = pratoInput, onValueChange = { pratoInput = it }, label = { Text("Prato", color = TextSecondary) }, shape = RoundedCornerShape(12.dp))
                        OutlinedTextField(value = ingredientesInput, onValueChange = { ingredientesInput = it }, label = { Text("Ingredientes necessários", color = TextSecondary) }, shape = RoundedCornerShape(12.dp))

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { requerDescongelamento = !requerDescongelamento }) {
                            Checkbox(checked = requerDescongelamento, onCheckedChange = { requerDescongelamento = it }, colors = CheckboxDefaults.colors(checkedColor = AccentStart))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("É preciso descongelar antes", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (pratoInput.isNotBlank()) {
                            viewModel.guardarEmentaMensal(EmentaMensal(mesAno = mesAnoStr, diaMes = diaSelecionadoParaVer ?: "1", regimeRefeicao = regimeInput, prato = pratoInput, ingredientesNecessarios = ingredientesInput, requerDescongelamento = requerDescongelamento))
                            pratoInput = ""; ingredientesInput = ""; requerDescongelamento = false; mostrarDialogo = false
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { mostrarDialogo = false }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        if (mostrarReceitas) {
            SugestaoReceitas(
                viewModel = viewModel,
                destino = "dia ${diaSelecionadoParaVer ?: diaHojeNum} de $mesAnoStr",
                onFechar = { mostrarReceitas = false },
                onGuardar = { regime, receita ->
                    viewModel.guardarEmentaMensal(EmentaMensal(mesAno = mesAnoStr, diaMes = diaSelecionadoParaVer ?: diaHojeNum.toString(), regimeRefeicao = regime,
                        prato = receita.nome, ingredientesNecessarios = receita.ingredientes(), requerDescongelamento = receita.descongelar))
                    Toast.makeText(contextoApp, "${receita.nome} adicionada à ementa.", Toast.LENGTH_SHORT).show()
                }
            )
        }
        ementaParaPartilhar?.let { selEmentaParaPartilhar ->
            AlertDialog(
                onDismissRequest = { ementaParaPartilhar = null }, containerColor = SurfaceDark,
                title = { Text("Partilhar Refeição do Dia ${selEmentaParaPartilhar.diaMes}", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = emailPartilhaEmenta, onValueChange = { emailPartilhaEmenta = it }, label = { Text("Email do destinatário", color = TextSecondary) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                        OutlinedTextField(value = mensagemPartilhaEmenta, onValueChange = { mensagemPartilhaEmenta = it }, label = { Text("Mensagem personalizada", color = TextSecondary) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (emailPartilhaEmenta.isNotBlank()) {
                            viewModel.partilharEmentaIndividual(selEmentaParaPartilhar, emailPartilhaEmenta.trim())
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "$mensagemPartilhaEmenta (Enviado via Freezer)")
                                type = "text/plain"
                            }
                            try { contextoApp.startActivity(Intent.createChooser(sendIntent, "Partilhar Refeição")) } catch (_: Exception) {}
                            emailPartilhaEmenta = ""; mensagemPartilhaEmenta = ""; ementaParaPartilhar = null
                            Toast.makeText(contextoApp, "Refeição partilhada com sucesso!", Toast.LENGTH_SHORT).show()
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) { Text("Enviar Partilha") }
                },
                dismissButton = { TextButton(onClick = { ementaParaPartilhar = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }
    }
}

@Composable
fun EcraCompras(viewModel: ArcaViewModel, navController: androidx.navigation.NavController) {
    var nomeNovaLista by rememberSaveable { mutableStateOf("") }
    var listaParaPartilhar by remember { mutableStateOf<ListaCompras?>(null) }
    var listaParaApagar by remember { mutableStateOf<ListaCompras?>(null) }
    var emailPartilhaLista by rememberSaveable { mutableStateOf("") }
    val minhasListas = viewModel.getMinhasListas()
    val contextoApp = LocalContext.current
    val prefs = contextoApp.getSharedPreferences("FreezerPrefs", Context.MODE_PRIVATE)
    var listaWidgetAtivaId by remember { mutableStateOf(prefs.getString("widget_lista_selecionada_id", "") ?: "") }

    val criarLista: () -> Unit = {
        if (nomeNovaLista.isNotBlank()) {
            val id = viewModel.criarListaCompras(nomeNovaLista)
            val nomeCriado = nomeNovaLista
            nomeNovaLista = ""
            navController.navigate("detalhe_lista/$id/${Uri.encode(nomeCriado)}")
        }
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("Compras", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 8.dp))
        OutlinedTextField(
            value = nomeNovaLista, onValueChange = { nomeNovaLista = it },
            placeholder = { Text("Nome da nova lista", color = TextSecondary) },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(unfocusedContainerColor = SurfaceDark, focusedContainerColor = SurfaceDark, focusedIndicatorColor = AccentStart, unfocusedIndicatorColor = Color.Transparent),
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { criarLista() }),
            trailingIcon = { TextButton(onClick = criarLista, enabled = nomeNovaLista.isNotBlank()) { Text("Criar", color = if (nomeNovaLista.isNotBlank()) AccentStart else TextSecondary, fontWeight = FontWeight.SemiBold) } }
        )
        Spacer(modifier = Modifier.height(20.dp))

        if (minhasListas.isEmpty()) EstadoVazio(Icons.Default.ShoppingCart, "Sem listas de compras", "Escreve um nome em cima e toca em Criar.", Modifier.padding(top = 24.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(minhasListas) { lista ->
                val itensDestaLista = viewModel.itensCompra.filter { it.listaId == lista.id }
                val totalItens = itensDestaLista.sumOf { (it.preco ?: 0f).toDouble() }.toFloat()
                val totalGastoLista = lista.valorGlobal ?: totalItens
                val isWidgetAtiva = listaWidgetAtivaId == lista.id

                val minha = lista.criador == viewModel.utilizadorAtualEmail
                val comprados = itensDestaLista.count { it.comprado }
                var menu by remember(lista.id) { mutableStateOf(false) }
                Column(
                    modifier = Modifier.fillMaxWidth().animateContentSize().clip(RoundedCornerShape(20.dp)).background(SurfaceDark)
                        .clickable(onClickLabel = "Abrir ${lista.nome}") { navController.navigate("detalhe_lista/${lista.id}/${Uri.encode(lista.nome)}") }.padding(start = 16.dp, bottom = 16.dp, top = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(lista.nome, fontWeight = FontWeight.Bold, color = if (lista.concluida) TextSecondary else TextPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Opções de ${lista.nome}", tint = TextSecondary) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = SurfaceDark) {
                                if (minha) DropdownMenuItem(text = { Text("Partilhar", color = TextPrimary) }, leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = AccentStart) }, onClick = { menu = false; listaParaPartilhar = lista })
                                DropdownMenuItem(
                                    text = { Text(if (isWidgetAtiva) "Já está no widget" else "Mostrar no widget", color = TextPrimary) },
                                    leadingIcon = { Icon(if (isWidgetAtiva) Icons.Default.Check else Icons.Default.Home, contentDescription = null, tint = AccentStart) },
                                    onClick = {
                                        menu = false
                                        prefs.edit().putString("widget_lista_selecionada_id", lista.id).apply(); listaWidgetAtivaId = lista.id
                                        Toast.makeText(contextoApp, "Esta lista aparece agora no widget.", Toast.LENGTH_SHORT).show()
                                        val intent = Intent(contextoApp, ListaComprasWidget::class.java).apply {
                                            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                                        }
                                        contextoApp.sendBroadcast(intent)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (minha) "Apagar" else "Sair da lista", color = ErrorColor) },
                                    leadingIcon = { Icon(if (minha) Icons.Default.DeleteOutline else Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = ErrorColor) },
                                    onClick = { menu = false; listaParaApagar = lista }
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (itensDestaLista.isEmpty()) "Ainda sem artigos" else "$comprados de ${itensDestaLista.size} comprados", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            if (totalGastoLista > 0f) Text(String.format(Locale.getDefault(), "%.2f €", totalGastoLista), color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (itensDestaLista.isNotEmpty()) LinearProgressIndicator(
                            progress = { comprados.toFloat() / itensDestaLista.size }, color = AccentStart, trackColor = BgDark, gapSize = 0.dp, drawStopIndicator = {},
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                        )
                        val partilha = if (!minha) "Partilhada por ${lista.criador}" else if (lista.membros.isNotEmpty() && lista.membros != lista.criador) "Partilhada com ${outrosMembros(lista.membros, lista.criador)}" else ""
                        if (partilha.isNotEmpty()) Text(partilha, color = TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (isWidgetAtiva) Text("No widget do ecrã inicial", color = AccentStart, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        listaParaApagar?.let { selListaParaApagar ->
            val souCriador = selListaParaApagar.criador == viewModel.utilizadorAtualEmail
            AlertDialog(
                onDismissRequest = { listaParaApagar = null }, containerColor = SurfaceDark,
                title = { Text(if (souCriador) "Apagar lista?" else "Sair da lista?", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text(if (souCriador) "A lista e todos os seus artigos serão apagados para todos os membros." else "Deixas de ter acesso a esta lista partilhada.", color = TextSecondary) },
                confirmButton = {
                    Button(onClick = { viewModel.apagarOuSairLista(selListaParaApagar); listaParaApagar = null }, colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)) { Text(if (souCriador) "Apagar" else "Sair", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { listaParaApagar = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        listaParaPartilhar?.let { selListaParaPartilhar ->
            AlertDialog(
                onDismissRequest = { listaParaPartilhar = null }, containerColor = SurfaceDark,
                title = { Text("Partilhar Lista", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        Text("Email de quem vai ter acesso:", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = emailPartilhaLista, onValueChange = { emailPartilhaLista = it }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (emailPartilhaLista.isNotBlank()) {
                            viewModel.partilharLista(selListaParaPartilhar, emailPartilhaLista.trim())
                            emailPartilhaLista = ""; listaParaPartilhar = null
                            Toast.makeText(contextoApp, "Lista partilhada!", Toast.LENGTH_SHORT).show()
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) { Text("Convidar") }
                },
                dismissButton = { TextButton(onClick = { listaParaPartilhar = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }
    }
}

@Composable
fun EcraDetalheLista(navController: androidx.navigation.NavController, viewModel: ArcaViewModel, listaId: String, listaNome: String) {
    var nomeItem by rememberSaveable { mutableStateOf("") }
    var qtdItem by rememberSaveable { mutableStateOf("1") }
    var precoItem by rememberSaveable { mutableStateOf("") }
    var lojaItem by rememberSaveable { mutableStateOf("Continente") }
    var categoriaItem by rememberSaveable { mutableStateOf("Carnes") }

    var maisDetalhes by rememberSaveable { mutableStateOf(false) }
    var modoSupermercado by rememberSaveable { mutableStateOf(false) }
    val activity = LocalContext.current as? android.app.Activity

    DisposableEffect(modoSupermercado) {
        if (modoSupermercado) {
            activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    val listaRealId = if (listaId == "geral" || listaId.contains("ID_GENERICO")) {
        viewModel.getMinhasListas().firstOrNull()?.id ?: "default_lista"
    } else { listaId }

    val listaAtual = viewModel.listasCompras.find { it.id == listaRealId }
    var valorGlobalInput by rememberSaveable { mutableStateOf(listaAtual?.valorGlobal?.toString() ?: "") }

    var itemParaEditar by remember { mutableStateOf<ItemCompra?>(null) }
    var editNome by rememberSaveable { mutableStateOf("") }
    var editQtd by rememberSaveable { mutableStateOf("") }
    var editPreco by rememberSaveable { mutableStateOf("") }
    var editLoja by rememberSaveable { mutableStateOf("") }

    var paraGuardar by remember { mutableStateOf(listOf<ItemCompra>()) }
    val contextoApp = LocalContext.current
    val lojasPortuguesas = listOf("Continente", "Pingo Doce", "Mercadona", "Lidl", "Auchan", "Makro", "Aldi", "El Corte Inglés", "Froiz", "Outra")

    // Foto do talão em resolução completa (antes usava a miniatura da câmara, ~200 px, e a IA não conseguia ler os preços).
    val ficheiroTalao = remember { java.io.File(contextoApp.cacheDir, "talao.jpg") }
    val uriTalao by remember { lazy { androidx.core.content.FileProvider.getUriForFile(contextoApp, "${contextoApp.packageName}.fileprovider", ficheiroTalao) } }
    val launcherFotoTalao = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) {
            val limites = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(ficheiroTalao.path, limites)
            var amostra = 1
            while (maxOf(limites.outWidth, limites.outHeight) / (amostra * 2) >= 1600) amostra *= 2
            val bitmap = android.graphics.BitmapFactory.decodeFile(ficheiroTalao.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = amostra })
            if (bitmap != null) viewModel.processarTalaoComGemini(bitmap, listaRealId)
            else Toast.makeText(contextoApp, "Não foi possível ler a foto do talão.", Toast.LENGTH_SHORT).show()
        }
    }
    // A câmara só pode ser aberta com a permissão dada (a app declara CAMERA; sem ela o Android fecha a app ao tirar a foto).
    val abrirCamaraTalao: () -> Unit = {
        try { launcherFotoTalao.launch(uriTalao) } catch (_: Exception) { Toast.makeText(contextoApp, "Não foi possível abrir a câmara.", Toast.LENGTH_SHORT).show() }
    }
    val permissaoCamaraTalao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) abrirCamaraTalao() else Toast.makeText(contextoApp, "Sem acesso à câmara não é possível ler o talão.", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(viewModel.erroIa) {
        viewModel.erroIa?.let {
            Toast.makeText(contextoApp, it, Toast.LENGTH_LONG).show()
            viewModel.erroIa = null
        }
    }

    val nomePesquisa = nomeItem.trim().lowercase(Locale.getDefault())
    val sugestaoCrowd = viewModel.historicoPrecos
        .filter { it.nomeProduto.lowercase(Locale.getDefault()) == nomePesquisa }
        .maxByOrNull { it.dataRegisto }

    val adicionar: () -> Unit = {
        if (nomeItem.isNotBlank()) {
            viewModel.adicionarItemCompra(ItemCompra(listaId = listaRealId, nome = nomeItem, quantidade = qtdItem.ifBlank { "1" }, preco = numero(precoItem), loja = if (lojaItem.isBlank() || lojaItem == "Outra") "Geral" else lojaItem, categoria = categoriaItem))
            nomeItem = ""; qtdItem = "1"; precoItem = ""
        }
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.offset(x = (-12).dp)) { Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar às listas", tint = AccentStart) }
            Text(listaAtual?.nome ?: listaNome, style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            FilterChip(
                selected = modoSupermercado,
                onClick = { modoSupermercado = !modoSupermercado },
                label = { Text(if (modoSupermercado) "Sair da loja" else "Modo loja", maxLines = 1) },
                modifier = Modifier.heightIn(min = 40.dp),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = SurfaceDark, labelColor = TextPrimary)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (viewModel.aProcessarTalao || viewModel.aGerarPrevisaoCompras) {
            Text(if (viewModel.aProcessarTalao) "A ler o talão…" else "A pensar em sugestões…", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(color = AccentStart, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }

        // No modo loja só ficam os artigos, grandes, para riscar com uma mão
        if (!modoSupermercado) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = nomeItem, onValueChange = { nomeItem = it }, placeholder = { Text("Juntar artigo", color = TextSecondary) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp), singleLine = true,
                    colors = TextFieldDefaults.colors(unfocusedContainerColor = SurfaceDark, focusedContainerColor = SurfaceDark, focusedIndicatorColor = AccentStart, unfocusedIndicatorColor = Color.Transparent),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { adicionar() })
                )
                FilledIconButton(onClick = adicionar, enabled = nomeItem.isNotBlank(), modifier = Modifier.size(56.dp), shape = RoundedCornerShape(16.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = AccentStart, contentColor = BgDark, disabledContainerColor = SurfaceDark, disabledContentColor = TextSecondary)) {
                    Icon(Icons.Default.Add, contentDescription = "Juntar à lista")
                }
            }
            if (sugestaoCrowd != null && nomeItem.isNotBlank()) {
                Surface(
                    color = AccentStart.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        precoItem = sugestaoCrowd.preco.toString()
                        lojaItem = sugestaoCrowd.loja
                    }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AccentStart, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preço Habitual: ${sugestaoCrowd.preco}€ no ${sugestaoCrowd.loja} (Tocar para usar)", color = AccentStart, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            TextButton(onClick = { maisDetalhes = !maisDetalhes }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(if (maisDetalhes) "Menos detalhes" else "$categoriaItem, ${lojaItem.ifBlank { "Geral" }}, quantidade ${qtdItem.ifBlank { "1" }}", color = AccentStart, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(if (maisDetalhes) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = if (maisDetalhes) null else "Mudar categoria, loja, quantidade e preço", tint = AccentStart)
            }
            if (maisDetalhes) {
            Text("Categoria", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Carnes", "Peixe", "Legumes", "Pratos Prontos", "Bebidas", "Geral").forEach { cat ->
                    FilterChip(
                        selected = categoriaItem == cat, onClick = { categoriaItem = cat },
                        label = { Text(cat, style = MaterialTheme.typography.bodySmall) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = SurfaceDark, labelColor = TextSecondary)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = qtdItem, onValueChange = { qtdItem = it }, label = { Text("Quantidade", color = TextSecondary) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = precoItem, onValueChange = { precoItem = it }, label = { Text("Preço (€)", color = TextSecondary) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }

            Text("Loja", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lojasPortuguesas.forEach { loja ->
                    val selecionada = lojaItem == loja
                    FilterChip(
                        selected = selecionada, onClick = { lojaItem = loja }, label = { Text(loja) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = SurfaceDark, labelColor = TextPrimary),
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selecionada, borderColor = GlassBorder, selectedBorderColor = AccentStart)
                    )
                }
            }

            if (lojaItem == "Outra") {
                var lojaCustom by rememberSaveable { mutableStateOf("") }
                OutlinedTextField(value = lojaCustom, onValueChange = { lojaCustom = it; lojaItem = it.ifBlank { "Geral" } }, placeholder = { Text("Nome da Loja...", color = TextSecondary) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            }

            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            val desta = viewModel.itensCompra.filter { it.listaId == listaRealId }
            Text(if (desta.isEmpty()) "Artigos" else "${desta.count { it.comprado }} de ${desta.size} comprados", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            val compradosAgora = viewModel.itensCompra.filter { it.listaId == listaRealId && it.comprado }
            if (compradosAgora.isNotEmpty()) {
                TextButton(onClick = { paraGuardar = compradosAgora }) { Text("Guardar em casa", color = AccentStart) }
                TextButton(onClick = {
                    compradosAgora.forEach { viewModel.apagarCompra(it) }
                    Toast.makeText(contextoApp, "${compradosAgora.size} artigo(s) removido(s).", Toast.LENGTH_SHORT).show()
                }) { Text("Limpar", color = AccentStart) }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        val meusItens = viewModel.itensCompra.filter { it.listaId == listaRealId }
        if (meusItens.isEmpty()) {
            Text("Escreve o primeiro artigo em cima, lê um talão ou pede sugestões em baixo.", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
        } else {
            if (modoSupermercado) {
                val itensAgrupados = meusItens.groupBy { it.categoria }
                itensAgrupados.forEach { (categoria, itens) ->
                    Text(categoria, color = AccentStart, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itens.forEach { item ->
                            val alpha by animateFloatAsState(targetValue = if (item.comprado) 0.4f else 1f, label = "")
                            Row(
                                modifier = Modifier.fillMaxWidth().animateContentSize().alpha(alpha).background(SurfaceDark, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).clickable { viewModel.alternarEstadoCompra(item) }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = item.comprado, onCheckedChange = { viewModel.alternarEstadoCompra(item) }, colors = CheckboxDefaults.colors(checkedColor = AccentStart))
                                Text(text = if (item.quantidade == "1") item.nome else "${item.quantidade} × ${item.nome}", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, textDecoration = if (item.comprado) TextDecoration.LineThrough else TextDecoration.None, modifier = Modifier.weight(1f).padding(start = 8.dp))
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    meusItens.forEach { item ->
                        val alpha by animateFloatAsState(targetValue = if (item.comprado) 0.4f else 1f, label = "")
                        Row(
                            modifier = Modifier.fillMaxWidth().animateContentSize().alpha(alpha).background(SurfaceDark, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Riscar") { viewModel.alternarEstadoCompra(item) }.padding(start = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = item.comprado, onCheckedChange = { viewModel.alternarEstadoCompra(item) }, colors = CheckboxDefaults.colors(checkedColor = AccentStart))
                            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(text = item.nome, color = TextPrimary, fontWeight = FontWeight.Medium, textDecoration = if (item.comprado) TextDecoration.LineThrough else TextDecoration.None)
                                val infoExtra = mutableListOf("${item.quantidade} un.", item.categoria)
                                if (item.preco != null) infoExtra.add(String.format(Locale.getDefault(), "%.2f €", item.preco))
                                if (item.loja.isNotBlank()) infoExtra.add(item.loja)
                                Text(text = infoExtra.joinToString(", "), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { itemParaEditar = item; editNome = item.nome; editQtd = item.quantidade; editPreco = item.preco?.toString() ?: ""; editLoja = item.loja }) {
                                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Editar ${item.nome}", tint = AccentStart)
                                }
                                if (item.comprado) {
                                    IconButton(onClick = { paraGuardar = listOf(item) }) { Icon(imageVector = Icons.Default.MoveToInbox, contentDescription = "Guardar ${item.nome} num espaço", tint = AccentStart) }
                                }
                                IconButton(onClick = { viewModel.apagarCompra(item) }) { Icon(imageVector = Icons.Default.Close, contentDescription = "Tirar ${item.nome}", tint = TextSecondary) }
                            }
                        }
                    }
                }
            }
        }

        if (!modoSupermercado) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(contextoApp, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) abrirCamaraTalao()
                        else permissaoCamaraTalao.launch(Manifest.permission.CAMERA)
                    }, modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark, contentColor = TextPrimary), shape = RoundedCornerShape(26.dp), contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, tint = AccentStart, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ler talão", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Button(
                    onClick = { viewModel.gerarPrevisaoComprasGemini(listaRealId) }, modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark, contentColor = TextPrimary), shape = RoundedCornerShape(26.dp), contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = AccentStart, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sugestões", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = valorGlobalInput,
                onValueChange = { valorGlobalInput = it; viewModel.atualizarValorGlobalLista(listaRealId, numero(it)) },
                label = { Text("Total pago no fim (€), se quiseres", color = TextSecondary) }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)
            )
        }

        itemParaEditar?.let { selItemParaEditar ->
            AlertDialog(
                onDismissRequest = { itemParaEditar = null }, containerColor = SurfaceDark,
                title = { Text("Editar Artigo", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = editNome, onValueChange = { editNome = it }, label = { Text("Nome", color = TextSecondary) }, shape = RoundedCornerShape(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = editQtd, onValueChange = { editQtd = it }, label = { Text("Qtd", color = TextSecondary) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                            OutlinedTextField(value = editPreco, onValueChange = { editPreco = it }, label = { Text("Preço (€)", color = TextSecondary) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                        }
                        OutlinedTextField(value = editLoja, onValueChange = { editLoja = it }, label = { Text("Loja", color = TextSecondary) }, shape = RoundedCornerShape(12.dp))
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (editNome.isNotBlank()) {
                            viewModel.atualizarItemCompra(selItemParaEditar.copy(nome = editNome, quantidade = editQtd.ifBlank { "1" }, preco = numero(editPreco), loja = editLoja.ifBlank { "Geral" }))
                        }
                        itemParaEditar = null
                    }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { itemParaEditar = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        if (paraGuardar.isNotEmpty()) {
            val minhasArcas = viewModel.getMinhasArcas()
            AlertDialog(
                onDismissRequest = { paraGuardar = emptyList() }, containerColor = SurfaceDark,
                title = { Text(if (paraGuardar.size == 1) "Guardar onde?" else "Guardar ${paraGuardar.size} artigos onde?", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    if (minhasArcas.isEmpty()) { Text("Não tens equipamentos criados.", color = TextSecondary) } else {
                        LazyColumn(modifier = Modifier.height(200.dp)) {
                            items(minhasArcas) { arca ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        paraGuardar.forEach { c ->
                                            viewModel.adicionarItem(ItemArca(arcaId = arca.id, nome = c.nome, quantidade = (c.quantidade.trim().toIntOrNull() ?: 1).coerceAtLeast(1), categoria = categoriaPara(c.categoria, arca.tipo), preco = c.preco))
                                        }
                                        Toast.makeText(contextoApp, "Guardado em ${arca.nome}.", Toast.LENGTH_SHORT).show()
                                        paraGuardar = emptyList()
                                    }.padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val iconVector = when(arca.tipo) {
                                        "Frigorífico" -> Icons.Default.Kitchen
                                        "Despensa" -> Icons.Default.Home
                                        else -> Icons.Default.AcUnit
                                    }
                                    Icon(imageVector = iconVector, contentDescription = null, tint = AccentStart, modifier = Modifier.size(20.dp).padding(end = 8.dp))
                                    Text(arca.nome, color = TextPrimary)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { paraGuardar = emptyList() }) { Text("Cancelar", color = TextSecondary) } }
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun EcraGastos(viewModel: ArcaViewModel) {
    val minhasListas = viewModel.getMinhasListas()
    val minhasArcas = viewModel.getMinhasArcas()

    val totalGeral = minhasListas.sumOf { lista ->
        if (lista.valorGlobal != null) lista.valorGlobal.toDouble()
        else viewModel.itensCompra.filter { it.listaId == lista.id }.sumOf { (it.preco ?: 0f).toDouble() }
    }.toFloat()

    val gastosPorEquipamento = minhasArcas.associate { arca ->
        arca.nome to viewModel.listaItens.filter { it.arcaId == arca.id }.sumOf { ((it.preco ?: 0f) * it.quantidade).toDouble() }.toFloat()
    }

    val idsMinhasListas = minhasListas.map { it.id }
    val meusItensCompra = viewModel.itensCompra.filter { idsMinhasListas.contains(it.listaId) }
    val itensFrequentes = viewModel.listaItens.groupBy { it.nome }.mapValues { it.value.sumOf { item -> item.quantidade } }.entries.sortedByDescending { it.value }.take(5)

    val valorGuardado = gastosPorEquipamento.values.sum()
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Text("Gastos", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 8.dp))

        Text(euros(totalGeral), color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.displayMedium, maxLines = 1)
        Text(
            if (totalGeral > 0f) if (minhasListas.size == 1) "na tua lista de compras" else "nas tuas ${minhasListas.size} listas de compras" else "Os preços das listas de compras somam aqui.",
            color = TextSecondary, style = MaterialTheme.typography.bodyLarge
        )

        TituloGrupo("Guardado em casa", if (valorGuardado > 0f) euros(valorGuardado) else null)
        if (gastosPorEquipamento.isEmpty()) Text("Cria um espaço no Stock para veres o valor do que tens.", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
        else GrupoLinhas {
            val maximo = gastosPorEquipamento.values.maxOrNull() ?: 0f
            gastosPorEquipamento.entries.forEachIndexed { i, (nome, valor) ->
                if (i > 0) LinhaDivisoria()
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(nome, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(euros(valor), color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    if (maximo > 0f) LinearProgressIndicator(
                        progress = { valor / maximo }, color = AccentStart, trackColor = BgDark, gapSize = 0.dp, drawStopIndicator = {},
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        TituloGrupo("O que mais tens")
        if (itensFrequentes.isEmpty()) Text("Aparece aqui quando juntares artigos ao Stock.", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
        else GrupoLinhas {
            itensFrequentes.forEachIndexed { i, (nome, qtd) ->
                if (i > 0) LinhaDivisoria()
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(nome, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("$qtd un.", color = TextSecondary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        val perdas = viewModel.desperdicios
        TituloGrupo("Desperdício", if (perdas.isEmpty()) null else "${perdas.size}")
        if (perdas.isEmpty()) Text("Ainda não deitaste nada fora por ter passado do prazo.", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
        else GrupoLinhas {
            perdas.take(5).forEachIndexed { i, d ->
                if (i > 0) LinhaDivisoria()
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(d.nomeItem, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("expirou a " + SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(d.dataExpiracao)), color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

/** Os outros membros, sem repetir quem criou. */
private fun outrosMembros(membros: String, criador: String) = membros.split(",").map { it.trim() }.filter { it.isNotEmpty() && it != criador }.joinToString(", ")

private fun euros(v: Float) = String.format(Locale.getDefault(), "%.2f €", v)

/** Peças comuns a Gastos e Definições: título de grupo, grupo de linhas e linha que se toca. */
@Composable
private fun TituloGrupo(titulo: String, valor: String? = null) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (valor != null) Text(valor, color = AccentStart, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun GrupoLinhas(conteudo: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SurfaceDark), content = conteudo)
}

@Composable
private fun LinhaDivisoria() = HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color.White.copy(alpha = 0.07f))

@Composable
private fun LinhaDefinicao(
    icone: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, detalhe: String?, cor: Color = AccentStart,
    ativo: Boolean = true, onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(enabled = ativo, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(titulo, color = if (cor == ErrorColor) ErrorColor else TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
            if (detalhe != null) Text(detalhe, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcraConfiguracoes(viewModel: ArcaViewModel) {
    var emailPartilha by rememberSaveable { mutableStateOf("") }
    var arcaParaPartilhar by remember { mutableStateOf<Arca?>(null) }
    var mostrarConfirmacaoDesperdicio by rememberSaveable { mutableStateOf(false) }
    var mostrarAjuda by rememberSaveable { mutableStateOf(false) }
    var mostrarConfirmacaoApagarConta by rememberSaveable { mutableStateOf(false) }
    var arcaParaApagar by remember { mutableStateOf<Arca?>(null) }

    val contextoApp = LocalContext.current
    val minhasArcas = viewModel.getMinhasArcas()

    var aProcurar by remember { mutableStateOf(false) }
    var encontrada by remember { mutableStateOf<NovaVersao?>(null) }
    val scopeAtualizacao = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Text("Definições", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 8.dp))

        GrupoLinhas {
            Row(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("A tua conta", color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                    Text(viewModel.utilizadorAtualEmail ?: "", color = TextSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { viewModel.logout() }) { Text("Terminar sessão", color = AccentStart, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        CartaoSubscricao(viewModel.utilizadorAtualEmail)

        TituloGrupo("Avisos de validade")
        GrupoLinhas {
            Row(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Avisar antes", color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                    Text("${viewModel.diasAvisoValidade} ${if (viewModel.diasAvisoValidade == 1) "dia" else "dias"} antes de passar do prazo", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(enabled = viewModel.diasAvisoValidade > 1, onClick = { viewModel.guardarDiasAviso(contextoApp, viewModel.diasAvisoValidade - 1) }) { Icon(Icons.Default.Remove, tint = AccentStart, contentDescription = "Menos um dia") }
                Text("${viewModel.diasAvisoValidade}", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.widthIn(min = 28.dp))
                IconButton(enabled = viewModel.diasAvisoValidade < 30, onClick = { viewModel.guardarDiasAviso(contextoApp, viewModel.diasAvisoValidade + 1) }) { Icon(Icons.Default.Add, tint = AccentStart, contentDescription = "Mais um dia") }
            }
        }

        TituloGrupo("Espaços e partilhas")
        if (minhasArcas.isEmpty()) Text("Ainda não tens espaços criados.", color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
        else GrupoLinhas {
            minhasArcas.forEachIndexed { i, arca ->
                val minha = arca.criador == viewModel.utilizadorAtualEmail
                if (i > 0) LinhaDivisoria()
                Row(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(when (arca.tipo) { "Frigorífico" -> Icons.Default.Kitchen; "Despensa" -> Icons.Default.Home; else -> Icons.Default.AcUnit }, contentDescription = null, tint = AccentStart, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(arca.nome, color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (!minha) "Partilhado por ${arca.criador}" else if (arca.membros.isNotEmpty() && arca.membros != arca.criador) "Partilhado com ${outrosMembros(arca.membros, arca.criador)}" else "Só tu",
                            color = TextSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (minha) IconButton(onClick = { arcaParaPartilhar = arca }) { Icon(Icons.Default.Share, contentDescription = "Partilhar ${arca.nome}", tint = AccentStart) }
                    IconButton(onClick = { arcaParaApagar = arca }) {
                        Icon(if (minha) Icons.Default.DeleteOutline else Icons.AutoMirrored.Filled.ExitToApp, contentDescription = if (minha) "Apagar ${arca.nome}" else "Sair de ${arca.nome}", tint = TextSecondary)
                    }
                }
            }
        }

        TituloGrupo("Dados e ajuda")
        GrupoLinhas {
            LinhaDefinicao(Icons.Default.IosShare, "Exportar o stock", "Envia a lista do que tens, em texto") {
                val texto = viewModel.gerarTextoInventario()
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, texto)
                    type = "text/plain"
                }
                try { contextoApp.startActivity(Intent.createChooser(sendIntent, "Exportar Inventário")) } catch (_: Exception) {}
            }
            LinhaDivisoria()
            LinhaDefinicao(Icons.Default.DeleteSweep, "Limpar o desperdício", "Apaga o histórico que aparece nos Gastos") { mostrarConfirmacaoDesperdicio = true }
            LinhaDivisoria()
            LinhaDefinicao(Icons.Default.SystemUpdate, if (aProcurar) "A procurar…" else "Procurar atualização", "Tens a versão ${BuildConfig.VERSION_NAME}", ativo = !aProcurar) {
                aProcurar = true
                scopeAtualizacao.launch {
                    val nova = procurarAtualizacao(); aProcurar = false
                    if (nova != null) encontrada = nova else Toast.makeText(contextoApp, "Já tens a versão mais recente.", Toast.LENGTH_SHORT).show()
                }
            }
            LinhaDivisoria()
            LinhaDefinicao(Icons.Default.MailOutline, "Ajuda e sugestões", "Escreve-nos se algo falhar ou faltar") {
                mostrarAjuda = true
            }
        }
        if (mostrarAjuda) AjudaDialogo(viewModel.utilizadorAtualEmail) { mostrarAjuda = false }
        encontrada?.let { DialogoAtualizacao(it) { encontrada = null } }

        Spacer(modifier = Modifier.height(28.dp))
        GrupoLinhas {
            LinhaDefinicao(Icons.Default.PersonRemove, "Apagar a minha conta", "Remove os teus dados para sempre", cor = ErrorColor) { mostrarConfirmacaoApagarConta = true }
        }

        arcaParaApagar?.let { selArcaParaApagar ->
            val souCriador = selArcaParaApagar.criador == viewModel.utilizadorAtualEmail
            AlertDialog(
                onDismissRequest = { arcaParaApagar = null }, containerColor = SurfaceDark,
                title = { Text(if (souCriador) "Apagar espaço?" else "Sair do espaço?", color = ErrorColor, fontWeight = FontWeight.Bold) },
                text = { Text(if (souCriador) "O espaço ${selArcaParaApagar.nome} e todos os artigos que contém serão apagados para todos os membros." else "Deixas de ter acesso a ${selArcaParaApagar.nome}.", color = TextPrimary) },
                confirmButton = {
                    Button(onClick = { viewModel.apagarOuSairArca(selArcaParaApagar); arcaParaApagar = null }, colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)) { Text(if (souCriador) "Apagar" else "Sair", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { arcaParaApagar = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        if (mostrarConfirmacaoDesperdicio) {
            AlertDialog(
                onDismissRequest = { mostrarConfirmacaoDesperdicio = false }, containerColor = SurfaceDark,
                title = { Text("Atenção", color = ErrorColor, fontWeight = FontWeight.Bold) },
                text = { Text("Tens a certeza que queres limpar todo o teu histórico de desperdícios? Esta ação não pode ser desfeita.", color = TextPrimary) },
                confirmButton = {
                    Button(onClick = {
                        viewModel.limparDesperdicios()
                        mostrarConfirmacaoDesperdicio = false
                        Toast.makeText(contextoApp, "Histórico limpo!", Toast.LENGTH_SHORT).show()
                    }, colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)) { Text("Limpar", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { mostrarConfirmacaoDesperdicio = false }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        if (mostrarConfirmacaoApagarConta) {
            AlertDialog(
                onDismissRequest = { mostrarConfirmacaoApagarConta = false }, containerColor = SurfaceDark,
                title = { Text("Apagar Conta", color = ErrorColor, fontWeight = FontWeight.Bold) },
                text = { Text("Isto apaga para sempre a tua conta e tudo o que criaste: espaços, artigos, listas, ementas, notas e gastos, também para quem os partilhava contigo. Dos espaços de outras pessoas, só sais.", color = TextPrimary) },
                confirmButton = {
                    Button(onClick = {
                        viewModel.apagarContaDefinitivamente { sucesso ->
                            if (!sucesso) Toast.makeText(contextoApp, "Por segurança, termina a sessão, volta a entrar e apaga a conta logo a seguir. Nada foi apagado.", Toast.LENGTH_LONG).show()
                        }
                        mostrarConfirmacaoApagarConta = false
                    }, colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)) { Text("Apagar para sempre", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { mostrarConfirmacaoApagarConta = false }) { Text("Cancelar", color = TextSecondary) } }
            )
        }

        arcaParaPartilhar?.let { selArcaParaPartilhar ->
            AlertDialog(
                onDismissRequest = { arcaParaPartilhar = null }, containerColor = SurfaceDark,
                title = { Text("Partilhar '${selArcaParaPartilhar.nome}'", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        Text("Email do utilizador:", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = emailPartilha, onValueChange = { emailPartilha = it }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (emailPartilha.isNotBlank()) {
                            viewModel.partilharArcaIndividual(selArcaParaPartilhar, emailPartilha.trim())
                            emailPartilha = ""; arcaParaPartilhar = null
                            Toast.makeText(contextoApp, "Arca partilhada com sucesso!", Toast.LENGTH_SHORT).show()
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)) { Text("Convidar") }
                },
                dismissButton = { TextButton(onClick = { arcaParaPartilhar = null }) { Text("Cancelar", color = TextSecondary) } }
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}// ---------- PLANO: 24 horas grátis, depois 1 €/mês ou 10 €/ano ----------
// O servidor da AW (appEstado) confirma a conta Google e procura o pagamento no Stripe.
// Sem internet vale a última resposta guardada (o teste acaba à hora certa; o pago tem 7 dias de folga).
private const val PLANO_API = "https://europe-west1-aw-sites-e31c3.cloudfunctions.net/"

private data class EstadoPlano(
    val estado: String, val fimTeste: Long = 0L, val ate: Long = 0L,
    val link: String = "", val linkAno: String = "", val email: String = "",
    val cancelada: Boolean = false
)

private fun prefsPlano(ctx: Context) = ctx.getSharedPreferences("FreezerPlano", Context.MODE_PRIVATE)

private fun inicioPlano(ctx: Context): Long {
    val p = prefsPlano(ctx)
    val v = p.getLong("inicio", 0L)
    if (v > 0L) return v
    val agora = System.currentTimeMillis()
    p.edit().putLong("inicio", agora).apply()
    return agora
}

private fun planoDeJson(j: JSONObject) = EstadoPlano(
    j.optString("estado"), j.optLong("fimTeste"), j.optLong("ate"),
    j.optString("link"), j.optString("linkAno"), j.optString("email"), j.optBoolean("cancelada")
)

private fun planoGuardado(ctx: Context, email: String?): EstadoPlano? {
    val s = prefsPlano(ctx).getString("ultimo", null) ?: return null
    val p = runCatching { planoDeJson(JSONObject(s)) }.getOrNull() ?: return null
    return if (email != null && p.email == email) p else null
}

private suspend fun pedirPlano(ctx: Context, pago: Boolean): EstadoPlano? = withContext(Dispatchers.IO) {
    try {
        val user = FirebaseAuth.getInstance().currentUser ?: return@withContext null
        val tok = user.getIdToken(false).aguardar().token ?: return@withContext null
        val url = URL(PLANO_API + "appEstado?app=freezer&inicio=" + inicioPlano(ctx) + (if (pago) "&pago=1" else ""))
        val c = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 25_000
            setRequestProperty("Authorization", "Bearer $tok")
        }
        try {
            if (c.responseCode != 200) return@withContext null
            val j = JSONObject(c.inputStream.bufferedReader().readText())
            j.put("email", user.email ?: "")
            prefsPlano(ctx).edit().putString("ultimo", j.toString()).apply()
            planoDeJson(j)
        } finally { c.disconnect() }
    } catch (e: Exception) { null }
}

private fun planoBloqueia(p: EstadoPlano?): Boolean {
    if (p == null) return false
    val agora = System.currentTimeMillis()
    return when (p.estado) {
        "pagar" -> true
        "teste" -> p.fimTeste in 1 until agora
        "pago" -> p.ate > 0L && agora > p.ate + 7 * 86_400_000L
        else -> false
    }
}

@Composable
fun PortaoPlano(viewModel: ArcaViewModel, retomar: Int, conteudo: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val email = viewModel.utilizadorAtualEmail
    var plano by remember(email) { mutableStateOf(planoGuardado(ctx, email)) }
    LaunchedEffect(email, retomar) { pedirPlano(ctx, false)?.let { plano = it } }
    if (planoBloqueia(plano)) EcraPagar(plano!!, viewModel) { novo -> plano = novo } else conteudo()
}

@Composable
private fun EcraPagar(plano: EstadoPlano, viewModel: ArcaViewModel, onNovo: (EstadoPlano) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var aConfirmar by remember { mutableStateOf(false) }
    fun abrir(url: String) {
        if (url.isBlank()) { Toast.makeText(ctx, "Sem ligação. Tenta outra vez daqui a pouco.", Toast.LENGTH_LONG).show(); return }
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
    }
    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(AccentStart.copy(alpha = 0.16f), BgDark, BgDark), endY = 1400f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)).background(SurfaceDark).border(1.dp, AestheticGradient, RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(imageVector = Icons.Default.AcUnit, contentDescription = null, tint = AccentStart, modifier = Modifier.size(52.dp)) }
            Spacer(modifier = Modifier.height(24.dp))
            Text("O teu dia grátis acabou", fontWeight = FontWeight.Bold, color = TextPrimary, style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "O Freezer custa 1 € por mês, ou 10 € por ano (dois meses grátis). Cancelas quando quiseres. Os teus dados ficam guardados.",
                color = TextSecondary, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(36.dp))
            Button(
                onClick = { abrir(plano.link) },
                modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent), contentPadding = PaddingValues()
            ) {
                Box(modifier = Modifier.fillMaxSize().background(AestheticGradient, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                    Text("Pagar 1 € por mês", fontWeight = FontWeight.Bold, color = BgDark)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = { abrir(plano.linkAno) },
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)
            ) { Text("10 € por ano", fontWeight = FontWeight.Bold, color = TextPrimary) }
            Spacer(modifier = Modifier.height(20.dp))
            TextButton(
                enabled = !aConfirmar,
                onClick = {
                    aConfirmar = true
                    scope.launch {
                        val r = pedirPlano(ctx, true)
                        aConfirmar = false
                        if (r != null) onNovo(r)
                        if (r == null || planoBloqueia(r))
                            Toast.makeText(ctx, "Ainda não encontrámos o pagamento. Se acabaste de pagar, espera um minuto e tenta outra vez.", Toast.LENGTH_LONG).show()
                    }
                }
            ) { Text(if (aConfirmar) "A confirmar…" else "Já paguei", color = AccentStart, fontWeight = FontWeight.Bold) }
            TextButton(onClick = { viewModel.logout() }) { Text("Entrar com outra conta", color = TextSecondary) }
        }
    }
}

// abre o portal do Stripe para gerir ou cancelar a subscrição (devolve o link, ou a mensagem de erro do servidor)
private suspend fun linkGerirSubscricao(): Pair<String?, String?> = withContext(Dispatchers.IO) {
    try {
        val user = FirebaseAuth.getInstance().currentUser ?: return@withContext null to "Entra com a tua conta Google."
        val tok = user.getIdToken(false).aguardar().token ?: return@withContext null to "Entra com a tua conta Google."
        val c = (URL(PLANO_API + "appGerir?app=freezer").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 25_000
            setRequestProperty("Authorization", "Bearer $tok")
        }
        try {
            val ok = c.responseCode == 200
            val corpo = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            val j = runCatching { JSONObject(corpo) }.getOrNull()
            if (ok) j?.optString("url")?.takeIf { it.isNotBlank() } to null
            else null to (j?.optString("erro")?.takeIf { it.isNotBlank() } ?: "Não foi possível abrir a gestão da subscrição.")
        } finally { c.disconnect() }
    } catch (e: Exception) { null to "Sem ligação. Tenta outra vez daqui a pouco." }
}

@Composable
private fun CartaoSubscricao(email: String?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var plano by remember(email) { mutableStateOf(planoGuardado(ctx, email)) }
    var aAbrir by remember { mutableStateOf(false) }
    LaunchedEffect(email) { pedirPlano(ctx, false)?.let { plano = it } }
    val fmt = remember { java.text.SimpleDateFormat("d/MM/yyyy HH:mm", java.util.Locale("pt", "PT")) }
    fun abrir(url: String) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {} }
    val p = plano
    val texto = when (p?.estado) {
        "pago" -> if (p.ate > 0L) (if (p.cancelada) "Cancelada. Tens acesso até " else "Paga. Renova a ") + fmt.format(java.util.Date(p.ate)) + "." else "Paga."
        "teste" -> "Período grátis até " + fmt.format(java.util.Date(p.fimTeste)) + ". Depois 1 € por mês ou 10 € por ano."
        "gratis" -> "Grátis nesta conta."
        "pagar" -> "Sem subscrição ativa."
        else -> "A confirmar…"
    }
    GrupoLinhas {
        Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Text("Subscrição", color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
            Text(texto, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            if (p?.estado == "teste" || p?.estado == "pagar") {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        enabled = p.link.isNotBlank(), onClick = { abrir(p.link) },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = AccentStart.copy(alpha = 0.16f), contentColor = AccentStart)
                    ) { Text("1 € por mês") }
                    OutlinedButton(enabled = p.linkAno.isNotBlank(), onClick = { abrir(p.linkAno) }) { Text("10 € por ano", color = TextPrimary) }
                }
            }
            if (p?.estado == "pago") {
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    enabled = !aAbrir,
                    onClick = {
                        aAbrir = true
                        scope.launch {
                            val (url, erro) = linkGerirSubscricao()
                            aAbrir = false
                            if (url != null) abrir(url) else Toast.makeText(ctx, erro, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = AccentStart.copy(alpha = 0.16f), contentColor = AccentStart)
                ) { Text(if (aAbrir) "A abrir…" else "Gerir ou cancelar") }
            }
        }
    }
}
