package com.example.congelador

import android.os.Handler
import android.os.Looper
import com.google.android.gms.tasks.Task
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/*
 * Cada pessoa só lê o que é dela. Antes, a app descarregava os nós inteiros (arcas, artigos, listas… de toda a gente)
 * e escondia o resto no ecrã; agora pede à base de dados só:
 *   - o que a pessoa criou (consulta por `criador`);
 *   - o que partilharam com ela (índice em `partilhas/<email>/<nó>/<id>`), um a um;
 *   - os artigos de cada espaço ou lista a que tem acesso (consulta por `arcaId` ou `listaId`).
 * Assim as regras (database.rules.json) podem recusar tudo o resto. A forma dos dados antigos não mudou.
 */

/** Nome da pessoa no índice `partilhas` (o Realtime Database não aceita pontos nas chaves). Vazio se não servir. */
fun chaveEmail(email: String): String {
    val e = email.trim().lowercase()
    return if (e.isEmpty() || e.any { it in "#$[]/," }) "" else e.replace(".", ",")
}

fun membrosDe(membros: String): List<String> = membros.split(",").map { it.trim() }.filter { it.isNotEmpty() }

/** Tem acesso quem criou ou quem está na lista de membros. Compara emails inteiros: "ana@x.pt" não abre "joana@x.pt". */
fun temAcesso(criador: String, membros: String, email: String): Boolean {
    val e = email.trim()
    return e.isNotEmpty() && (criador.trim().equals(e, true) || membrosDe(membros).any { it.equals(e, true) })
}

internal suspend fun <T> Task<T>.aguardar(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}

/** 1 s, 2 s, 4 s… até 1 minuto. */
internal fun esperaParaRepetir(falhas: Int): Long = (1000L shl falhas.coerceIn(0, 6)).coerceAtMost(60_000L)

private fun DataSnapshot.texto(campo: String): String = child(campo).getValue(String::class.java) ?: ""

private fun recusado(e: Exception) = e.message?.contains("permission", ignoreCase = true) == true

/** Uma leitura única do que é meu num nó (criado por mim ou partilhado comigo). Para o aviso diário e os widgets. */
internal suspend fun lerMeus(raiz: DatabaseReference, no: String, email: String): Map<String, DataSnapshot> {
    val meus = sortedMapOf<String, DataSnapshot>()
    raiz.child(no).orderByChild("criador").equalTo(email).get().aguardar().children.forEach { s -> s.key?.let { meus[it] = s } }
    val eu = chaveEmail(email)
    if (eu.isNotEmpty()) {
        val ids = runCatching { raiz.child("partilhas").child(eu).child(no).get().aguardar().children.mapNotNull { it.key } }.getOrDefault(emptyList())
        for (id in ids) runCatching { raiz.child(no).child(id).get().aguardar() }.getOrNull()?.takeIf { it.exists() }?.let { meus[id] = it }
    }
    return meus
}

/**
 * Ouve em direto o que é meu num nó com `criador` e `membros`.
 * [aoMudar] recebe tudo o que tenho, por id, e se já está completo (falso enquanto falta carregar alguma parte).
 */
