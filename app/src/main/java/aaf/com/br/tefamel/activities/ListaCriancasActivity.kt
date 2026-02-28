package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.adapters.CriancaAdapter
import aaf.com.br.tefamel.beta.R

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.aaf.escolar.AlunoDTO
import java.io.Serializable

class ListaCriancasActivity : AppCompatActivity() {

    private lateinit var rvCriancas: RecyclerView
    private lateinit var searchView: SearchView
    private lateinit var adapter: CriancaAdapter
    private var listaDeAlunos: MutableList<AlunoDTO> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lista_criancas)

        rvCriancas = findViewById(R.id.rvCriancas)
        searchView = findViewById(R.id.searchViewCriancas)

        rvCriancas.layoutManager = LinearLayoutManager(this)

        // CORREÇÃO DO ERRO DE LAMBDA: Usando "object" para implementar a interface Java
        adapter = CriancaAdapter(listaDeAlunos, object : CriancaAdapter.OnCriancaClickListener {
            override fun onCriancaClick(aluno: AlunoDTO?) {
                aluno?.let {
                    val intent = Intent(this@ListaCriancasActivity, DetalheCriancaActivity::class.java)

                    // CORREÇÃO DA AMBIGUIDADE: Cast explícito para Serializable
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
            override fun onQueryTextSubmit(query: String?): Boolean {
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                // Filtra a lista enquanto digita
                if (::adapter.isInitialized) {
                    adapter.filter.filter(newText)
                }
                return true
            }
        })
    }

    private fun carregarDadosDaApi() {
        // Exemplo: Quando sua API retornar os dados, você fará algo assim:
        // listaDeAlunos.addAll(listaVindaDoServidor)
        // adapter.notifyDataSetChanged()

        Toast.makeText(this, "Carregando lista de alunos...", Toast.LENGTH_SHORT).show()
    }
}
