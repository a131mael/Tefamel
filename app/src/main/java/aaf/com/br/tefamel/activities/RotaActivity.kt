package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.R
import aaf.com.br.tefamel.network.AlunoService
import aaf.com.br.tefamel.network.ContratoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AlunoLoader
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.utils.configurarNavegacao
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.aaf.escolar.AlunoDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Calendar
import java.util.UUID

// ── Modelo de Parada ─────────────────────────────────────────────────────────
sealed class Parada {
    /** Parada em casa: P = pegar, E = entregar (pode ter irmãos) */
    data class Casa(val alunos: List<AlunoDTO>, val tipo: String) : Parada() {
        val aluno: AlunoDTO get() = alunos.first() // compatibilidade
    }

    /** Parada de troca com outro carro */
    data class Troca(
        val id: String = UUID.randomUUID().toString(),
        val carroId: Long,
        val nomeCarroTroca: String,
        val saem: MutableList<AlunoDTO> = mutableListOf(),
        val entram: MutableList<AlunoDTO> = mutableListOf()
    ) : Parada()

    /** Parada na escola */
    data class Escola(
        val nome: String,
        val saem: List<AlunoDTO>,   // IDA: saem do carro na escola
        val entram: List<AlunoDTO>  // VOLTA: entram no carro na escola
    ) : Parada()
}

class RotaActivity : AppCompatActivity() {

