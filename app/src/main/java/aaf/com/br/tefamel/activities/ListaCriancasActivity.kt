package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.adapters.CriancaAdapter
import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.network.AlunoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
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

        rvCriancas  = findViewById(R.id.rvCriancas)
        searchView  = findViewById(R.id.searchViewCriancas)
        progressBar = findViewById(R.id.progressBarCriancas)
        tabLayout   = findViewById(R.id.tabLayoutCriancas)
        chipGroup   = findViewById(R.id.chipGroupFiltros)
        bottomNav   = findViewById(R.id.bottomNavMot)

        // Bottom navigation — motorista/monitor
        bottomNav.selectedItemId = R.id.nav_mot_criancas
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_mot_criancas -> true // já estamos aqui
                R.id.nav_mot_mapa -> {
                    startActivity(Intent(this, MapActivity::class.java))
                    false
                }
                R.id.nav_mot_config -> {
                    startActivity(Intent(this, ConfiguracoesActivity::class.java))
                    false
                }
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
        })
        rvCriancas.adapter = adapter

        setupTabs()
        setupSearch()
        setupFiltros()
        carregarDados()
    }

    private fun setupTabs() {
        tabLayout.addTab(tabLayout.newTab().setText("Minhas Crianças"))
        tabLayout.addTab(tabLayout.newTab().setText("Todas as Crianças"))

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                abaActiva = tab.position
                // Chips de filtro só na aba "Todas"
                val scrollChips = findViewById<View>(R.id.scrollChips)
                scrollChips.visibility = if (abaActiva == 1) View.VISIBLE else View.GONE
                filtroActivo = "todos"
                resetChips()
                aplicarFiltroEAtualizar()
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
        adapter.notifyDataSetChanged()

        if (listaFiltrada.isEmpty()) {
            val msg = if (abaActiva == 0) "Nenhuma criança atribuída ao seu carro."
                      else "Nenhuma criança encontrada."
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

        var concluidos = 0
        val total = 2

        fun onAmbosCarregados() {
            concluidos++
            if (concluidos == total) {
                runOnUiThread {
                    showLoading(false)
                    aplicarFiltroEAtualizar()
                }
            }
        }

        // Lista 1 — Minhas crianças (do carro do motorista)
        service.getTodosAlunos(memberId).enqueue(object : Callback<JsonElement> {
            override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                parseAlunos(response)?.let { listaMinhas.addAll(it) }
                onAmbosCarregados()
            }
            override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                onAmbosCarregados()
            }
        })

        // Lista 2 — Todas as crianças
        service.getTodosAlunosGeral(memberId, true).enqueue(object : Callback<JsonElement> {
            override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                parseAlunos(response)?.let { listaTodas.addAll(it) }
                onAmbosCarregados()
            }
            override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                onAmbosCarregados()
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
            val lista = mutableListOf<AlunoDTO>()
            array?.forEach { el ->
                try {
                    val a = gson.fromJson(el, AlunoDTO::class.java)
                    if (a?.nomeAluno != null) lista.add(a)
                } catch (_: Exception) {}
            }
            lista.sortBy { it.nomeAluno?.lowercase() }
            lista
        } catch (e: Exception) {
            null
        }
    }

    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }
}