internal class OuvinteMeus(
    private val raiz: DatabaseReference,
    private val no: String,
    private val email: String,
    private val aoMudar: (Map<String, DataSnapshot>, Boolean) -> Unit
) {
    private val eu = chaveEmail(email)
    private val meus = mutableMapOf<String, DataSnapshot>()
    private val partilhados = mutableMapOf<String, DataSnapshot>()
    private val porId = mutableMapOf<String, ValueEventListener>()
    private val porCarregar = mutableSetOf("criados", "indice", "antigos")
    private val jaIndexado = mutableSetOf<String>()
    private val consulta: Query = raiz.child(no).orderByChild("criador").equalTo(email)
    private val indice: DatabaseReference? = if (eu.isEmpty()) null else raiz.child("partilhas").child(eu).child(no)
    private var parado = false

    private val ouvinteCriados = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            meus.clear()
            snapshot.children.forEach { s -> s.key?.let { meus[it] = s } }
            meus.forEach { (id, s) -> indexarMembros(id, membrosDe(s.texto("membros"))) }
            feito("criados")
        }
        override fun onCancelled(error: DatabaseError) = feito("criados")
    }

    private val ouvinteIndice = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            val ids = snapshot.children.mapNotNull { it.key }.toSet()
            (porId.keys - ids).toList().forEach(::largar)
            (ids - porId.keys).forEach(::seguir)
            feito("indice")
        }
        override fun onCancelled(error: DatabaseError) = feito("indice")
    }

    fun iniciar() {
        consulta.addValueEventListener(ouvinteCriados)
        if (indice != null) indice.addValueEventListener(ouvinteIndice) else porCarregar.remove("indice")
        encontrarPartilhasAntigas()
    }

    fun parar() {
        parado = true
        consulta.removeEventListener(ouvinteCriados)
        indice?.removeEventListener(ouvinteIndice)
        porId.keys.toList().forEach(::largar)
    }

    private fun seguir(id: String) {
        porCarregar.add(id)
        val l = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) partilhados[id] = snapshot else partilhados.remove(id)
                feito(id)
            }
            // deixou de estar partilhado comigo: sai do ecrã
            override fun onCancelled(error: DatabaseError) { partilhados.remove(id); feito(id) }
        }
        porId[id] = l
        raiz.child(no).child(id).addValueEventListener(l)
    }

    private fun largar(id: String) {
        porId.remove(id)?.let { raiz.child(no).child(id).removeEventListener(it) }
        partilhados.remove(id); porCarregar.remove(id)
    }

    private fun feito(parte: String) {
        porCarregar.remove(parte)
        if (!parado) aoMudar((partilhados + meus).toSortedMap(), porCarregar.isEmpty())
    }

    /** O dono põe cada membro no índice. Também serve para as partilhas feitas em versões anteriores à 1.11. */
    private fun indexarMembros(id: String, membros: List<String>) {
        for (m in membros) {
            val k = chaveEmail(m)
            if (k.isNotEmpty() && k != eu && jaIndexado.add("$id/$k")) raiz.child("partilhas").child(k).child(no).child(id).setValue(true)
        }
    }

    /**
     * Passagem para a 1.11: enquanto as regras antigas estiverem ativas, encontra o que me partilharam antes de haver índice.
     * Com as regras novas a leitura é recusada e não faz nada. Pode sair quando já ninguém usar versões anteriores.
     */
    private fun encontrarPartilhasAntigas() {
        if (eu.isEmpty()) { porCarregar.remove("antigos"); return }
        raiz.child(no).get().addOnSuccessListener { s ->
            if (parado) return@addOnSuccessListener
            s.children.filter { !it.texto("criador").equals(email, true) && temAcesso("", it.texto("membros"), email) }
                .forEach { it.key?.let { id -> raiz.child("partilhas").child(eu).child(no).child(id).setValue(true) } }
            feito("antigos")
        }.addOnFailureListener { e -> if (!parado && recusado(e)) feito("antigos") }
    }
}

/** Ouve os artigos de vários espaços (ou listas), com uma consulta por cada um. */
internal class OuvinteArtigos(
    private val raiz: DatabaseReference,
    private val no: String,
    private val campo: String,
    private val aoMudar: (List<DataSnapshot>) -> Unit
) {
    private val ativos = mutableMapOf<String, Pair<Query, ValueEventListener>>()
    private val artigos = mutableMapOf<String, List<DataSnapshot>>()
    private var queridos = emptySet<String>()
    private var falhas = 0
    private val relogio = Handler(Looper.getMainLooper())
    private val repetir = Runnable { seguir(queridos) }

    fun seguir(ids: Set<String>) {
        queridos = ids
        val fora = ativos.keys - ids
        fora.toList().forEach { id -> ativos.remove(id)?.let { (q, l) -> q.removeEventListener(l) }; artigos.remove(id) }
        (ids - ativos.keys).forEach { id ->
            val q = raiz.child(no).orderByChild(campo).equalTo(id)
            val l = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) { falhas = 0; artigos[id] = snapshot.children.toList(); avisar() }
                override fun onCancelled(error: DatabaseError) {
                    // Se a rede falhar ao criar um espaço, a consulta chega ao servidor antes dele e é recusada.
                    // Sem nova tentativa, o que se adicionasse lá ficava gravado mas não aparecia até reabrir a app.
                    ativos.remove(id); artigos.remove(id); avisar()
                    relogio.removeCallbacks(repetir)
                    relogio.postDelayed(repetir, esperaParaRepetir(falhas++))
                }
            }
            ativos[id] = q to l
            q.addValueEventListener(l)
        }
        if (fora.isNotEmpty()) avisar()
    }

    /** Depois de gravar um artigo: se algum espaço ficou por ouvir, tenta já. */
    fun confirmar() { if ((queridos - ativos.keys).isNotEmpty()) seguir(queridos) }

    fun parar() { relogio.removeCallbacks(repetir); queridos = emptySet(); falhas = 0; ativos.values.forEach { (q, l) -> q.removeEventListener(l) }; ativos.clear(); artigos.clear() }

    private fun avisar() = aoMudar(artigos.values.flatten())
}
