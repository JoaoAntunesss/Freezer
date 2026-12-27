package com.example.congelador

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "pt-rPT-w392dp-h850dp-normal-long-notround-any-420dpi-keyshidden-nonav")
class CapturasTest {
    @get:Rule val r = createAndroidComposeRule<ComponentActivity>()
    private val dia = 86_400_000L
    private fun passa() { repeat(10) { Thread.sleep(40); r.mainClock.advanceTimeBy(250); ShadowLooper.idleMainLooper() } }
    private fun foto(n: String) = captureScreenRoboImage("build/capturas/$n.png")
    private fun puxa() = r.onAllNodes(isRoot()).onFirst().performTouchInput { swipe(Offset(centerX, height * .75f), Offset(centerX, height * .2f), 300) }

    private fun vm(vazio: Boolean = false): ArcaViewModel {
        val c = ApplicationProvider.getApplicationContext<Context>()
        if (com.google.firebase.FirebaseApp.getApps(c).isEmpty()) com.google.firebase.FirebaseApp.initializeApp(c)
        runCatching { androidx.work.WorkManager.initialize(c, androidx.work.Configuration.Builder().build()) }
        val m = ArcaViewModel(); m.utilizadorAtualEmail = "a@b.pt"
        val h = System.currentTimeMillis()
        val tudo = listOf(Arca("1", "Arca da garagem", "Arca", 250f, "a@b.pt", "a@b.pt"), Arca("2", "Frigorífico", "Frigorífico", 300f, "a@b.pt", "a@b.pt"), Arca("3", "Despensa", "Despensa", 0f, "a@b.pt", "a@b.pt"))
        fun i(a: String, n: String, q: Int, l: Float?, d: Int?, c: String) = ItemArca(arcaId = a, nome = n, quantidade = q, litrosVolume = l, dataValidade = d?.let { h + it * dia }, categoria = c, preco = 4.5f)
        m.arcas = if (vazio) tudo.take(1) else tudo
        if (!vazio) m.listaItens = listOf(
            i("1", "Bifes de vaca", 4, 40f, -1, "Carnes"), i("1", "Peitos de frango", 6, 40f, 3, "Carnes"), i("1", "Carne picada", 2, 10f, 40, "Carnes"), i("1", "Costeletas", 3, 8f, 60, "Carnes"), i("1", "Hambúrgueres", 8, 8f, 70, "Carnes"),
            i("1", "Pescada", 3, 12f, 5, "Peixe"), i("1", "Ervilhas", 2, 4f, 200, "Legumes"), i("1", "Brócolos", 1, 3f, 120, "Legumes"),
            i("2", "Iogurtes naturais", 8, 60f, 1, "Lacticínios"), i("2", "Leite meio gordo", 6, 150f, 90, "Bebidas"), i("2", "Alface", 1, 30f, 2, "Legumes"),
            i("3", "Atum em lata", 6, null, 400, "Enlatados"), i("3", "Arroz agulha", 3, null, 300, "Massas e Arroz"), i("3", "Esparguete", 4, null, 300, "Massas e Arroz"), i("3", "Cereais", 1, null, 60, "Pequeno-almoço"), i("3", "Grão", 5, null, 500, "Enlatados"))
        if (!vazio) {
            val mes = listOf("Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho", "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro")[java.util.Calendar.getInstance().get(java.util.Calendar.MONTH)] + " " + java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val hoje = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
            m.ementasMensais = listOf(EmentaMensal(mesAno = mes, diaMes = "$hoje", regimeRefeicao = "Jantar", prato = "Arroz de frango", ingredientesNecessarios = "Peitos de frango, arroz, ervilhas", requerDescongelamento = true, criador = "a@b.pt", membros = "a@b.pt"), EmentaMensal(mesAno = mes, diaMes = "12", prato = "Pescada no forno", criador = "a@b.pt", membros = "a@b.pt"))
            m.listasCompras = listOf(ListaCompras(id = "l1", nome = "Semana", criador = "a@b.pt", membros = "a@b.pt"), ListaCompras(id = "l2", nome = "Jantar de sábado", criador = "a@b.pt", membros = "a@b.pt, x@y.pt"))
            fun c(l: String, n: String, q: String, ok: Boolean, p: Float?, cat: String) = ItemCompra(listaId = l, nome = n, quantidade = q, comprado = ok, preco = p, loja = "Continente", categoria = cat)
            m.itensCompra = listOf(c("l1", "Leite", "6", true, 5.4f, "Bebidas"), c("l1", "Peito de frango", "2", false, 7.2f, "Carnes"), c("l1", "Brócolos", "1", false, 1.6f, "Legumes"), c("l1", "Pescada", "1", false, null, "Peixe"), c("l2", "Batatas", "1", false, 2.1f, "Legumes"))
        }
        return m
    }
    private fun percurso(n: String, m: ArcaViewModel, completo: Boolean) {
        r.mainClock.autoAdvance = false
        r.setContent { MaterialTheme(colorScheme = darkColorScheme()) { AppNavegacao(m) } }
        passa(); foto("$n-1"); puxa(); passa(); foto("$n-2")
        if (!completo) return
        m.arcaSelecionadaIndex = 1; passa(); foto("$n-3-frigorifico"); m.arcaSelecionadaIndex = 2; passa(); foto("$n-4-despensa")
        abas(n)
    }
    private fun abas(n: String) {
        for ((k, s) in listOf("Ementas", "Compras", "Gastos", "Definições").withIndex()) {
            r.onAllNodesWithText(s).onLast().performClick(); passa(); foto("$n-${k + 5}-${s.lowercase().take(4)}")
            if (s == "Compras") {
                r.onAllNodesWithText("Semana").onFirst().performClick(); passa(); foto("$n-6-lista"); puxa(); passa(); foto("$n-6-lista-b")
                r.onAllNodes(isRoot()).onFirst().performTouchInput { swipe(Offset(centerX, height * .3f), Offset(centerX, height * .9f), 200) }; passa()
                r.onAllNodesWithText("Carnes, Continente", substring = true).onFirst().performClick(); passa(); foto("$n-6-lista-c")
                r.onAllNodesWithText("Modo loja").onFirst().performClick(); passa(); foto("$n-6-loja"); r.onAllNodesWithContentDescription("Voltar às listas").onFirst().performClick(); passa()
            } else { puxa(); passa(); foto("$n-${k + 5}-${s.lowercase().take(4)}-b") }
        }
    }
    @Test fun cheio() = percurso("cheio", vm(), true)
    @Test fun vazio() = percurso("vazio", vm(true), false)
    @Test @Config(qualifiers = "pt-rPT-w360dp-h640dp-normal-long-notround-any-320dpi-keyshidden-nonav", fontScale = 1.3f) fun pequeno() = percurso("pequeno", vm(), true)
}
