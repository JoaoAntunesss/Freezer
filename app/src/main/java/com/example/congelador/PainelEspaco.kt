package com.example.congelador

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Quanto se vê lá dentro: 0 vazio, 1 pouco, 2 meio, 3 cheio. */
internal fun nivelDoEspaco(tipo: String, artigos: Int, ocupacao: Float): Int = when {
    artigos == 0 -> 0
    tipo == "Despensa" || ocupacao <= 0f -> if (artigos <= 4) 1 else if (artigos <= 12) 2 else 3
    ocupacao < 0.34f -> 1
    ocupacao < 0.7f -> 2
    else -> 3
}

private fun imagemDoEspaco(tipo: String, nivel: Int): Int = when (tipo) {
    "Frigorífico" -> intArrayOf(R.drawable.frigorifico0, R.drawable.frigorifico1, R.drawable.frigorifico2, R.drawable.frigorifico3)[nivel]
    "Despensa" -> intArrayOf(R.drawable.despensa0, R.drawable.despensa1, R.drawable.despensa2, R.drawable.despensa3)[nivel]
    else -> intArrayOf(R.drawable.arca0, R.drawable.arca1, R.drawable.arca2, R.drawable.arca3)[nivel]
}

/** O espaço aberto, com o que lá está dentro à vista, e os três números que interessam. */
@Composable
internal fun PainelEspaco(arca: Arca, itens: List<ItemArca>, volume: Float, ocupacao: Float, diasAviso: Int) {
    val nivel = nivelDoEspaco(arca.tipo, itens.size, ocupacao)
    val passou = itens.count { it.dataValidade != null && diasAte(it.dataValidade) < 0 }
    val acabar = itens.count { it.dataValidade != null && diasAte(it.dataValidade) in 0..diasAviso }
    val pct = (ocupacao * 100).toInt()
    val corPct = when { ocupacao >= 0.85f -> ErrorColor; ocupacao >= 0.7f -> WarnColor; else -> TextSecondary }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().drawBehind {
                drawRect(Brush.radialGradient(listOf(AccentStart.copy(alpha = 0.24f), Color.Transparent), Offset(size.width / 2, size.height * 0.5f), size.height * 0.5f))
            },
            contentAlignment = Alignment.Center
        ) {
            Crossfade(targetState = arca.tipo to nivel, animationSpec = tween(450), label = "nivel") { (tipo, n) ->
                Image(
                    painterResource(imagemDoEspaco(tipo, n)),
                    contentDescription = "${arca.nome}, ${listOf("sem artigos", "com pouca coisa", "meio cheio", "cheio")[n]}",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(if (tipo == "Arca") 236.dp else 268.dp)
                )
            }
        }
        if (arca.tipo != "Despensa" && arca.capacidadeLitros > 0f) Text(
            "${volume.toInt()} L de ${arca.capacidadeLitros.toInt()} L, $pct% ocupado", color = corPct,
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
        )
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Numero("${itens.sumOf { it.quantidade }}", "unidades", TextPrimary, Modifier.weight(1f))
            Numero("${itens.size}", if (itens.size == 1) "artigo" else "artigos", TextPrimary, Modifier.weight(1f))
            if (passou > 0) Numero("$passou", "fora do prazo", ErrorColor, Modifier.weight(1.25f))
            Numero("$acabar", "a expirar", if (acabar > 0) WarnColor else TextPrimary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Numero(valor: String, legenda: String, cor: Color, modifier: Modifier) {
    Column(modifier) {
        Text(valor, color = cor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Text(legenda, color = TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Os artigos que passaram do prazo ou estão quase a passar. Tocar abre o artigo. */
@Composable
internal fun UsaPrimeiro(itens: List<ItemArca>, diasAviso: Int, onAbrir: (ItemArca) -> Unit) {
    val lista = itens.filter { it.dataValidade != null && diasAte(it.dataValidade) <= diasAviso }.sortedBy { it.dataValidade }.take(3)
    if (lista.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Text("Usa primeiro", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        lista.forEachIndexed { i, item ->
            val dias = diasAte(item.dataValidade ?: 0L)
            if (i > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClickLabel = "Abrir ${item.nome}") { onAbrir(item) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.nome, color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${item.quantidade} ${if (item.quantidade == 1) "unidade" else "unidades"} em ${item.categoria}", color = TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(textoValidade(dias), color = if (dias < 0) ErrorColor else WarnColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
