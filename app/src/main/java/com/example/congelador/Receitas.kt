package com.example.congelador

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

// ---------- RECEITAS COM O QUE HÁ EM CASA (IA) ----------
// Só vão para a IA os nomes, categorias, quantidades e dias de validade dos artigos. Nada é guardado.

data class Receita(
    val nome: String,
    val minutos: Int,
    val usa: List<ItemArca>,
    val outros: List<String>,
    val passos: List<String>,
    val descongelar: Boolean
) {
    fun ingredientes(): String = (usa.map { it.nome } + outros).joinToString(", ")
}

/** Artigos dentro da validade, os que acabam primeiro à frente. Os expirados ficam de fora. */
private fun artigosParaReceitas(viewModel: ArcaViewModel): List<ItemArca> =
    viewModel.listaItens
        .filter { it.quantidade > 0 && (it.dataValidade == null || diasAte(it.dataValidade) >= 0) }
        .sortedBy { it.dataValidade?.let { d -> diasAte(d) } ?: Int.MAX_VALUE }
        .distinctBy { it.nome.trim().lowercase() }
        .take(60)

private suspend fun pedirReceitas(viewModel: ArcaViewModel, artigos: List<ItemArca>, regime: String, evitar: List<String>): List<Receita> {
    val arcas = viewModel.getMinhasArcas()
    val lista = artigos.mapIndexed { i, item ->
        val tipo = arcas.find { it.id == item.arcaId }?.tipo ?: "Arca"
        val dias = item.dataValidade?.let { diasAte(it) }
        val validade = when {
            dias == null -> ""
            dias == 0 -> ", acaba hoje"
            dias <= 3 -> ", acaba em $dias dias (usar já)"
            else -> ", acaba em $dias dias"
        }
        "${i + 1}. ${item.nome} (${item.categoria}, ${item.quantidade} un., ${tipo.lowercase()}$validade)"
    }.joinToString("\n")

    val pedido = buildString {
        append("Tenho isto em casa (número. artigo):\n").append(lista).append("\n\n")
        append("Sugere 4 receitas para o ").append(regime.lowercase()).append(", caseiras e simples, em português de Portugal. ")
        append("Cada receita usa pelo menos um artigo da lista, de preferência os que acabam primeiro. ")
        append("Podes assumir básicos de despensa (sal, azeite, alho, cebola, arroz, massa, batata) e põe-nos em \"outros\". ")
        if (evitar.isNotEmpty()) append("Não repitas estas: ").append(evitar.joinToString("; ")).append(". ")
        append("Responde só com JSON neste formato: ")
        append("{\"receitas\":[{\"nome\":\"...\",\"minutos\":30,\"usa\":[1,4],\"outros\":[\"cebola\"],\"passos\":[\"...\"]}]}. ")
        append("\"usa\" tem os números dos artigos da lista. Entre 3 e 6 passos curtos.")
    }

    val json = JSONObject().apply {
        val modelo = escolherModelo(MODELOS_TEXTO)
        put("model", modelo)
        put("temperature", 0.7)
        // Sem limite de tokens: os modelos que "pensam" antes de responder gastam parte do limite a pensar
        // e a resposta saía cortada a meio. Com pouco raciocínio a resposta também chega mais depressa.
        if (modelo.startsWith("openai/gpt-oss")) put("reasoning_effort", "low")
        put("messages", JSONArray()
            .put(JSONObject().put("role", "system").put("content", "És um cozinheiro português prático. Respondes apenas com JSON válido, sem texto antes nem depois."))
            .put(JSONObject().put("role", "user").put("content", pedido)))
    }
    val resposta = chamarGroqApi(json)
    val inicio = resposta.indexOf('{')
    val fim = resposta.lastIndexOf('}')
    if (inicio < 0 || fim <= inicio) throw IllegalStateException("A IA não devolveu receitas. Tenta outra vez.")
    val receitas = try { JSONObject(resposta.substring(inicio, fim + 1)).optJSONArray("receitas") ?: JSONArray() }
        catch (_: org.json.JSONException) { throw IllegalStateException("A resposta da IA veio incompleta. Tenta outra vez.") }

    fun textos(a: JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { a!!.optString(it).trim().ifBlank { null } }

    return (0 until receitas.length()).mapNotNull { i ->
        val r = receitas.optJSONObject(i) ?: return@mapNotNull null
        val nome = r.optString("nome").trim()
        if (nome.isBlank()) return@mapNotNull null
        val numeros = r.optJSONArray("usa")
        val usados = (0 until (numeros?.length() ?: 0)).mapNotNull { artigos.getOrNull(numeros!!.optInt(it, 0) - 1) }.distinct()
        Receita(
            nome = nome,
            minutos = r.optInt("minutos", 0),
            usa = usados,
            outros = textos(r.optJSONArray("outros")),
            passos = textos(r.optJSONArray("passos")),
            descongelar = usados.any { item -> arcas.find { it.id == item.arcaId }?.tipo == "Arca" }
        )
    }.distinctBy { it.nome.lowercase() }.ifEmpty { throw IllegalStateException("A IA não devolveu receitas. Tenta outra vez.") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SugestaoReceitas(
    viewModel: ArcaViewModel,
    destino: String,
    onFechar: () -> Unit,
    onGuardar: (regime: String, receita: Receita) -> Unit
) {
    val scope = rememberCoroutineScope()
    var regime by rememberSaveable { mutableStateOf("Jantar") }
    var aPensar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var receitas by remember { mutableStateOf(listOf<Receita>()) }
    var aberta by remember { mutableStateOf<String?>(null) }
    val guardadas = remember { mutableStateListOf<String>() }
    val artigos = artigosParaReceitas(viewModel)

    fun pedir() {
        if (aPensar) return
        aPensar = true; erro = null
        val anteriores = receitas.map { it.nome }
        scope.launch {
            try {
                receitas = pedirReceitas(viewModel, artigos, regime, anteriores)
                aberta = null
            } catch (e: Exception) {
                val codigo = Regex("Erro Groq \\((\\d+)\\)").find(e.message.orEmpty())?.groupValues?.get(1)
                erro = when {
                    e is IllegalStateException -> e.message
                    codigo == "401" || codigo == "403" -> "A chave da IA foi recusada ($codigo). É preciso pôr uma chave válida no segredo GROQ_API_KEY do GitHub."
                    codigo == "429" -> "A IA atingiu o limite de pedidos. Tenta daqui a um minuto."
                    codigo != null -> "A IA devolveu um erro ($codigo). Tenta de novo."
                    else -> "Não foi possível usar a IA. Verifica a ligação e tenta de novo. (${e.javaClass.simpleName})"
                }
            } finally {
                aPensar = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onFechar, containerColor = BgDark) {
        LazyColumn(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Text("Receitas com o que tens", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (artigos.isEmpty()) "Não há artigos dentro da validade nos teus espaços."
                    else "Ideias a partir de ${artigos.size} artigos, primeiro os que acabam mais cedo. Os expirados ficam de fora.",
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("Almoço", "Jantar").forEach { r ->
                        FilterChip(
                            selected = regime == r, onClick = { regime = r }, label = { Text(r) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = SurfaceDark, labelColor = TextSecondary)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { pedir() }, enabled = !aPensar && artigos.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentStart, contentColor = BgDark)
                    ) {
                        if (aPensar) CircularProgressIndicator(Modifier.size(16.dp), color = BgDark, strokeWidth = 2.dp)
                        else Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (receitas.isEmpty()) "Sugerir" else "Outras ideias", fontWeight = FontWeight.Bold)
                    }
                }
            }
            erro?.let { item { Text(it, color = ErrorColor, style = MaterialTheme.typography.bodySmall) } }
            if (aPensar && receitas.isEmpty()) {
                item { Text("A pensar em receitas...", color = TextSecondary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 24.dp)) }
            }
            items(receitas, key = { it.nome }) { receita ->
                val expandida = aberta == receita.nome
                Card(
                    modifier = Modifier.fillMaxWidth().border(0.5.dp, GlassBorder, RoundedCornerShape(16.dp)).clickable { aberta = if (expandida) null else receita.nome },
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(receita.nome, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (receita.minutos > 0) Text("${receita.minutos} min", color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                        if (receita.usa.isNotEmpty()) {
                            Text("Dos teus espaços: " + receita.usa.joinToString(", ") { it.nome }, color = AccentStart, style = MaterialTheme.typography.bodySmall)
                        }
                        if (receita.outros.isNotEmpty()) {
                            Text("Também precisas: " + receita.outros.joinToString(", "), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        if (receita.descongelar) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AcUnit, contentDescription = null, tint = WarnColor, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tirar da arca com antecedência", color = WarnColor, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (expandida) {
                            HorizontalDivider(color = GlassBorder, modifier = Modifier.padding(vertical = 4.dp))
                            receita.passos.forEachIndexed { i, passo ->
                                Text("${i + 1}. $passo", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (expandida) "Esconder passos" else "Ver passos", color = TextSecondary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                            val jaGuardada = receita.nome in guardadas
                            TextButton(
                                onClick = { onGuardar(regime, receita); guardadas.add(receita.nome) }, enabled = !jaGuardada
                            ) { Text(if (jaGuardada) "Na ementa" else "Pôr na ementa", color = if (jaGuardada) TextSecondary else AccentStart, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
            if (receitas.isNotEmpty()) {
                item { Text("\"Pôr na ementa\" guarda no $destino. Receitas sugeridas por IA: confirma sempre o estado dos alimentos.", color = TextSecondary, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}
