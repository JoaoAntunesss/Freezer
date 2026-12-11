package com.example.congelador

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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

/** Embalagem desenhada, para artigos sem foto. A forma depende da categoria. */
@Composable
private fun Embalagem(categoria: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun bloco(x: Float, y: Float, lw: Float, lh: Float, cor: Color, raio: Float = 0.08f) =
            drawRoundRect(cor, Offset(w * x, h * y), Size(w * lw, h * lh), CornerRadius(w * raio))
        val rotulo = Color.White.copy(alpha = 0.85f)
        when (categoria) {
            "Bebidas" -> { bloco(0.42f, 0.02f, 0.16f, 0.22f, Color(0xFF1D4ED8)); bloco(0.30f, 0.20f, 0.40f, 0.80f, Color(0xFF3B82F6), 0.14f); bloco(0.30f, 0.50f, 0.40f, 0.24f, rotulo, 0f) }
            "Carnes" -> { bloco(0.04f, 0.38f, 0.92f, 0.56f, Color(0xFFE2E8F0)); bloco(0.12f, 0.46f, 0.76f, 0.40f, Color(0xFFDC6B6B), 0.18f); bloco(0.52f, 0.56f, 0.28f, 0.20f, rotulo) }
            "Peixe" -> { bloco(0.08f, 0.18f, 0.84f, 0.78f, Color(0xFF38BDF8), 0.14f); drawOval(rotulo, Offset(w * 0.22f, h * 0.45f), Size(w * 0.44f, h * 0.26f)); bloco(0.62f, 0.48f, 0.14f, 0.20f, rotulo) }
            "Legumes" -> { bloco(0.12f, 0.14f, 0.76f, 0.82f, Color(0xFF4D9F4A), 0.16f); bloco(0.12f, 0.14f, 0.76f, 0.09f, Color(0xFF2F6B2E), 0f); drawCircle(rotulo, w * 0.20f, Offset(w * 0.5f, h * 0.60f)) }
            "Enlatados" -> { bloco(0.18f, 0.30f, 0.64f, 0.66f, Color(0xFF94A3B8), 0.10f); bloco(0.18f, 0.44f, 0.64f, 0.34f, Color(0xFFD97706), 0f); bloco(0.14f, 0.26f, 0.72f, 0.07f, Color(0xFF64748B), 0.04f) }
            "Massas e Arroz" -> { bloco(0.20f, 0.08f, 0.60f, 0.88f, Color(0xFFFDE68A), 0.10f); bloco(0.20f, 0.08f, 0.60f, 0.16f, Color(0xFF1D4ED8), 0.04f); bloco(0.28f, 0.42f, 0.44f, 0.30f, rotulo) }
            "Mercearia" -> { bloco(0.22f, 0.20f, 0.56f, 0.76f, Color(0xFFB45309), 0.14f); bloco(0.30f, 0.12f, 0.40f, 0.12f, Color(0xFF78350F), 0.06f); bloco(0.28f, 0.46f, 0.44f, 0.26f, rotulo) }
            "Pequeno-almoço" -> { bloco(0.16f, 0.06f, 0.68f, 0.90f, Color(0xFFF59E0B), 0.06f); drawCircle(rotulo, w * 0.16f, Offset(w * 0.5f, h * 0.48f)) }
            "Snacks" -> { bloco(0.12f, 0.24f, 0.76f, 0.70f, Color(0xFFEF4444), 0.20f); bloco(0.12f, 0.24f, 0.76f, 0.08f, Color(0xFFB91C1C), 0f); bloco(0.30f, 0.46f, 0.40f, 0.22f, rotulo) }
            "Limpeza" -> { bloco(0.42f, 0.04f, 0.16f, 0.18f, Color(0xFF16A34A)); bloco(0.24f, 0.18f, 0.52f, 0.78f, Color(0xFF22C55E), 0.18f); bloco(0.32f, 0.48f, 0.36f, 0.22f, rotulo) }
            "Pratos Prontos" -> { bloco(0.06f, 0.24f, 0.88f, 0.70f, Color(0xFFE08A2E)); bloco(0.14f, 0.34f, 0.72f, 0.26f, rotulo) }
            else -> { bloco(0.16f, 0.14f, 0.68f, 0.14f, Color(0xFF64748B)); bloco(0.20f, 0.28f, 0.60f, 0.68f, Color(0xFFA78BFA), 0.14f); bloco(0.28f, 0.48f, 0.44f, 0.24f, rotulo) }
        }
    }
}

