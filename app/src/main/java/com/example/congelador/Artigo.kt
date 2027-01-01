package com.example.congelador

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

// ---------- CATEGORIAS ----------
val CATEGORIAS_FRIO = listOf("Carnes", "Peixe", "Legumes", "Pratos Prontos", "Bebidas", "Geral")
val CATEGORIAS_DESPENSA = listOf("Mercearia", "Massas e Arroz", "Enlatados", "Pequeno-almoço", "Snacks", "Bebidas", "Limpeza", "Geral")
fun categoriasDe(tipoEspaco: String?) = if (tipoEspaco == "Despensa") CATEGORIAS_DESPENSA else CATEGORIAS_FRIO

/** A mesma categoria, se existir nesse tipo de espaço; senão "Geral". */
fun categoriaPara(categoria: String, tipoEspaco: String) = if (categoria in categoriasDe(tipoEspaco)) categoria else "Geral"

/** O que gravar ao mover: o artigo no destino e, quando só vai uma parte, o que fica. */
fun moverArtigo(item: ItemArca, destino: Arca, quantidade: Int): List<ItemArca> {
    if (destino.id == item.arcaId) return listOf(item)
    val q = quantidade.coerceIn(1, item.quantidade.coerceAtLeast(1))
    val movido = item.copy(arcaId = destino.id, quantidade = q, categoria = categoriaPara(item.categoria, destino.tipo))
    return if (q >= item.quantidade) listOf(movido)
    else listOf(item.copy(quantidade = item.quantidade - q), movido.copy(id = java.util.UUID.randomUUID().toString()))
}

// ---------- PESO POR EMBALAGEM ----------
// Guarda-se o peso de UMA embalagem (g ou ml); o total é esse peso × quantidade.
private fun numeroCurto(v: Float): String {
    val r = Math.round(v * 100f) / 100f
    return if (r == r.toLong().toFloat()) r.toLong().toString() else String.format(Locale("pt", "PT"), "%.2f", r).trimEnd('0').trimEnd(',')
}

fun formatarPeso(valor: Float, unidade: String): String {
    val ml = unidade == "ml"
    return if (valor >= 1000f) "${numeroCurto(valor / 1000f)} ${if (ml) "L" else "kg"}" else "${numeroCurto(valor)} ${if (ml) "ml" else "g"}"
}

/** «9 × 400 g · 3,6 kg» (ou só «400 g» quando há uma embalagem); null quando o artigo não tem peso. */
fun textoPeso(item: ItemArca): String? {
    val p = item.pesoUnidade ?: return null
    if (p <= 0f) return null
    val un = item.unidadePeso
    return if (item.quantidade > 1) "${item.quantidade} × ${formatarPeso(p, un)} · ${formatarPeso(p * item.quantidade, un)}" else formatarPeso(p, un)
}

/** Lê «400», «400 g», «1,5 kg», «330 ml», «1 L» → (valor na unidade base, "g" ou "ml"). */
fun lerPeso(texto: String, unidadeEscolhida: String): Pair<Float?, String> {
    val t = texto.lowercase(Locale.ROOT).replace(",", ".").trim()
    val v = Regex("""\d+(?:\.\d+)?""").find(t)?.value?.toFloatOrNull() ?: return null to unidadeEscolhida
    return when {
        Regex("""(?<![a-z])kg\b|quilo""").containsMatchIn(t) -> v * 1000f to "g"
        Regex("""(?<![a-z])ml\b""").containsMatchIn(t) -> v to "ml"
        Regex("""(?<![a-z])l\b|litro""").containsMatchIn(t) -> v * 1000f to "ml"
        Regex("""(?<![a-z])g\b|grama""").containsMatchIn(t) -> v to "g"
        else -> v to unidadeEscolhida
    }
}

/** Texto para pôr no campo ao editar (na unidade base). */
fun pesoParaCampo(item: ItemArca): String = item.pesoUnidade?.takeIf { it > 0f }?.let { numeroCurto(it) } ?: ""

