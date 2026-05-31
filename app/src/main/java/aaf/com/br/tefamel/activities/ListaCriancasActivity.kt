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
    private lateinit var adapter: CriancaAdapter
    private val listaDeAlunos: MutableList<AlunoDTO> = mutableListOf()
    private val gson = Gson()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lista_criancas)

        rvCriancas   = findViewById(R.id.rvCriancas)
        searchView   = findViewById(R.id.searchViewCriancas)
        progressBar  = findViewById(R.id.progressBarCriancas)

        rvCriancas.layoutManager = LinearLayoutManager(this)

        adapter = CriancaAdapter(listaDeAlunos, object : CriancaAdapter.OnCriancaClickListener {
            override fun onCriancaClick(aluno: AlunoDTO?) {
                aluno?.let {
                    val intent = Intent(this@ListaCriancasActivity, DetalheCriancaActivity::class.java)
                    intent.putExtra("ALUNO_SELECIONADO", it as Serializable)
                    startActivity(intent)
                }
            }
        })

        rvCriancas.adapter = adapter

        setupSearch()
        carregarTodosOsAlunos()
    }

    private fun setupSearch() {
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false
            override fun onQueryTextChange(newText: String?): Boolean {
                if (::adapter.isInitialized) adapter.filter.filter(newText)
                return true
            }
        })
    }

    /**
     * CORRECÇÃO: passa o memberId do utilizador logado como query param.
     * O backend filtra por papel (motorista → carro, pai → filhos).
     * Antes: GET /students sem parâmetro → 404 ou lista vazia.
     * Agora: GET /students?memberId=X → lista filtrada correctamente.
     */
    private fun carregarTodosOsAlunos() {
        val memberId = AppSingleton.loggedUser?.id ?: run {
            Toast.makeText(this, "Utilizador não autenticado.", Toast.LENGTH_SHORT).show()
            return
        }

        showLoading(true)

        val alunoService = RetrofitClient.getClient(Util.getEndPoint())
            .create(AlunoService::class.java)

        // CORRECÇÃO: getTodosAlunos agora recebe memberId
        alunoService.getTodosAlunos(memberId).enqueue(object : Callback<JsonElement> {
            override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                showLoading(false)

                if (!response.isSuccessful || response.body() == null) {
                    Toast.makeText(
                        this@ListaCriancasActivity,
                        "Erro ao carregar alunos: ${response.code()}",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }

                try {
                    val body = response.body()!!

                    // Suporta resposta em array directo ou dentro de @items
                    val array: JsonArray? = when {
                        body.isJsonArray -> body.asJsonArray
                        body.isJsonObject && body.asJsonObject.has("@items") ->
                            body.asJsonObject.getAsJsonArray("@items")
                        body.isJsonObject && body.asJsonObject.has("items") ->
                            body.asJsonObject.getAsJsonArray("items")
                        else -> null
                    }

                    if (array != null) {
                        for (element in array) {
                            try {
                                val aluno = gson.fromJson(element, AlunoDTO::class.java)
                                if (aluno?.nomeAluno != null) listaDeAlunos.add(aluno)
                            } catch (_: Exception) { }
                        }
                    } else {
                        // Resposta é um único aluno
                        val aluno = gson.fromJson(body, AlunoDTO::class.java)
                        if (aluno?.nomeAluno != null) listaDeAlunos.add(aluno)
                    }

                    listaDeAlunos.sortBy { it.nomeAluno?.lowercase().orEmpty() }
                    adapter.notifyDataSetChanged()

                    if (listaDeAlunos.isEmpty()) {
                        Toast.makeText(
                            this@ListaCriancasActivity,
                            "Nenhum aluno encontrado.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                } catch (e: Exception) {
                    Toast.makeText(
                        this@ListaCriancasActivity,
                        "Erro ao processar dados: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    e.printStackTrace()
                }
            }

            override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                showLoading(false)
                Toast.makeText(
                    this@ListaCriancasActivity,
                    "Falha de conexão: ${t.message}",
                    Toast.LENGTH_LONG
                ).show()
                t.printStackTrace()
            }
        })
    }

    private fun showLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }
}