private val Tinta = Color(0xFF0F172A)

/** Um produto pousado na prateleira ou no cesto. */
@Composable
private fun Produto(item: ItemArca, diasAviso: Int, modifier: Modifier = Modifier) {
    val codigo = item.codigoBarras.orEmpty()
    val fotoPropria = remember(item.foto) { fotoDoArtigo(item.foto) }
    val foto by produceState<ImageBitmap?>(fotoPropria ?: fotos.get(codigo), codigo, fotoPropria) { value = fotoPropria ?: fotoDoProduto(codigo) }
    val dias = item.dataValidade?.let { diasAte(it) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp)) {
            val imagem = foto
            if (imagem != null) Image(imagem, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)))
            else Embalagem(item.categoria, Modifier.fillMaxSize())
            if (item.quantidade > 1) Text("×${item.quantidade}", color = Color.White, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.TopEnd).background(Tinta, RoundedCornerShape(8.dp)).padding(horizontal = 4.dp))
        }
        Text(item.nome, color = Tinta, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        // O estado vai por texto e por cor, não só por cor
        if (dias != null && dias <= diasAviso) Text(textoValidade(dias), color = Color.White, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.background(if (dias < 0) Color(0xFFB91C1C) else Color(0xFF92400E), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp))
    }
}

/** Prateleira (frigorífico) ou cesto (arca): tocar abre a lista completa dessa categoria. */
@Composable
private fun Compartimento(nome: String, itens: List<ItemArca>, diasAviso: Int, lugares: Int, cesto: Boolean, onAbrir: () -> Unit, modifier: Modifier = Modifier, madeira: Boolean = false) {
    val forma = if (cesto) RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 16.dp, bottomEnd = 16.dp) else RoundedCornerShape(4.dp)
    Column(
        modifier.clip(forma)
            .background(if (madeira) Color(0xFFFFF7ED).copy(alpha = 0.35f) else Color.White.copy(alpha = if (cesto) 0.55f else 0.25f))
            .then(if (cesto) Modifier.border(2.dp, Color(0xFF94A3B8), forma) else Modifier)
            .clickable(onClickLabel = "Abrir $nome", onClick = onAbrir)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(nome, color = Tinta, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Text(if (itens.size > lugares) "ver ${itens.size}" else "${itens.size}", color = Color(0xFF334155), style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            val visiveis = itens.take(lugares)
            visiveis.forEach { Produto(it, diasAviso, Modifier.weight(1f)) }
            repeat(lugares - visiveis.size) { Spacer(Modifier.weight(1f)) }
        }
        // rebordo de vidro da prateleira
        if (madeira) Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(10.dp).background(Brush.verticalGradient(listOf(Color(0xFFD6A46B), Color(0xFFA16A35), Color(0xFF7C4A1E)))))
        else if (!cesto) Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(7.dp).background(Brush.verticalGradient(listOf(Color.White, Color(0xFF7DB6D9)))))
        else Spacer(Modifier.height(8.dp))
    }
}

