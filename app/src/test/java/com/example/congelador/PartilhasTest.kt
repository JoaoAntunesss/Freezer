package com.example.congelador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartilhasTest {
    @Test fun chaveDoEmail() {
        assertEquals("ana,maria@gmail,com", chaveEmail(" Ana.Maria@Gmail.com "))
        assertEquals("", chaveEmail(""))
        assertEquals("", chaveEmail("ana,b@x.pt"))   // a vírgula confundia-se com o ponto
        assertEquals("", chaveEmail("a/b@x.pt"))
    }

    @Test fun membros() {
        assertEquals(listOf("a@x.pt", "b@x.pt"), membrosDe(" a@x.pt, ,b@x.pt,"))
        assertEquals(emptyList<String>(), membrosDe(""))
    }

    @Test fun acessoSoDeQuemPertence() {
        assertTrue(temAcesso("ana@x.pt", "", "ana@x.pt"))
        assertTrue(temAcesso("rui@x.pt", "bia@x.pt, Ana@x.pt", "ana@x.pt"))
        assertFalse(temAcesso("rui@x.pt", "joana@x.pt", "ana@x.pt"))
        assertFalse(temAcesso("rui@x.pt", "ana@x.pt.br", "ana@x.pt"))
        assertFalse(temAcesso("", "", ""))
    }
}

class PesoEVersaoTest {
    @Test fun lePesos() {
        assertEquals(400f to "g", lerPeso("400", "g"))
        assertEquals(1500f to "g", lerPeso("1,5 kg", "g"))
        assertEquals(1500f to "g", lerPeso("1,5kg", "ml"))
        assertEquals(330f to "ml", lerPeso("330ml", "g"))
        assertEquals(1000f to "ml", lerPeso("1L", "g"))
        assertNull(lerPeso("sem peso", "g").first)
    }

    @Test fun mostraPesos() {
        assertEquals("9 × 400 g · 3,6 kg", textoPeso(ItemArca(quantidade = 9, pesoUnidade = 400f)))
        assertEquals("400 g", textoPeso(ItemArca(quantidade = 1, pesoUnidade = 400f)))
        assertNull(textoPeso(ItemArca(quantidade = 2)))
    }

    @Test fun comparaVersoes() {
        assertTrue(versaoMaisRecente("1.11", "1.10"))
        assertTrue(versaoMaisRecente("v1.10", "1.9.3"))
        assertFalse(versaoMaisRecente("1.10", "1.10"))
        assertFalse(versaoMaisRecente("1.9", "1.10"))
    }
}

class MoverTest {
    private val arroz = ItemArca(id = "a", arcaId = "arca", nome = "Arroz", quantidade = 9, categoria = "Carnes", dataValidade = 5L)
    private val despensa = Arca(id = "d", tipo = "Despensa")

    @Test fun moveTudo() {
        val r = moverArtigo(arroz, despensa, 9)
        assertEquals(listOf(arroz.copy(arcaId = "d", categoria = "Geral")), r)
    }

    @Test fun moveParte() {
        val (fica, vai) = moverArtigo(arroz, despensa, 2)
        assertEquals(arroz.copy(quantidade = 7), fica)
        assertEquals("d", vai.arcaId); assertEquals(2, vai.quantidade); assertEquals(5L, vai.dataValidade)
        assertTrue(vai.id != fica.id)
    }

    @Test fun nuncaPerdeUnidades() {
        for (q in -1..12) assertEquals(9, moverArtigo(arroz, despensa, q).sumOf { it.quantidade })
    }

    @Test fun mantemCategoriaQueExiste() = assertEquals("Bebidas", categoriaPara("Bebidas", "Despensa"))

    @Test fun esperaCresceAteUmMinuto() {
        assertEquals(1000L, esperaParaRepetir(0)); assertEquals(4000L, esperaParaRepetir(2)); assertEquals(60_000L, esperaParaRepetir(99))
    }
}
