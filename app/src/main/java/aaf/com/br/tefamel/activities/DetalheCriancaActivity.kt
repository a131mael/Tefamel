package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.network.AlunoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.gson.Gson
import com.google.gson.JsonElement
import org.aaf.escolar.AlunoDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class DetalheCriancaActivity : AppCompatActivity() {

    private var containerContatos: LinearLayout? = null
    private var containerIrmaos: LinearLayout? = null
    private val gson = Gson()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhe_crianca)

        containerContatos = findViewById(R.id.containerContatos)
        containerIrmaos   = findViewById(R.id.containerIrmaos)

        val aluno = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("ALUNO_SELECIONADO", AlunoDTO::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("ALUNO_SELECIONADO") as? AlunoDTO
        }

        if (aluno != null) {
            preencherDadosBasicos(aluno)
            carregarIrmaos(aluno)
            processarContatos(aluno)

            // Botões de gestão — apenas para motorista (1) e monitor (9)
            val tipo = AppSingleton.loggedUser?.tipoMembro
            val btnEditar  = findViewById<View>(R.id.btnEditarCrianca)
            val btnTrocas  = findViewById<View>(R.id.btnConfigurarTrocas)
            if (tipo == 1 || tipo == 9) {
                btnEditar?.visibility = View.VISIBLE
                btnEditar?.setOnClickListener {
                    startActivityForResult(
                        Intent(this, EditarCriancaActivity::class.java)
                            .putExtra("ALUNO_SELECIONADO", aluno), 300)
                }
                btnTrocas?.visibility = View.VISIBLE
                btnTrocas?.setOnClickListener {
                    startActivityForResult(
                        Intent(this, ConfigurarTrocasActivity::class.java)
                            .putExtra("ALUNO_SELECIONADO", aluno), 301)
                }
            } else {
                btnEditar?.visibility = View.GONE
                btnTrocas?.visibility = View.GONE
            }
        } else {
            Toast.makeText(this, "Erro ao carregar dados do aluno", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun preencherDadosBasicos(aluno: AlunoDTO) {
        // Nome
        findViewById<TextView>(R.id.tvNomeDetalhe).text = aluno.nomeAluno

        // Escola
        val escolaNome = aluno.escola?.toString() ?: "Escola não informada"
        findViewById<TextView>(R.id.tvEscolaDetalhe).text = escolaNome

        // Série / Turma
        val tvSerie = findViewById<TextView>(R.id.tvSerieDetalhe)
        if (!aluno.serie.isNullOrBlank()) {
            tvSerie.text = "Turma: ${aluno.serie}"
            tvSerie.visibility = View.VISIBLE
        } else {
            tvSerie.visibility = View.GONE
        }

        // Período
        findViewById<TextView>(R.id.tvPeriodoDetalhe).text = "Período: ${aluno.periodo ?: "---"}"

        // Endereço
        val tvEndereco = findViewById<TextView>(R.id.tvEnderecoDetalhe)
        tvEndereco.text = if (!aluno.enderecoAluno.isNullOrBlank()) aluno.enderecoAluno
                          else "Endereço não informado"
    }

    /** Busca os nomes dos irmãos pelos IDs e preenche o container */
    private fun carregarIrmaos(aluno: AlunoDTO) {
        val idsIrmaos = listOf(
            aluno.idIrmao1,
            aluno.idIrmao2,
            aluno.idIrmao3,
            aluno.idIrmao4,
            aluno.idIrmao5
        ).filterNot { it.isNullOrBlank() }
         .mapNotNull { it?.toLongOrNull() }
         .distinct()

        val sectionIrmaos = findViewById<View>(R.id.sectionIrmaos)

        if (idsIrmaos.isEmpty()) {
            sectionIrmaos.visibility = View.GONE
            return
        }

        sectionIrmaos.visibility = View.VISIBLE

        val service = RetrofitClient.getClient(Util.getEndPoint()).create(AlunoService::class.java)
        var pendentes = idsIrmaos.size

        idsIrmaos.forEach { id ->
            service.getAlunoById(id).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                    if (response.isSuccessful && response.body() != null) {
                        try {
                            val irmao = gson.fromJson(response.body(), AlunoDTO::class.java)
                            if (irmao?.nomeAluno != null) {
                                adicionarItemIrmao(irmao)
                            }
                        } catch (_: Exception) {}
                    }
                    pendentes--
                }

                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                    pendentes--
                }
            })
        }
    }

    private fun adicionarItemIrmao(irmao: AlunoDTO) {
        val tv = TextView(this).apply {
            text = "• ${irmao.nomeAluno}  ${if (!irmao.serie.isNullOrBlank()) "(${irmao.serie})" else ""}"
            textSize = 14f
            setPadding(0, 6, 0, 6)
        }
        containerIrmaos?.addView(tv)
    }

    private fun processarContatos(aluno: AlunoDTO) {
        containerContatos?.removeAllViews()
        adicionarCardContato(aluno.contatoNome1, aluno.contatoTelefone1, aluno.contato1WhatsValido)
        adicionarCardContato(aluno.contatoNome2, aluno.contatoTelefone2, aluno.contato2WhatsValido)
        adicionarCardContato(aluno.contatoNome3, aluno.contatoTelefone3, aluno.contato3WhatsValido)
        adicionarCardContato(aluno.contatoNome4, aluno.contatoTelefone4, aluno.contato4WhatsValido)
        adicionarCardContato(aluno.contatoNome5, aluno.contatoTelefone5, aluno.contato5WhatsValido)
    }

    private fun adicionarCardContato(nome: String?, telefone: String?, isWhats: Boolean?) {
        if (nome.isNullOrEmpty() || telefone.isNullOrEmpty()) return

        val view: View = LayoutInflater.from(this)
            .inflate(R.layout.item_contato_acao, containerContatos, false)

        view.findViewById<TextView>(R.id.txtNomeResponsavel).text = nome
        view.findViewById<TextView>(R.id.txtTelefoneResponsavel).text = telefone

        view.findViewById<ImageButton>(R.id.btnLigar).setOnClickListener {
            val num = telefone.replace("\\D".toRegex(), "")
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")))
        }

        val btnWhats = view.findViewById<ImageButton>(R.id.btnWhatsapp)
        if (isWhats == true) {
            btnWhats.visibility = View.VISIBLE
            btnWhats.setOnClickListener {
                var num = telefone.replace("\\D".toRegex(), "")
                if (num.length <= 11) num = "55$num"
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$num")))
                } catch (_: Exception) {
                    Toast.makeText(this, "WhatsApp não instalado", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            btnWhats.visibility = View.GONE
        }

        containerContatos?.addView(view)
    }
}
