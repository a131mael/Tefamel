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
import com.google.gson.Gson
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

        rvCriancas = findViewById(R.id.rvCriancas)
        searchView = findViewById(R.id.searchViewCriancas)
        progressBar = findViewById(R.id.progressBarCriancas)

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
        carregarDadosDaApi()
    }

    private fun setupSearch() {
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false

            override fun onQueryTextChange(newText: String?): Boolean {
                if (::adapter.isInitialized) {
                    adapter.filter.filter(newText)
                }
                return true
            }
        })
    }

    private fun carregarDadosDaApi() {
        val usuario = AppSingleton.loggedUser
        if (usuario == null) {
            Toast.makeText(this, "Usuário não carregado.", Toast.LENGTH_SHORT).show()
            return
        }

        val ids = listOf(
            usuario.idCrianca1,
            usuario.idCrianca2,
            usuario.idCrianca3,
            usuario.idCrianca4,
            usuario.idCrianca5
        )
            .filterNotNull()
            .mapNotNull { it.toLongOrNull() }
            .distinct()

        if (ids.isEmpty()) {
            Toast.makeText(this, "Nenhuma criança vinculada para listar.", Toast.LENGTH_SHORT).show()
            return
        }

        showLoading(true)

        val alunoService = RetrofitClient.getClient(Util.getEndPoint()).create(AlunoService::class.java)
        var pendentes = ids.size
        var carregadas = 0

        ids.forEach { idAluno ->
            alunoService.getAlunoById(idAluno).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                    if (response.isSuccessful && response.body() != null) {
                        try {
                            val aluno = gson.fromJson(response.body(), AlunoDTO::class.java)
                            if (aluno != null) {
                                listaDeAlunos.add(aluno)
                                carregadas++
                            }
                        } catch (_: Exception) {
                            // Ignora item inválido e continua carregamento.
                        }
                    }

                    finalizarRequisicao(--pendentes, carregadas)
                }

                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                    finalizarRequisicao(--pendentes, carregadas)
                }
            })
        }
    }

    private fun finalizarRequisicao(pendentes: Int, carregadas: Int) {
        if (pendentes == 0) {
            listaDeAlunos.sortBy { it.nomeAluno?.lowercase().orEmpty() }
            adapter.notifyDataSetChanged()
            showLoading(false)

            when {
                carregadas == 0 -> Toast.makeText(
                    this,
                    "Não foi possível carregar as crianças do servidor.",
                    Toast.LENGTH_LONG
                ).show()

                else -> Toast.makeText(
                    this,
                    "$carregadas criança(s) carregada(s).",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun showLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }
}
