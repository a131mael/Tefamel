package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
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
import org.aaf.escolar.AlunoDTO

class DetalheCriancaActivity : AppCompatActivity() {

    private var containerContatos: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhe_crianca)

        containerContatos = findViewById(R.id.containerContatos)

        // Recupera o objeto AlunoDTO tratando o aviso de 'deprecated'
        val aluno = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("ALUNO_SELECIONADO", AlunoDTO::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("ALUNO_SELECIONADO") as? AlunoDTO
        }

        if (aluno != null) {
            preencherDadosBasicos(aluno)
            processarContatos(aluno)
        } else {
            Toast.makeText(this, "Erro ao carregar dados do aluno", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun preencherDadosBasicos(aluno: AlunoDTO) {
        findViewById<TextView>(R.id.tvNomeDetalhe).text = aluno.nomeAluno

        val escolaNome = aluno.escola?.toString() ?: "Escola não informada"
        val serie = aluno.serie ?: ""
        findViewById<TextView>(R.id.tvInfoEscola).text = "$escolaNome - $serie"

        findViewById<TextView>(R.id.tvPeriodoDetalhe).text = "Período: ${aluno.periodo ?: "---"}"
    }

    private fun processarContatos(aluno: AlunoDTO) {
        // Limpa o container antes de adicionar para evitar duplicidade
        containerContatos?.removeAllViews()

        // Mapeia os 5 contatos do DTO
        adicionarCardContato(aluno.contatoNome1, aluno.contatoTelefone1, aluno.contato1WhatsValido)
        adicionarCardContato(aluno.contatoNome2, aluno.contatoTelefone2, aluno.contato2WhatsValido)
        adicionarCardContato(aluno.contatoNome3, aluno.contatoTelefone3, aluno.contato3WhatsValido)
        adicionarCardContato(aluno.contatoNome4, aluno.contatoTelefone4, aluno.contato4WhatsValido)
        adicionarCardContato(aluno.contatoNome5, aluno.contatoTelefone5, aluno.contato5WhatsValido)
    }

    private fun adicionarCardContato(nome: String?, telefone: String?, isWhats: Boolean?) {
        if (nome.isNullOrEmpty() || telefone.isNullOrEmpty()) return

        // Infla o layout do item de contato
        val inflater = LayoutInflater.from(this)
        val view: View = inflater.inflate(R.layout.item_contato_acao, containerContatos, false)

        val tvNome = view.findViewById<TextView>(R.id.txtNomeResponsavel)
        val tvTel = view.findViewById<TextView>(R.id.txtTelefoneResponsavel)
        val btnLigar = view.findViewById<ImageButton>(R.id.btnLigar)
        val btnWhats = view.findViewById<ImageButton>(R.id.btnWhatsapp)

        tvNome.text = nome
        tvTel.text = telefone

        // Ação de Ligar
        btnLigar.setOnClickListener {
            val numLimpo = telefone.replace("\\D".toRegex(), "")
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$numLimpo"))
            startActivity(intent)
        }

        // Ação de WhatsApp
        if (isWhats == true) {
            btnWhats.visibility = View.VISIBLE
            btnWhats.setOnClickListener {
                var num = telefone.replace("\\D".toRegex(), "")
                if (num.length <= 11) num = "55$num" // Adiciona DDI Brasil se faltar

                try {
                    val uri = Uri.parse("https://api.whatsapp.com/send?phone=$num")
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(this, "WhatsApp não instalado", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            btnWhats.visibility = View.GONE
        }

        containerContatos?.addView(view)
    }
}