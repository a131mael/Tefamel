package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.adapters.CriancaAdapter
import aaf.com.br.tefamel.R
import aaf.com.br.tefamel.network.AlunoService
import aaf.com.br.tefamel.network.ContratoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AlunoLoader
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.utils.FcmTokenHelper
import androidx.appcompat.app.AlertDialog
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.tabs.TabLayout
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import org.aaf.escolar.AlunoDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.Serializable

class ListaCriancasActivity : AppCompatActivity() {

    private lateinit var rvCriancas: RecyclerView
    private lateinit var searchView: SearchView
    private lateinit var progressBar: ProgressBar
    private lateinit var tabLayout: TabLayout
    private lateinit var chipGroup: ChipGroup
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var adapter: CriancaAdapter

    // Listas separadas
    private val listaMinhas: MutableList<AlunoDTO>  = mutableListOf() // carro do motorista
    private val listaTodas: MutableList<AlunoDTO>   = mutableListOf() // todos os alunos
    private val listaFiltrada: MutableList<AlunoDTO> = mutableListOf() // lista activa com filtros

    private val gson = Gson()
    private var abaActiva = 0  // 0 = Minhas, 1 = Todas
    private var filtroActivo = "todos" // todos | sem_carro | com_carro

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lista_criancas)

        FcmTokenHelper.registrar(this)
        criarCanalNotificacao()
        pedirPermissaoNotificacao()

        rvCriancas  = findViewById(R.id.rvCriancas)
        searchView  = findViewById(R.id.searchViewCriancas)
        progressBar = findViewById(R.id.progressBarCriancas)
        tabLayout   = findViewById(R.id.tabLayoutCriancas)
        chipGroup   = findViewById(R.id.chipGroupFiltros)
        bottomNav   = findViewById(R.id.bottomNavMot)

        // Começa na tab "Todas as Crianças" para ver imediatamente
        abaActiva = 1

        // Bottom navigation — motorista/monitor
        bottomNav.selectedItemId = R.id.nav_mot_criancas
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_mot_mapa     -> { startActivity(Intent(this, MapActivity::class.java)); true }
                R.id.nav_mot_criancas -> true
                R.id.nav_mot_rota     -> { startActivity(Intent(this, RotaActivity::class.java)); true }
                R.id.nav_mot_config   -> { startActivity(Intent(this, ConfiguracoesActivity::class.java)); true }
                else -> false
            }
        }

        rvCriancas.layoutManager = LinearLayoutManager(this)

        adapter = CriancaAdapter(listaFiltrada, object : CriancaAdapter.OnCriancaClickListener {
            override fun onCriancaClick(aluno: AlunoDTO?) {
                aluno?.let {
                    val intent = Intent(this@ListaCriancasActivity, DetalheCriancaActivity::class.java)
                    intent.putExtra("ALUNO_SELECIONADO", it as Serializable)
                    startActivity(intent)
                }
            }
            override fun onPegarClick(aluno: AlunoDTO?) {
                aluno?.let { mostrarDialogoPegar(it) }
            }
        }, mostrarBotaoPegar = true)
        rvCriancas.adapter = adapter

        setupTabs()
        setupSearch()
        setupFiltros()
        carregarDados()
    }

    private fun mostrarDialogoPegar(aluno: AlunoDTO) {
        val memberId = AppSingleton.loggedUser?.id ?: return
        val uid = AppSingleton.loggedUser?.id?.toString() ?: "anon"
        val carPrefs = getSharedPreferences("carros_motorista_$uid", android.content.Context.MODE_PRIVATE)

        // Determina o carro pelo período do aluno
        val periodoKey = when (aluno.periodo?.uppercase()) {
            "MANHA" -> "manha"
            "MEIO_DIA" -> "meiodia"
            "TARDE", "INTEGRAL", "NOITE" -> "noite"
            else -> "manha"
        }
        val carroId = carPrefs.getLong("carro_$periodoKey", -1L)

        if (carroId == -1L) {
            AlertDialog.Builder(this)
                .setTitle("Carro não configurado")
                .setMessage("Vai ao Geral e configura qual carro usas no período ${formatPeriodo(aluno.periodo)} antes de pegar crianças.")
                .setPositiveButton("Ir para Geral") { _, _ ->
                    startActivity(android.content.Intent(this, ConfiguracoesActivity::class.java))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }

        val nome = aluno.nomeAluno?.trim() ?: "?"
        val escola = aluno.escola?.getName() ?: "?"
        val periodo = formatPeriodo(aluno.periodo)

        // Layout do diálogo
        val ll = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(24, 16, 24, 8)
        }

        // Info da criança
        ll.addView(android.widget.TextView(this).apply {
            text = nome; textSize = 17f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFF000000.toInt())
        })
        ll.addView(android.widget.TextView(this).apply {
            text = "🏫 $escola   •   ⏰ $periodo"
            textSize = 13f; setTextColor(0xFF666666.toInt())
            setPadding(0, 4, 0, 16)
        })

        // Título da escolha
        ll.addView(android.widget.TextView(this).apply {
            text = "Como vais transportar esta criança?"
            textSize = 14f; setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFF333333.toInt())
            setPadding(0, 0, 0, 8)
        })

        // Radio buttons
        val rg = android.widget.RadioGroup(this).apply { orientation = android.widget.RadioGroup.VERTICAL }
        listOf(
            "🚌 IDA — levar para a escola",
            "🏠 VOLTA — buscar da escola",
            "↔️ IDA e VOLTA"
        ).forEachIndexed { i, label ->
            rg.addView(android.widget.RadioButton(this).apply {
                text = label; id = i; textSize = 14f
                setPadding(8, 12, 8, 12)
                if (i == 0) isChecked = true
            })
        }
        ll.addView(rg)

        AlertDialog.Builder(this)
            .setView(ll)
            .setPositiveButton("Confirmar") { _, _ ->
                val which = rg.checkedRadioButtonId
                val body = com.google.gson.JsonObject()
                when (which) {
                    0 -> body.addProperty("idCarroIda", carroId)
                    1 -> body.addProperty("idCarroVolta", carroId)
                    2 -> { body.addProperty("idCarroIda", carroId); body.addProperty("idCarroVolta", carroId) }
                }
                val alunoId = aluno.id ?: return@setPositiveButton
                // Usa atualizarTrocas para configurar o carro na "primeira opção" de IDA/VOLTA
                // Assim fica automaticamente configurado no "Configurar Trocas" da criança
                val contratoService = RetrofitClient.getClient(Util.getEndPoint()).create(ContratoService::class.java)
                contratoService.atualizarTrocas(alunoId, memberId, body)
                    .enqueue(object : retrofit2.Callback<com.google.gson.JsonElement> {
                        override fun onResponse(c: retrofit2.Call<com.google.gson.JsonElement>, r: retrofit2.Response<com.google.gson.JsonElement>) {
                            runOnUiThread {
                                // Guarda localmente com o tipo (IDA/VOLTA/AMBOS)
                                val tipoStr = when (which) { 0 -> "IDA"; 1 -> "VOLTA"; else -> "AMBOS" }
                                guardarAlunoMinhasLocal(aluno.id)
                                guardarTipoAluno(aluno.id, tipoStr)
                                listaTodas.remove(aluno)
                                if (!listaMinhas.contains(aluno)) listaMinhas.add(aluno)
                                aplicarFiltroEAtualizar()
                                if (r.isSuccessful) {
                                    android.widget.Toast.makeText(this@ListaCriancasActivity, "✓ $nome adicionado à sua rota!", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    android.widget.Toast.makeText(this@ListaCriancasActivity, "✓ $nome adicionado (sincronização pendente)", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        override fun onFailure(c: retrofit2.Call<com.google.gson.JsonElement>, t: Throwable) {
                            runOnUiThread { android.widget.Toast.makeText(this@ListaCriancasActivity, "Sem conexão: ${t.message}", android.widget.Toast.LENGTH_LONG).show() }
                        }
                    })
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun prefsMinhas() = getSharedPreferences(
        "minhas_criancas_${AppSingleton.loggedUser?.id ?: "anon"}", MODE_PRIVATE)

    private fun guardarAlunoMinhasLocal(alunoId: Long?) {
        alunoId ?: return
        val ids = prefsMinhas().getStringSet("ids", mutableSetOf())!!.toMutableSet()
        ids.add(alunoId.toString())
        prefsMinhas().edit().putStringSet("ids", ids).apply()
    }

    private fun removerAlunoMinhasLocal(alunoId: Long?) {
        alunoId ?: return
        val ids = prefsMinhas().getStringSet("ids", mutableSetOf())!!.toMutableSet()
        ids.remove(alunoId.toString())
        prefsMinhas().edit().putStringSet("ids", ids).apply()
    }

    private fun idsAlunosLocais(): Set<Long> =
        prefsMinhas().getStringSet("ids", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    private fun guardarTipoAluno(alunoId: Long?, tipo: String) {
        alunoId ?: return
        prefsMinhas().edit().putString("tipo_$alunoId", tipo).apply()
    }

    fun tipoAluno(alunoId: Long?): String =
        prefsMinhas().getString("tipo_${alunoId ?: 0}", "AMBOS") ?: "AMBOS"

    private fun formatPeriodo(p: String?) = when (p?.uppercase()) {
        "MANHA" -> "Manhã"; "TARDE" -> "Tarde"; "INTEGRAL" -> "Integral"; "MEIO_DIA" -> "Meio-dia"; else -> p ?: ""
    }

    private fun setupTabs() {
        tabLayout.addTab(tabLayout.newTab().setText("Minhas Crianças"))
        tabLayout.addTab(tabLayout.newTab().setText("Todas as Crianças"))
        tabLayout.getTabAt(1)?.select() // Começa em "Todas"
        findViewById<View>(R.id.scrollChips).visibility = View.VISIBLE // Chips visíveis na tab Todas

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                abaActiva = tab.position
                val scrollChips = findViewById<View>(R.id.scrollChips)
                scrollChips.visibility = if (abaActiva == 1) View.VISIBLE else View.GONE
                filtroActivo = "todos"
                resetChips()
                // Actualiza a lista primeiro, depois limpa a pesquisa
                // (evita race condition entre o filtro assíncrono e o updateList)
                aplicarFiltroEAtualizar()
                searchView.setQuery("", false)
                searchView.clearFocus()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    private fun setupFiltros() {
        chipGroup.visibility = View.GONE

        // Chip "Todos"
        val chipTodos = Chip(this).apply {
            text = "Todos"
            isCheckable = true
            isChecked = true
            id = View.generateViewId()
        }
        // Chip "Sem carro"
        val chipSemCarro = Chip(this).apply {
            text = "Sem carro"
            isCheckable = true
            id = View.generateViewId()
        }
        // Chip "Com carro"
        val chipComCarro = Chip(this).apply {
            text = "Com carro"
            isCheckable = true
            id = View.generateViewId()
        }

        chipGroup.isSingleSelection = true
        chipGroup.addView(chipTodos)
        chipGroup.addView(chipSemCarro)
        chipGroup.addView(chipComCarro)

        chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            if (checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            filtroActivo = when (checkedIds.first()) {
                chipSemCarro.id -> "sem_carro"
                chipComCarro.id -> "com_carro"
                else -> "todos"
            }
            aplicarFiltroEAtualizar()
        }
    }

    private fun resetChips() {
        for (i in 0 until chipGroup.childCount) {
            val chip = chipGroup.getChildAt(i) as? Chip
            chip?.isChecked = (i == 0) // só o primeiro ("Todos") fica checked
        }
    }

    private fun aplicarFiltroEAtualizar() {
        val base = if (abaActiva == 0) listaMinhas else listaTodas

        val filtrada = when (filtroActivo) {
            "sem_carro" -> base.filter { it.idaVolta == 0 || it.idaVolta == null.hashCode() }
            "com_carro" -> base.filter { it.idaVolta != 0 }
            else -> base
        }

        listaFiltrada.clear()
        listaFiltrada.addAll(filtrada)

        // Usa updateList — oculta "Pegar" na aba "Minhas", mostra em "Todas"
        if (::adapter.isInitialized) {
            adapter.updateList(filtrada, showPegar = abaActiva == 1)
        }

        if (filtrada.isEmpty()) {
            val msg = if (abaActiva == 0) "Nenhuma criança atribuída ao seu carro ainda."
                      else "Nenhuma criança encontrada com este filtro."
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSearch() {
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?) = false
            override fun onQueryTextChange(newText: String?): Boolean {
                if (::adapter.isInitialized) adapter.filter.filter(newText)
                return true
            }
        })
    }

    private fun carregarDados() {
        val memberId = AppSingleton.loggedUser?.id ?: run {
            Toast.makeText(this, "Utilizador não autenticado.", Toast.LENGTH_SHORT).show()
            return
        }

        showLoading(true)

        val service = RetrofitClient.getClient(Util.getEndPoint()).create(AlunoService::class.java)

        // A rota é sempre do CARRO, não do motorista/monitor
        // Ducato manhã → todos que têm Ducato como carro de IDA ou VOLTA nesse período
        // O motorista/monitor configura "qual carro" no Geral — a rota é desse carro
        val uid2 = AppSingleton.loggedUser?.id?.toString() ?: "anon"
        val carPrefs = getSharedPreferences("carros_motorista_$uid2", MODE_PRIVATE)
        // Usa o primeiro carro configurado para qualquer período como referência
        val carroIdPrincipal = listOf("manha", "meiodia", "noite")
            .mapNotNull { k -> carPrefs.getLong("carro_$k", -1L).takeIf { it > 0 } }
            .firstOrNull()

        fun carregarMinhasPeloCarroId(carroId: Long) {
            // Busca crianças pelo carro (server-side) — correcto e multi-dispositivo
            service.getTodosAlunosByCarroId(memberId, carroId).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                    parseAlunos(response)?.let { listaMinhas.addAll(it) }
                    runOnUiThread { showLoading(false); aplicarFiltroEAtualizar() }
                }
                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                    // Fallback: usa SharedPreferences locais
                    val idsLocais = idsAlunosLocais()
                    val alunosLocais = listaTodas.filter { it.id != null && it.id in idsLocais }
                    alunosLocais.forEach { a -> if (!listaMinhas.any { it.id == a.id }) listaMinhas.add(a) }
                    listaTodas.removeAll { it.id != null && it.id in idsLocais }
                    runOnUiThread { showLoading(false); aplicarFiltroEAtualizar() }
                }
            })
        }

        fun carregarConcluido() {
            if (carroIdPrincipal != null) {
                carregarMinhasPeloCarroId(carroIdPrincipal)
            } else {
                // Sem carro configurado — usa SharedPreferences (crianças "pegas" manualmente)
                val idsLocais = idsAlunosLocais()
                if (idsLocais.isNotEmpty()) {
                    val alunosLocais = listaTodas.filter { it.id != null && it.id in idsLocais }
                    alunosLocais.forEach { a -> if (!listaMinhas.any { it.id == a.id }) listaMinhas.add(a) }
                    listaTodas.removeAll { it.id != null && it.id in idsLocais }
                }
                runOnUiThread { showLoading(false); aplicarFiltroEAtualizar() }
            }
        }

        // Carrega "Todas" primeiro (necessário para o cruzamento com SharedPreferences)
        service.getTodosAlunosGeral(memberId, true).enqueue(object : Callback<JsonElement> {
            override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                parseAlunos(response)?.let { listaTodas.addAll(it) }
                carregarConcluido()
            }
            override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                carregarConcluido()
            }
        })
    }

    private fun parseAlunos(response: Response<JsonElement>): List<AlunoDTO>? {
        if (!response.isSuccessful || response.body() == null) return null
        return try {
            val body = response.body()!!
            val array: JsonArray? = when {
                body.isJsonArray -> body.asJsonArray
                body.isJsonObject && body.asJsonObject.has("@items") ->
                    body.asJsonObject.getAsJsonArray("@items")
                body.isJsonObject && body.asJsonObject.has("items") ->
                    body.asJsonObject.getAsJsonArray("items")
                else -> null
            }

            // 1ª passagem: constrói mapa de @id → escola para resolver @ref
            // O json-io usa @id no primeiro objeto e @ref nos seguintes (compressão)
            val escolaMap = mutableMapOf<Int, org.aaf.escolar.enums.EscolaEnum>()
            array?.forEach { el ->
                try {
                    val obj = el.asJsonObject
                    val escolaEl = obj.get("escola")
                    if (escolaEl != null && !escolaEl.isJsonNull && escolaEl.isJsonObject) {
                        val eo = escolaEl.asJsonObject
                        val atId = eo.get("@id")?.takeIf { !it.isJsonNull }?.asInt
                        if (atId != null && !eo.has("@ref")) {
                            // Objecto completo — tenta parsear a escola
                            val enumKey = eo.get("java.lang.Enum.name")?.takeIf { !it.isJsonNull }?.asString
                            val nameLeg = eo.get("name")?.takeIf { !it.isJsonNull }?.asString
                            val escola = enumKey?.let {
                                try { org.aaf.escolar.enums.EscolaEnum.valueOf(it) } catch (_: Exception) { null }
                            } ?: nameLeg?.let {
                                try { org.aaf.escolar.enums.EscolaEnum.fromName(it) } catch (_: Exception) {
                                    org.aaf.escolar.enums.EscolaEnum.values().firstOrNull { e ->
                                        e.getName().equals(it, ignoreCase = true) || e.name.equals(it, ignoreCase = true)
                                    }
                                }
                            }
                            if (escola != null) escolaMap[atId] = escola
                        }
                    }
                } catch (_: Exception) {}
            }

            // 2ª passagem: parseia os alunos com resolução de @ref
            val lista = mutableListOf<AlunoDTO>()
            array?.forEach { el ->
                try {
                    val a = AlunoLoader.parsearAlunoDTO(el)
                    if (a?.nomeAluno != null) {
                        // Se escola ficou null, tenta resolver via @ref
                        if (a.escola == null) {
                            try {
                                val obj = el.asJsonObject
                                val escolaEl = obj.get("escola")
                                if (escolaEl != null && !escolaEl.isJsonNull && escolaEl.isJsonObject) {
                                    val eo = escolaEl.asJsonObject
                                    val ref = eo.get("@ref")?.takeIf { !it.isJsonNull }?.asInt
                                    if (ref != null) a.escola = escolaMap[ref]
                                }
                            } catch (_: Exception) {}
                        }
                        lista.add(a)
                    }
                } catch (_: Exception) {}
            }
            lista.sortBy { it.nomeAluno?.lowercase() }
            lista
        } catch (e: Exception) { null }
    }

    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun pedirPermissaoNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
    }

    private fun criarCanalNotificacao() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)
        val audioAttr = android.media.AudioAttributes.Builder()
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
            .build()
        listOf(
            Triple("canal_tefa",    aaf.com.br.tefamel.R.raw.chegandomp3,    "Alertas de chegada"),
            Triple("van_1km",       aaf.com.br.tefamel.R.raw.alerta_longe,   "Van a 1km"),
            Triple("van_500m",      aaf.com.br.tefamel.R.raw.alerta_proximo, "Van a 500m"),
            Triple("van_chegando",  aaf.com.br.tefamel.R.raw.alerta_chegando,"Van chegando!")
        ).forEach { (id, rawId, nome) ->
            nm.deleteNotificationChannel(id)
            val uri = android.net.Uri.parse("android.resource://${packageName}/$rawId")
            val ch = NotificationChannel(id, nome, NotificationManager.IMPORTANCE_HIGH)
            ch.setSound(uri, audioAttr)
            ch.enableVibration(true)
            nm.createNotificationChannel(ch)
        }
    }
}
