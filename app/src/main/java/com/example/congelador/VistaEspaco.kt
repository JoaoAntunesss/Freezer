package com.example.congelador

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// ---------- FOTOS DOS PRODUTOS (Open Food Facts, pelo código de barras) ----------
// Nada é guardado no Firebase: a foto é pedida pelo código e fica em memória enquanto a app está aberta.
private val fotos = LruCache<String, ImageBitmap>(60)
private val semFoto = mutableSetOf<String>()

private fun abrir(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    setRequestProperty("User-Agent", "Freezer-Android (github.com/JoaoAntunesss/Freezer)")
    connectTimeout = 8_000; readTimeout = 8_000
}

private suspend fun fotoDoProduto(codigo: String): ImageBitmap? = withContext(Dispatchers.IO) {
    fotos.get(codigo)?.let { return@withContext it }
    if (codigo.length < 8 || !codigo.all { it.isDigit() } || synchronized(semFoto) { codigo in semFoto }) return@withContext null
    try {
        val pedido = abrir("https://world.openfoodfacts.org/api/v2/product/$codigo.json?fields=image_front_small_url")
        if (pedido.responseCode == 404) { synchronized(semFoto) { semFoto.add(codigo) }; return@withContext null }
        val endereco = JSONObject(pedido.inputStream.bufferedReader().use { it.readText() })
            .optJSONObject("product")?.optString("image_front_small_url").orEmpty()
        if (!endereco.startsWith("https://")) { synchronized(semFoto) { semFoto.add(codigo) }; return@withContext null }
        abrir(endereco).inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also { fotos.put(codigo, it) }
    } catch (_: Exception) { null } // sem internet: fica o desenho e tenta outra vez mais tarde
}

/** Imagem de uma embalagem, para artigos sem foto. Depende da categoria. */
private fun embalagem(categoria: String): Int = when (categoria) {
    "Bebidas" -> R.drawable.emb_bebidas
    "Carnes" -> R.drawable.emb_carnes
    "Peixe" -> R.drawable.emb_peixe
    "Legumes" -> R.drawable.emb_legumes
    "Lacticínios", "Laticínios" -> R.drawable.emb_lacteos
    "Enlatados" -> R.drawable.emb_enlatados
    "Massas e Arroz" -> R.drawable.emb_massas
    "Mercearia" -> R.drawable.emb_mercearia
    "Pequeno-almoço" -> R.drawable.emb_pequeno
    "Snacks" -> R.drawable.emb_snacks
    "Limpeza" -> R.drawable.emb_limpeza
    "Pratos Prontos" -> R.drawable.emb_prontos
    else -> R.drawable.emb_geral
}

private val Tinta = Color(0xFF0F172A)

private fun textoCurto(dias: Int): String = when { dias < 0 -> "Expirado"; dias == 0 -> "Hoje"; dias == 1 -> "Amanhã"; else -> "$dias dias" }

/** Um produto na sua categoria. */
@Composable
private fun Produto(item: ItemArca, diasAviso: Int, modifier: Modifier = Modifier) {
    val codigo = item.codigoBarras.orEmpty()
    val fotoPropria = remember(item.foto) { fotoDoArtigo(item.foto) }
    val foto by produceState<ImageBitmap?>(fotoPropria ?: fotos.get(codigo), codigo, fotoPropria) { value = fotoPropria ?: fotoDoProduto(codigo) }
    val dias = item.dataValidade?.let { diasAte(it) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(14.dp)).background(if (foto != null) Color.White else Color.White.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) {
            val imagem = foto
            if (imagem != null) Image(imagem, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
            else Image(painterResource(embalagem(item.categoria)), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(58.dp))
            if (item.quantidade > 1) Text("${item.quantidade}", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(BgDark, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
        }
        Text(item.nome, color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        // O estado vai por texto e por cor, não só por cor
        if (dias != null && dias <= diasAviso) Text(textoCurto(dias), color = if (dias < 0) ErrorColor else WarnColor, fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Uma categoria: tocar abre a lista completa. */
@Composable
private fun Categoria(nome: String, itens: List<ItemArca>, diasAviso: Int, onAbrir: () -> Unit) {
    val lugares = 4
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SurfaceDark)
            .clickable(onClickLabel = "Abrir $nome", onClick = onAbrir).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(nome, color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(if (itens.size > lugares) "Ver todos (${itens.size})" else "Abrir", color = AccentStart, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.labelLarge)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            val visiveis = itens.take(lugares)
            visiveis.forEach { Produto(it, diasAviso, Modifier.weight(1f)) }
            repeat(lugares - visiveis.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * O que está dentro do espaço, arrumado por categoria. O desenho do espaço fica no [PainelEspaco].
 * [cartao] é o cartão de artigo que a app já usa, para as ações serem as mesmas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VistaEspaco(arca: Arca, itens: List<ItemArca>, diasAviso: Int, cartao: @Composable (ItemArca) -> Unit) {
    var aberto by remember(arca.id) { mutableStateOf<String?>(null) }
    // Os itens chegam ordenados por validade, por isso o que acaba primeiro fica à vista
    val grupos = itens.groupBy { it.categoria }.toList()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (grupos.isEmpty()) Text(
            "Ainda não há nada aqui. Lê um código de barras, diz o que guardaste ou toca no + para escrever.",
            color = TextSecondary, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().padding(24.dp)
        )
        grupos.forEach { (nome, lista) -> Categoria(nome, lista, diasAviso) { aberto = nome } }
        if (itens.any { !it.codigoBarras.isNullOrBlank() && it.foto.isNullOrBlank() }) {
            Text("Fotos: Open Food Facts (CC BY-SA)", color = TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }

    aberto?.let { nome ->
        val lista = itens.filter { it.categoria == nome }
        if (lista.isEmpty()) { LaunchedEffect(nome) { aberto = null } }
        else ModalBottomSheet(onDismissRequest = { aberto = null }, containerColor = BgDark) {
            LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
                item { Text(nome, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) }
                items(lista, key = { it.id }) { cartao(it) }
            }
        }
    }
}