/** Campo «Peso por embalagem» com a escolha g / ml e a conta do total por baixo. */
@Composable
fun CampoPeso(texto: String, onTexto: (String) -> Unit, unidade: String, onUnidade: (String) -> Unit, quantidade: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = texto, onValueChange = onTexto,
                label = { Text("Peso por embalagem", color = TextSecondary) },
                placeholder = { Text(if (unidade == "ml") "ex: 330" else "ex: 400", color = TextSecondary) },
                shape = RoundedCornerShape(12.dp), singleLine = true, modifier = Modifier.weight(1f)
            )
            listOf("g", "ml").forEach { u ->
                FilterChip(
                    selected = unidade == u, onClick = { onUnidade(u) }, label = { Text(u) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentStart, selectedLabelColor = BgDark, containerColor = BgDark, labelColor = TextSecondary)
                )
            }
        }
        val (p, un) = lerPeso(texto, unidade)
        if (p != null && p > 0f) {
            val q = quantidade.coerceAtLeast(1)
            Text(
                if (q > 1) "$q × ${formatarPeso(p, un)} = ${formatarPeso(p * q, un)} no total" else "1 embalagem de ${formatarPeso(p, un)}",
                color = AccentStart, style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

// ---------- FOTO DO ARTIGO ----------
// A foto vai pequena (lado maior 360 px, JPEG) dentro do próprio artigo no Firebase, para todos os membros a verem.
private val fotosArtigo = LruCache<String, ImageBitmap>(80)

fun fotoDoArtigo(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    val chave = base64.length.toString() + base64.takeLast(24)
    fotosArtigo.get(chave)?.let { return it }
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also { fotosArtigo.put(chave, it) }
    } catch (_: Exception) { null }
}

private fun reduzirECodificar(bmp: Bitmap): String {
    val lado = 360f
    val k = (lado / maxOf(bmp.width, bmp.height)).coerceAtMost(1f)
    val pequeno = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true) else bmp
    val out = ByteArrayOutputStream()
    pequeno.compress(Bitmap.CompressFormat.JPEG, 70, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

private fun rodarSegundoExif(ctx: Context, uri: Uri, bmp: Bitmap): Bitmap = try {
    val graus = ctx.contentResolver.openInputStream(uri)?.use { s ->
        when (androidx.exifinterface.media.ExifInterface(s).getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, 1)) {
            6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f
        }
    } ?: 0f
    if (graus == 0f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(graus) }, true)
} catch (_: Exception) { bmp }

private fun fotoDeUri(ctx: Context, uri: Uri): String? = try {
    val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
    var amostra = 1
    while (maxOf(limites.outWidth, limites.outHeight) / (amostra * 2) >= 720) amostra *= 2
    val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = amostra }) }
    bmp?.let { reduzirECodificar(rodarSegundoExif(ctx, uri, it)) }
} catch (_: Exception) { null }

/** Miniatura da foto; tocar mostra-a em grande. */
@Composable
fun MiniaturaFoto(base64: String?, modifier: Modifier = Modifier) {
    val img = remember(base64) { fotoDoArtigo(base64) } ?: return
    var grande by remember { mutableStateOf(false) }
    Image(img, contentDescription = "Foto do artigo", contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Ver foto") { grande = true })
    if (grande) Dialog(onDismissRequest = { grande = false }) {
        Image(img, contentDescription = "Foto do artigo", contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { grande = false })
    }
}

/** Botões «Tirar foto» / «Galeria» com a pré-visualização e «Remover». */
@Composable
fun CampoFoto(foto: String?, onFoto: (String?) -> Unit) {
    val ctx = LocalContext.current
    val ficheiro = remember { File(ctx.cacheDir, "artigo.jpg") }
    val uri = remember { androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", ficheiro) }
    val tirar = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) fotoDeUri(ctx, uri)?.let(onFoto) ?: Toast.makeText(ctx, "Não foi possível ler a foto.", Toast.LENGTH_SHORT).show()
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { escolhida ->
        if (escolhida != null) fotoDeUri(ctx, escolhida)?.let(onFoto) ?: Toast.makeText(ctx, "Não foi possível ler a foto.", Toast.LENGTH_SHORT).show()
    }
    val abrirCamara = { try { tirar.launch(uri) } catch (_: Exception) { Toast.makeText(ctx, "Não foi possível abrir a câmara.", Toast.LENGTH_SHORT).show() } }
    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) abrirCamara() else Toast.makeText(ctx, "Sem acesso à câmara não é possível tirar a foto.", Toast.LENGTH_SHORT).show()
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (foto != null) {
            Box {
                MiniaturaFoto(foto, Modifier.size(64.dp))
                Icon(Icons.Default.Close, contentDescription = "Remover a foto", tint = TextPrimary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp).background(BgDark, RoundedCornerShape(10.dp)).clickable { onFoto(null) }.padding(2.dp))
            }
        }
        OutlinedButton(
            onClick = {
                if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) abrirCamara()
                else permissao.launch(android.Manifest.permission.CAMERA)
            },
            shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, GlassBorder), contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.weight(1f)
        ) { Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = AccentStart, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (foto == null) "Tirar foto" else "Outra", color = TextPrimary) }
        OutlinedButton(
            onClick = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, GlassBorder), contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.weight(1f)
        ) { Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AccentStart, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Galeria", color = TextPrimary) }
    }
}