    private val paradas = mutableListOf<Parada>()
    private val todosAlunos = mutableListOf<AlunoDTO>() // cache para selecção em trocas
    private lateinit var adapter: ParadaAdapter
    private var itemTouchHelper: ItemTouchHelper? = null
    private var periodoActivo = "manha"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rota)

        val rv = findViewById<RecyclerView>(R.id.rvRota)
        adapter = ParadaAdapter(paradas)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        val callback = object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, t: RecyclerView.ViewHolder): Boolean {
                val f = vh.adapterPosition; val to = t.adapterPosition
                if (f < 0 || to < 0 || f >= paradas.size || to >= paradas.size) return false
                paradas.add(to, paradas.removeAt(f))
                // Só notifyItemMoved durante o drag — NÃO chamar notifyDataSetChanged
                adapter.notifyItemMoved(f, to)
                return true
            }
            override fun onSwiped(vh: RecyclerView.ViewHolder, d: Int) {}
            override fun isLongPressDragEnabled() = false
            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(rv, vh)
                // Actualiza números e guarda só depois de soltar
                adapter.actualizarOrdens()
                guardarOrdem()
            }
        }
        itemTouchHelper = ItemTouchHelper(callback).also { it.attachToRecyclerView(rv) }

        periodoActivo = periodoActual()
        configurarBotoesPeriodo()

        // FAB adicionar troca
        val fab = findViewById<FloatingActionButton>(R.id.fabAdicionarTroca)
        fab.setOnClickListener { mostrarDialogoAdicionarTroca() }

        carregarRota()

        configurarNavegacao(findViewById<BottomNavigationView>(R.id.bottomNavMot),
            itemActivoMotorista = R.id.nav_mot_rota)
    }

    private fun periodoActual(): String {
        val cal = Calendar.getInstance()
        val minutos = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        // Horários reais: Manhã 5:30-9:00 | Meiodia 10:30-14:30 | Noite 16:00-20:00
        // Zonas de exibição (abre 30min antes do início do período):
        //   Manhã:   00:00 – 09:59  (cobre madrugada → "próxima manhã" + manhã activa)
        //   Meiodia: 10:00 – 15:59  (30min antes do início + período activo + buffer)
        //   Noite:   16:00 – 23:59  (período activo + resto da noite → "próxima manhã")
        return when {
            minutos < 10*60         -> "manha"
            minutos < 16*60         -> "meiodia"
            else                    -> "noite"
        }
    }

    private fun configurarBotoesPeriodo() {
        val btnM = findViewById<Button>(R.id.btnPeriodoManha)
        val btnMe = findViewById<Button>(R.id.btnPeriodoMeio)
        val btnN = findViewById<Button>(R.id.btnPeriodoNoite)
        fun upd() {
            listOf(btnM to "manha", btnMe to "meiodia", btnN to "noite").forEach { (b, p) ->
                b.backgroundTintList = android.content.res.ColorStateList.valueOf(
                    if (p == periodoActivo) 0xFFFFFFFF.toInt() else 0x44FFFFFF.toInt())
            }
        }
        upd()
        btnM.setOnClickListener  { periodoActivo = "manha";   upd(); carregarRota() }
        btnMe.setOnClickListener { periodoActivo = "meiodia"; upd(); carregarRota() }
        btnN.setOnClickListener  { periodoActivo = "noite";   upd(); carregarRota() }
    }

    private fun carregarRota() {
        val progress = findViewById<ProgressBar>(R.id.progressBarRota)
        val memberId = AppSingleton.loggedUser?.id ?: return
        val uid = AppSingleton.loggedUser?.id?.toString() ?: "anon"
        val carPrefs = getSharedPreferences("carros_motorista_$uid", MODE_PRIVATE)
        val idsLocais = getSharedPreferences("minhas_criancas_$uid", MODE_PRIVATE)
            .getStringSet("ids", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()
        val carroId = carPrefs.getLong("carro_$periodoActivo", -1L).takeIf { it > 0 }

        paradas.clear(); todosAlunos.clear()
        adapter.notifyDataSetChanged()
        progress.visibility = View.VISIBLE
        findViewById<FloatingActionButton>(R.id.fabAdicionarTroca).visibility = View.GONE

        val service = RetrofitClient.getClient(Util.getEndPoint()).create(AlunoService::class.java)

        if (carroId == null) {
            runOnUiThread { progress.visibility = View.GONE; Toast.makeText(this, "Configure o carro no Geral primeiro.", Toast.LENGTH_LONG).show() }
            return
        }

        // Usa endpoint com papel + carro de troca (bidirecional)
        service.getRotaCarro(carroId, memberId).enqueue(object : Callback<JsonElement> {
            override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                val todos = parseAlunosComPapelCompleto(r)
                val periodoBD = when (periodoActivo) {
                    "manha" -> listOf("MANHA", "INTEGRAL"); "meiodia" -> listOf("MEIO_DIA")
                    else    -> listOf("TARDE", "INTEGRAL")
                }
                val filtrados = todos.filter { it.aluno.periodo?.uppercase() in periodoBD }
                todosAlunos.addAll(filtrados.map { it.aluno })

                val levaAlunos  = filtrados.filter { it.papel == "LEVA" }
                val pegaAlunos  = filtrados.filter { it.papel == "PEGA" }
                val levaTrocaMap = filtrados.filter { it.papel == "LEVA_TROCA" }
                    .groupBy { Pair(it.trocaCarroId ?: 0L, it.trocaCarroNome ?: "Troca") }
                val pegaTrocaMap = filtrados.filter { it.papel == "PEGA_TROCA" }
                    .groupBy { Pair(it.trocaCarroId ?: 0L, it.trocaCarroNome ?: "Troca") }

                // Trocas automáticas de LEVA: carros que entregam crianças a este carro (LEVA_TROCA)
                // + trocas que ESTE carro vai fazer (LEVA com trocaCarroId set)
                val trocasEntrega = levaAlunos.filter { it.trocaCarroId != null }
                    .groupBy { Pair(it.trocaCarroId!!, it.trocaCarroNome ?: "Carro ${it.trocaCarroId}") }
                val trocasRecebe = pegaAlunos.filter { it.trocaCarroId != null }
                    .groupBy { Pair(it.trocaCarroId!!, it.trocaCarroNome ?: "Carro ${it.trocaCarroId}") }

                fun agruparIrmaos(lista: List<AlunoDTO>): List<List<AlunoDTO>> {
                    val proc = mutableSetOf<Long>(); val grupos = mutableListOf<List<AlunoDTO>>()
                    lista.forEach { a ->
                        if (a.id in proc) return@forEach
                        val ids = setOfNotNull(a.idIrmao1?.toLongOrNull(), a.idIrmao2?.toLongOrNull(), a.idIrmao3?.toLongOrNull(), a.idIrmao4?.toLongOrNull())
                        val g = lista.filter { b -> b.id == a.id || b.id in ids || a.id in setOfNotNull(b.idIrmao1?.toLongOrNull(), b.idIrmao2?.toLongOrNull(), b.idIrmao3?.toLongOrNull(), b.idIrmao4?.toLongOrNull()) }
                        g.forEach { proc.add(it.id ?: return@forEach) }; grupos.add(g)
                    }; return grupos
                }

                val lista = mutableListOf<Parada>()

                if (periodoActivo == "manha") {
                    // P stops (casa)
                    agruparIrmaos(levaAlunos.map { it.aluno }).forEach { lista.add(Parada.Casa(it, "P")) }
                    // Trocas que este carro VAI FAZER (entrega kids a outro carro)
                    trocasEntrega.forEach { (par, items) ->
                        lista.add(Parada.Troca("auto_ent_${par.first}", par.first,
                            "Troca → ${par.second}", saem = items.map { it.aluno }.toMutableList()))
                    }
                    // Recebe de outros carros (LEVA_TROCA)
                    levaTrocaMap.forEach { (par, items) ->
                        lista.add(Parada.Troca("auto_rec_${par.first}", par.first,
                            "Troca ← ${par.second}", entram = items.map { it.aluno }.toMutableList()))
                    }
                    // Escola por escola (saem todos)
                    (levaAlunos + levaTrocaMap.values.flatten()).groupBy { it.aluno.escola?.getName() ?: it.aluno.escola?.name ?: "Escola" }
                        .forEach { (nome, items) -> lista.add(Parada.Escola(nome, saem = items.map { it.aluno }, entram = emptyList())) }
                } else {
                    // Escola por escola (entram)
                    pegaAlunos.groupBy { it.aluno.escola?.getName() ?: it.aluno.escola?.name ?: "Escola" }
                        .forEach { (nome, items) -> lista.add(Parada.Escola(nome, saem = emptyList(), entram = items.map { it.aluno })) }
                    // Recebe de outros (LEVA_TROCA no período tarde = recebe crianças que vinham de outro carro)
                    levaTrocaMap.forEach { (par, items) ->
                        lista.add(Parada.Troca("rec_${par.first}", par.first,
                            "Troca ← ${par.second}", entram = items.map { it.aluno }.toMutableList()))
                    }
                    // E stops (casa)
                    agruparIrmaos(pegaAlunos.map { it.aluno }).forEach { lista.add(Parada.Casa(it, "E")) }
                    // Entrega a outros (PEGA com trocaCarroId + PEGA_TROCA)
                    trocasRecebe.forEach { (par, items) ->
                        lista.add(Parada.Troca("ent_${par.first}", par.first,
                            "Troca → ${par.second}", saem = items.map { it.aluno }.toMutableList()))
                    }
                    pegaTrocaMap.forEach { (par, items) ->
                        lista.add(Parada.Troca("pega_${par.first}", par.first,
                            "Troca → ${par.second}", entram = items.map { it.aluno }.toMutableList()))
                    }
                }

                val ordenado = aplicarOrdemSalva(lista)
                runOnUiThread {
                    progress.visibility = View.GONE; paradas.clear(); paradas.addAll(ordenado)
                    adapter.notifyDataSetChanged()
                    findViewById<FloatingActionButton>(R.id.fabAdicionarTroca).visibility = View.VISIBLE
                    if (paradas.isEmpty()) Toast.makeText(this@RotaActivity, "Nenhuma criança para este período.", Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(c: Call<JsonElement>, t: Throwable) {
                runOnUiThread { progress.visibility = View.GONE; Toast.makeText(this@RotaActivity, "Sem conexão.", Toast.LENGTH_SHORT).show() }
            }
        })
    }

    private fun aplicarOrdemSalva(lista: List<Parada>): List<Parada> {
        val salvo = getSharedPreferences("rota_prefs", MODE_PRIVATE)
            .getString(ordemPrefsKey(), "") ?: ""
        if (salvo.isBlank()) return lista

        // Chaves de identificação por parada
        fun chave(p: Parada): String = when (p) {
            is Parada.Casa   -> "casa_${p.aluno.id}"
            is Parada.Troca  -> "troca_${p.id}"
            is Parada.Escola -> "escola_${p.nome.replace(" ", "_")}"
        }

        val mapaLista = lista.associateBy { chave(it) }
        val ordemSalva = salvo.split(",").filter { it.isNotEmpty() }
        val ordenado = mutableListOf<Parada>()
        ordemSalva.forEach { k -> mapaLista[k]?.let { ordenado.add(it) } }
        // Adiciona novas paradas não guardadas no fim
        lista.forEach { p -> if (chave(p) !in ordemSalva) ordenado.add(p) }
        return ordenado
    }

    private fun ordemPrefsKey(): String {
        val uid = AppSingleton.loggedUser?.id?.toString() ?: "anon"
        val carPrefs = getSharedPreferences("carros_motorista_$uid", MODE_PRIVATE)
        val carroId = carPrefs.getLong("carro_$periodoActivo", -1L).takeIf { it > 0 } ?: 0L
        return "rota_${uid}_carro_${carroId}_$periodoActivo"
    }

    private fun guardarOrdem() {
        fun chave(p: Parada): String = when (p) {
            is Parada.Casa   -> "casa_${p.aluno.id}"
            is Parada.Troca  -> "troca_${p.id}"
            is Parada.Escola -> "escola_${p.nome.replace(" ", "_")}"
        }
        val chaves = paradas.joinToString(",") { chave(it) }
        getSharedPreferences("rota_prefs", MODE_PRIVATE).edit().putString(ordemPrefsKey(), chaves).apply()
    }

    override fun onPause() {
        super.onPause()
        if (paradas.isNotEmpty()) guardarOrdem()
    }

    private fun mostrarDialogoAdicionarTroca() {
        val monSvc = RetrofitClient.getClient(Util.getMonitorEndPoint())
            .create(aaf.com.br.tefamel.network.LoginService::class.java)
        monSvc.getCarrosEscolares().enqueue(object : Callback<JsonElement> {
            override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                val carros = mutableListOf<Pair<Long, String>>()
                r.body()?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
                    try { carros.add(el.asJsonObject.get("id").asLong to el.asJsonObject.get("nome").asString.trim()) }
                    catch (_: Exception) {}
                }
                if (carros.isEmpty()) return

                runOnUiThread {
                    val nomes = carros.map { it.second }.toTypedArray()
                    val sp = Spinner(this@RotaActivity).apply {
                        adapter = ArrayAdapter(this@RotaActivity, android.R.layout.simple_spinner_dropdown_item, nomes)
                        setPadding(0, 16, 0, 8)
                    }
                    val ll = LinearLayout(this@RotaActivity).apply {
                        orientation = LinearLayout.VERTICAL; setPadding(32, 8, 32, 8)
                        addView(TextView(this@RotaActivity).apply { text = "Carro da troca:"; textSize = 13f; setPadding(0,8,0,4) })
                        addView(sp)
                    }
                    AlertDialog.Builder(this@RotaActivity)
                        .setTitle("Adicionar Parada de Troca")
                        .setView(ll)
                        .setPositiveButton("Adicionar") { _, _ ->
                            val cid = carros[sp.selectedItemPosition].first
                            val cnome = carros[sp.selectedItemPosition].second
                            paradas.add(Parada.Troca(carroId = cid, nomeCarroTroca = cnome))
                            adapter.notifyItemInserted(paradas.size - 1)
                        }
                        .setNegativeButton("Cancelar", null).show()
                }
            }
            override fun onFailure(c: Call<JsonElement>, t: Throwable) {}
        })
    }

    private fun mostrarDialogoEditarTroca(troca: Parada.Troca, pos: Int) {
        if (todosAlunos.isEmpty()) { Toast.makeText(this, "Carregando dados...", Toast.LENGTH_SHORT).show(); return }

        val nomes = todosAlunos.map { it.nomeAluno?.trim() ?: "?" }.toTypedArray()
        val saemCheck = BooleanArray(todosAlunos.size) { todosAlunos[it].id in troca.saem.mapNotNull { a -> a.id }.toSet() }
        val entramCheck = BooleanArray(todosAlunos.size) { todosAlunos[it].id in troca.entram.mapNotNull { a -> a.id }.toSet() }

        val ll = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 8, 32, 8) }

        ll.addView(TextView(this).apply { text = "❌ Saem do carro (nesta troca):"; textSize = 13f; setTypeface(null, android.graphics.Typeface.BOLD); setPadding(0,8,0,4) })
        val saemLista = mutableListOf<AlunoDTO>()
        todosAlunos.forEachIndexed { i, a ->
            val cb = CheckBox(this).apply { text = a.nomeAluno?.trim(); isChecked = saemCheck[i]; textSize = 13f }
            cb.setOnCheckedChangeListener { _, isChecked -> if (isChecked) saemLista.add(a) else saemLista.remove(a) }
            if (saemCheck[i]) saemLista.add(a)
            ll.addView(cb)
        }

        ll.addView(View(this).apply { setBackgroundColor(0xFFDDDDDD.toInt()); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply { topMargin = 12; bottomMargin = 8 } })
        ll.addView(TextView(this).apply { text = "✅ Entram no carro (nesta troca):"; textSize = 13f; setTypeface(null, android.graphics.Typeface.BOLD); setPadding(0,4,0,4) })
        val entramLista = mutableListOf<AlunoDTO>()
        todosAlunos.forEachIndexed { i, a ->
            val cb = CheckBox(this).apply { text = a.nomeAluno?.trim(); isChecked = entramCheck[i]; textSize = 13f }
            cb.setOnCheckedChangeListener { _, isChecked -> if (isChecked) entramLista.add(a) else entramLista.remove(a) }
            if (entramCheck[i]) entramLista.add(a)
            ll.addView(cb)
        }

        val scroll = android.widget.ScrollView(this).apply { addView(ll); layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, 500) }

        AlertDialog.Builder(this)
            .setTitle("Troca com ${troca.nomeCarroTroca}")
            .setView(scroll)
            .setPositiveButton("Guardar") { _, _ ->
                troca.saem.clear(); troca.saem.addAll(saemLista)
                troca.entram.clear(); troca.entram.addAll(entramLista)
                adapter.notifyItemChanged(pos)

                // Guarda no servidor para cada aluno que sai
                val memberId = AppSingleton.loggedUser?.id ?: return@setPositiveButton
                val svc = RetrofitClient.getClient(Util.getEndPoint()).create(ContratoService::class.java)
                saemLista.forEach { a ->
                    val alunoId = a.id ?: return@forEach
                    // Para cada turno, determina qual campo de troca usar (T1/T2/T3)
                    val body = JsonObject().apply {
                        // IDA troca 1 por defeito — pode ser melhorado para T2/T3
                        addProperty("idCarroIdaTroca1", troca.carroId)
                    }
                    svc.atualizarTrocas(alunoId, memberId, body).enqueue(object : Callback<JsonElement> {
                        override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {}
                        override fun onFailure(c: Call<JsonElement>, t: Throwable) {}
                    })
                }
                Toast.makeText(this, "Troca guardada!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null).show()
    }

    // ── Adapter ──────────────────────────────────────────────────────────────

    inner class ParadaAdapter(private val items: MutableList<Parada>) :
        RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private val TIPO_CASA = 0; private val TIPO_TROCA = 1; private val TIPO_ESCOLA = 2

        override fun getItemViewType(pos: Int) = when (items[pos]) {
            is Parada.Casa   -> TIPO_CASA
            is Parada.Troca  -> TIPO_TROCA
            is Parada.Escola -> TIPO_ESCOLA
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inf = LayoutInflater.from(parent.context)
            return when (viewType) {
                TIPO_CASA   -> CasaVH(inf.inflate(R.layout.item_parada_casa, parent, false))
                TIPO_TROCA  -> TrocaVH(inf.inflate(R.layout.item_parada_troca, parent, false))
                else        -> EscolaVH(inf.inflate(R.layout.item_parada_escola, parent, false))
            }
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
            when (val p = items[pos]) {
                is Parada.Casa   -> bindCasa(h as CasaVH, p, pos)
                is Parada.Troca  -> bindTroca(h as TrocaVH, p, pos)
                is Parada.Escola -> bindEscola(h as EscolaVH, p)
            }
        }

        private fun bindCasa(h: CasaVH, p: Parada.Casa, pos: Int) {
            h.tvOrdem.text = "${pos + 1}"
            h.tvTipo.text = p.tipo
            h.tvTipo.backgroundTintList = android.content.res.ColorStateList.valueOf(
                if (p.tipo == "P") 0xFF2196F3.toInt() else 0xFF4CAF50.toInt())

            // Irmãos: mostra todos os nomes, separados
            val nomes = p.alunos.joinToString("\n") { a ->
                val sufixo = if (p.alunos.size > 1) " 👫" else ""
                "${a.nomeAluno?.trim() ?: "?"}$sufixo"
            }
            h.tvNome.text = nomes

            val end = p.aluno.enderecoAluno?.ifBlank { null } ?: "Endereço não definido"
            h.tvEnd.text = if (p.tipo == "P") "🏠 Pegar: $end" else "🏠 Entregar: $end"

            val esc = p.aluno.escola?.getName() ?: p.aluno.escola?.name ?: ""
            if (esc.isNotEmpty()) { h.tvEscola.text = "🏫 $esc"; h.tvEscola.visibility = View.VISIBLE }
            else h.tvEscola.visibility = View.GONE

            // WhatsApp do primeiro aluno com contacto
            val tel = p.alunos.firstNotNullOfOrNull { a ->
                a.contatoTelefone1?.replace(Regex("[^0-9]"), "")?.ifBlank { null }
            } ?: ""
            if (tel.isNotEmpty()) {
                h.btnWA.visibility = View.VISIBLE
                h.btnWA.setOnClickListener {
                    val num = if (tel.length == 11) "55$tel" else tel
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num")).apply { setPackage("com.whatsapp") }) }
                    catch (_: Exception) { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num"))) }
                }
            } else h.btnWA.visibility = View.GONE

            h.btnUp.setOnClickListener   { moverParada(h.adapterPosition, -1) }
            h.btnDown.setOnClickListener { moverParada(h.adapterPosition,  1) }
            h.ivDrag.setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_DOWN) { itemTouchHelper?.startDrag(h); true } else false
            }
            h.itemView.setOnClickListener {
                startActivity(Intent(this@RotaActivity, DetalheCriancaActivity::class.java)
                    .putExtra("ALUNO_SELECIONADO", p.aluno as java.io.Serializable))
            }
        }

        fun moverParada(pos: Int, direcao: Int) {
            if (pos < 0) return
            val novo = pos + direcao
            if (novo < 0 || novo >= items.size) return
            items.add(novo, items.removeAt(pos))
            notifyItemMoved(pos, novo)
            notifyDataSetChanged()
            guardarOrdem()
        }

        private fun bindTroca(h: TrocaVH, p: Parada.Troca, pos: Int) {
            h.tvNomeCarro.text = p.nomeCarroTroca

            // Coluna SAI
            h.tvSaem.text = if (p.saem.isEmpty()) "(nenhum)"
            else p.saem.joinToString("\n") { "• ${it.nomeAluno?.trim() ?: "?"}" }

            // Coluna ENTRA
            h.tvEntram.text = if (p.entram.isEmpty()) "(nenhum)"
            else p.entram.joinToString("\n") { "• ${it.nomeAluno?.trim() ?: "?"}" }

            h.btnEditar.setOnClickListener { mostrarDialogoEditarTroca(p, h.adapterPosition) }
            h.btnRemover.setOnClickListener {
                val p2 = h.adapterPosition; if (p2 < 0) return@setOnClickListener
                AlertDialog.Builder(this@RotaActivity)
                    .setMessage("Remover esta troca?")
                    .setPositiveButton("Remover") { _, _ -> items.removeAt(p2); notifyItemRemoved(p2) }
                    .setNegativeButton("Cancelar", null).show()
            }
            h.btnUp.setOnClickListener   { moverParada(h.adapterPosition, -1) }
            h.btnDown.setOnClickListener { moverParada(h.adapterPosition,  1) }
            h.ivDrag.setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_DOWN) { itemTouchHelper?.startDrag(h); true } else false
            }
        }

        private fun bindEscola(h: EscolaVH, p: Parada.Escola) {
            h.tvNome.text = p.nome

            if (p.saem.isNotEmpty()) {
                h.llSaem.visibility = View.VISIBLE
                h.tvSaemLabel.text = "↓ Sai (${p.saem.size})"
                h.tvSaem.text = p.saem.joinToString("\n") { "• ${it.nomeAluno?.trim() ?: "?"}" }
            } else h.llSaem.visibility = View.GONE

            if (p.entram.isNotEmpty()) {
                h.llEntram.visibility = View.VISIBLE
                h.tvEntramLabel.text = "↑ Entra (${p.entram.size})"
                h.tvEntram.text = p.entram.joinToString("\n") { "• ${it.nomeAluno?.trim() ?: "?"}" }
            } else h.llEntram.visibility = View.GONE

            h.btnUp.setOnClickListener   { moverParada(h.adapterPosition, -1) }
            h.btnDown.setOnClickListener { moverParada(h.adapterPosition,  1) }
            h.ivDrag.setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_DOWN) { itemTouchHelper?.startDrag(h); true } else false
            }
        }

        fun actualizarOrdens() { notifyDataSetChanged() }

        inner class CasaVH(v: View) : RecyclerView.ViewHolder(v) {
            val tvOrdem  = v.findViewById<TextView>(R.id.tvOrdem)
            val tvTipo   = v.findViewById<TextView>(R.id.tvTipoParada)
            val tvNome   = v.findViewById<TextView>(R.id.tvNomeParada)
            val tvEnd    = v.findViewById<TextView>(R.id.tvEnderecoParada)
            val tvEscola = v.findViewById<TextView>(R.id.tvEscolaParada)
            val btnWA    = v.findViewById<ImageButton>(R.id.btnParadaWA)
            val btnUp    = v.findViewById<TextView>(R.id.btnMoverCima)
            val btnDown  = v.findViewById<TextView>(R.id.btnMoverBaixo)
            val ivDrag   = v.findViewById<ImageView>(R.id.ivDragHandle)
        }
        inner class TrocaVH(v: View) : RecyclerView.ViewHolder(v) {
            val tvNomeCarro = v.findViewById<TextView>(R.id.tvNomeCarroTroca)
            val tvSaem      = v.findViewById<TextView>(R.id.tvSaemTroca)
            val tvEntram    = v.findViewById<TextView>(R.id.tvEntramTroca)
            val btnEditar   = v.findViewById<Button>(R.id.btnEditarTroca)
            val btnRemover  = v.findViewById<ImageButton>(R.id.btnRemoverTroca)
            val btnUp       = v.findViewById<TextView>(R.id.btnTrocaCima)
            val btnDown     = v.findViewById<TextView>(R.id.btnTrocaBaixo)
            val ivDrag      = v.findViewById<ImageView>(R.id.ivDragHandleTroca)
        }
        inner class EscolaVH(v: View) : RecyclerView.ViewHolder(v) {
            val tvNome        = v.findViewById<TextView>(R.id.tvEscolaNomeParada)
            val llSaem        = v.findViewById<LinearLayout>(R.id.llSaemEscola)
            val tvSaemLabel   = v.findViewById<TextView>(R.id.tvSaemEscolaLabel)
            val tvSaem        = v.findViewById<TextView>(R.id.tvSaemEscola)
            val llEntram      = v.findViewById<LinearLayout>(R.id.llEntramEscola)
            val tvEntramLabel = v.findViewById<TextView>(R.id.tvEntramEscolaLabel)
            val tvEntram      = v.findViewById<TextView>(R.id.tvEntramEscola)
            val btnUp         = v.findViewById<TextView>(R.id.btnEscolaCima)
            val btnDown       = v.findViewById<TextView>(R.id.btnEscolaBaixo)
            val ivDrag        = v.findViewById<ImageView>(R.id.ivDragHandleEscola)
        }
    }

    data class AlunoComPapel(val aluno: AlunoDTO, val papel: String, val trocaCarroId: Long?, val trocaCarroNome: String?)

    private fun parseAlunosComPapelCompleto(response: Response<JsonElement>): List<AlunoComPapel> {
        if (!response.isSuccessful || response.body() == null) return emptyList()
        return try {
            val body = response.body()!!
            val array = when {
                body.isJsonArray -> body.asJsonArray
                body.isJsonObject && body.asJsonObject.has("@items") -> body.asJsonObject.getAsJsonArray("@items")
                else -> null
            } ?: return emptyList()
            val escolaMap = mutableMapOf<Int, org.aaf.escolar.enums.EscolaEnum>()
            array.forEach { el ->
                try {
                    if (!el.isJsonObject) return@forEach
                    val eo = el.asJsonObject.get("escola")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                    val atId = eo.get("@id")?.takeIf { !it.isJsonNull }?.asInt ?: return@forEach
                    if (eo.has("@ref")) return@forEach
                    val k = eo.get("java.lang.Enum.name")?.takeIf { !it.isJsonNull }?.asString
                    val n = eo.get("name")?.takeIf { !it.isJsonNull }?.asString
                    val e = k?.let { try { org.aaf.escolar.enums.EscolaEnum.valueOf(it) } catch (_: Exception) { null } }
                        ?: n?.let { try { org.aaf.escolar.enums.EscolaEnum.fromName(it) } catch (_: Exception) { null } }
                    if (e != null) escolaMap[atId] = e
                } catch (_: Exception) {}
            }
            val lista = mutableListOf<AlunoComPapel>()
            array.forEach { el ->
                try {
                    val obj = el.asJsonObject
                    val papel = obj.get("papel")?.takeIf { !it.isJsonNull }?.asString ?: "OUTRO"
                    val trocaCid = obj.get("trocaCarroId")?.takeIf { !it.isJsonNull }?.asLong
                    val trocaNome = obj.get("trocaCarroNome")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    val a = AlunoLoader.parsearAlunoDTO(el) ?: return@forEach
                    if (a.nomeAluno == null) return@forEach
                    if (a.escola == null) {
                        val ref = obj.get("escola")?.takeIf { it.isJsonObject }?.asJsonObject?.get("@ref")?.takeIf { !it.isJsonNull }?.asInt
                        if (ref != null) a.escola = escolaMap[ref]
                    }
                    fun str(k: String) = obj.get(k)?.takeIf { !it.isJsonNull }?.asString
                    if (a.idIrmao1 == null) a.idIrmao1 = str("idIrmao1")
                    if (a.idIrmao2 == null) a.idIrmao2 = str("idIrmao2")
                    if (a.idIrmao3 == null) a.idIrmao3 = str("idIrmao3")
                    if (a.idIrmao4 == null) a.idIrmao4 = str("idIrmao4")
                    lista.add(AlunoComPapel(a, papel, trocaCid, trocaNome))
                } catch (_: Exception) {}
            }
            lista
        } catch (_: Exception) { emptyList() }
    }

    private fun parseAlunosComPapel(response: Response<JsonElement>): List<Pair<AlunoDTO, String>> {
        if (!response.isSuccessful || response.body() == null) return emptyList()
        return try {
            val body = response.body()!!
            val array = when {
                body.isJsonArray -> body.asJsonArray
                body.isJsonObject && body.asJsonObject.has("@items") -> body.asJsonObject.getAsJsonArray("@items")
                else -> null
            } ?: return emptyList()

            val escolaMap = mutableMapOf<Int, org.aaf.escolar.enums.EscolaEnum>()
            array.forEach { el ->
                try {
                    if (!el.isJsonObject) return@forEach
                    val eo = el.asJsonObject.get("escola")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                    val atId = eo.get("@id")?.takeIf { !it.isJsonNull }?.asInt ?: return@forEach
                    if (eo.has("@ref")) return@forEach
                    val k = eo.get("java.lang.Enum.name")?.takeIf { !it.isJsonNull }?.asString
                    val n = eo.get("name")?.takeIf { !it.isJsonNull }?.asString
                    val e = k?.let { try { org.aaf.escolar.enums.EscolaEnum.valueOf(it) } catch (_: Exception) { null } }
                        ?: n?.let { try { org.aaf.escolar.enums.EscolaEnum.fromName(it) } catch (_: Exception) { null } }
                    if (e != null) escolaMap[atId] = e
                } catch (_: Exception) {}
            }

            val lista = mutableListOf<Pair<AlunoDTO, String>>()
            array.forEach { el ->
                try {
                    val papel = el.asJsonObject.get("papel")?.takeIf { !it.isJsonNull }?.asString ?: "OUTRO"
                    val a = AlunoLoader.parsearAlunoDTO(el) ?: return@forEach
                    if (a.nomeAluno == null) return@forEach
                    if (a.escola == null) {
                        val ref = el.asJsonObject.get("escola")?.takeIf { it.isJsonObject }?.asJsonObject?.get("@ref")?.takeIf { !it.isJsonNull }?.asInt
                        if (ref != null) a.escola = escolaMap[ref]
                    }
                    // Parse irmãos
                    fun str(k: String) = el.asJsonObject.get(k)?.takeIf { !it.isJsonNull }?.asString
                    if (a.idIrmao1 == null) a.idIrmao1 = str("idIrmao1")
                    if (a.idIrmao2 == null) a.idIrmao2 = str("idIrmao2")
                    if (a.idIrmao3 == null) a.idIrmao3 = str("idIrmao3")
                    if (a.idIrmao4 == null) a.idIrmao4 = str("idIrmao4")
                    lista.add(a to papel)
                } catch (_: Exception) {}
            }
            lista
        } catch (_: Exception) { emptyList() }
    }

    private fun parseAlunos(response: Response<JsonElement>): List<AlunoDTO> {
        if (!response.isSuccessful || response.body() == null) return emptyList()
        return try {
            val body = response.body()!!
            val array: JsonArray? = when {
                body.isJsonArray -> body.asJsonArray
                body.isJsonObject && body.asJsonObject.has("@items") -> body.asJsonObject.getAsJsonArray("@items")
                else -> null
            }
            val escolaMap = mutableMapOf<Int, org.aaf.escolar.enums.EscolaEnum>()
            array?.forEach { el ->
                try {
                    if (!el.isJsonObject) return@forEach
                    val eo = el.asJsonObject.get("escola")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                    val atId = eo.get("@id")?.takeIf { !it.isJsonNull }?.asInt ?: return@forEach
                    if (eo.has("@ref")) return@forEach
                    val k = eo.get("java.lang.Enum.name")?.takeIf { !it.isJsonNull }?.asString
                    val n = eo.get("name")?.takeIf { !it.isJsonNull }?.asString
                    val e = k?.let { try { org.aaf.escolar.enums.EscolaEnum.valueOf(it) } catch (_: Exception) { null } }
                        ?: n?.let { try { org.aaf.escolar.enums.EscolaEnum.fromName(it) } catch (_: Exception) { null } }
                    if (e != null) escolaMap[atId] = e
                } catch (_: Exception) {}
            }
            val lista = mutableListOf<AlunoDTO>()
            array?.forEach { el ->
                try {
                    val a = AlunoLoader.parsearAlunoDTO(el)
                    if (a?.nomeAluno != null) {
                        if (a.escola == null) {
                            val ref = el.asJsonObject.get("escola")?.takeIf { it.isJsonObject }?.asJsonObject?.get("@ref")?.takeIf { !it.isJsonNull }?.asInt
                            if (ref != null) a.escola = escolaMap[ref]
                        }
                        lista.add(a)
                    }
                } catch (_: Exception) {}
            }
            lista
        } catch (_: Exception) { emptyList() }
    }
}