/**
 * Frigorífico (vertical, com prateleiras) ou arca (horizontal, com a tampa aberta e cestos).
 * [cartao] é o cartão de artigo que a app já usa, para as ações serem as mesmas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VistaEspaco(
    arca: Arca,
    itens: List<ItemArca>,
    diasAviso: Int,
    volumeOcupado: Float,
    cartao: @Composable (ItemArca) -> Unit
) {
    var aberto by remember(arca.id) { mutableStateOf<String?>(null) }
    val frigorifico = arca.tipo == "Frigorífico"
    if (arca.tipo == "Despensa") { VistaDespensa(arca, itens, diasAviso, cartao); return }
    // Os itens chegam ordenados por validade, por isso o que acaba primeiro fica à vista
    val grupos = itens.groupBy { it.categoria }.toList()
    val metal = Brush.horizontalGradient(listOf(Color(0xFFB8C4D4), Color(0xFFF8FAFC), Color(0xFFCBD5E1)))
    val luz = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFD6ECF8), Color(0xFFB9D9EE)))
    val ocupacao = if (arca.capacidadeLitros > 0) "${volumeOcupado.toInt()} L de ${arca.capacidadeLitros.toInt()} L" else ""

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!frigorifico) {
            // tampa levantada
            Box(Modifier.fillMaxWidth(0.94f).height(52.dp).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(metal), contentAlignment = Alignment.Center) {
                Box(Modifier.width(96.dp).height(8.dp).background(Color(0xFF475569), RoundedCornerShape(4.dp)))
            }
            Spacer(Modifier.height(3.dp))
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (frigorifico) 26.dp else 18.dp)).background(metal).padding(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(arca.nome, color = Tinta, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(ocupacao, color = Color(0xFF334155), style = MaterialTheme.typography.labelMedium)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(luz).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (grupos.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(if (frigorifico) 280.dp else 140.dp), contentAlignment = Alignment.Center) {
                        Text(if (frigorifico) "Frigorífico vazio.\nToca no + para guardar o primeiro artigo." else "Arca vazia.\nToca no + para guardar o primeiro artigo.",
                            color = Tinta, textAlign = TextAlign.Center)
                    }
                } else if (frigorifico) {
                    grupos.forEach { (nome, lista) -> Compartimento(nome, lista, diasAviso, 4, false, { aberto = nome }, Modifier.fillMaxWidth()) }
                } else {
                    grupos.chunked(2).forEach { par ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            par.forEach { (nome, lista) -> Compartimento(nome, lista, diasAviso, 2, true, { aberto = nome }, Modifier.weight(1f)) }
                            if (par.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        // pés
        Row(Modifier.fillMaxWidth(0.82f), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(2) { Box(Modifier.width(28.dp).height(9.dp).background(Color(0xFF475569), RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))) }
        }
        if (itens.any { !it.codigoBarras.isNullOrBlank() }) {
            Text("Fotos: Open Food Facts (CC BY-SA)", color = TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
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


/** Despensa: armário de madeira com prateleiras, uma por categoria (mercearia, enlatados…). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VistaDespensa(arca: Arca, itens: List<ItemArca>, diasAviso: Int, cartao: @Composable (ItemArca) -> Unit) {
    var aberto by remember(arca.id) { mutableStateOf<String?>(null) }
    val grupos = itens.groupBy { it.categoria }.toList()
    val madeira = Brush.horizontalGradient(listOf(Color(0xFF7C4A1E), Color(0xFFA16A35), Color(0xFF8B5A2B)))
    val fundo = Brush.verticalGradient(listOf(Color(0xFFF5E6D3), Color(0xFFEAD3B5)))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // cornija
        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).background(Color(0xFF5B3413)))
        Column(Modifier.fillMaxWidth().background(madeira).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(arca.nome, color = Color(0xFFFFF7ED), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("${itens.sumOf { it.quantidade }} embalagens", color = Color(0xFFFDE7CF), style = MaterialTheme.typography.labelMedium)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(fundo).padding(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (grupos.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                        Text("Despensa vazia.\nToca no + para arrumar o primeiro artigo.", color = Tinta, textAlign = TextAlign.Center)
                    }
                } else grupos.forEach { (nome, lista) -> Compartimento(nome, lista, diasAviso, 4, false, { aberto = nome }, Modifier.fillMaxWidth(), madeira = true) }
            }
        }
        // rodapé
        Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)).background(Color(0xFF5B3413)))
        if (itens.any { !it.codigoBarras.isNullOrBlank() && it.foto.isNullOrBlank() }) {
            Text("Fotos: Open Food Facts (CC BY-SA)", color = TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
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
