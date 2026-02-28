package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.utils.AppSingleton
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.google.android.material.bottomnavigation.BottomNavigationView

class ConfiguracoesActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracoes)

        // ► Toolbar
        val toolbar: Toolbar = findViewById(R.id.toolbarConfiguracoes)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Geral"

        // ► Campos da tela
        val editNome1 = findViewById<EditText>(R.id.editNome1)
        val editTelefone1 = findViewById<EditText>(R.id.editTelefone1)
        val editEmail = findViewById<EditText>(R.id.editEmail)

        val editNome2 = findViewById<EditText>(R.id.editNome2)
        val editTelefone2 = findViewById<EditText>(R.id.editTelefone2)

        val editNome3 = findViewById<EditText>(R.id.editNome3)
        val editTelefone3 = findViewById<EditText>(R.id.editTelefone3)

        val spinnerDistancia = findViewById<Spinner>(R.id.spinnerDistancia)
        setupSpinner(spinnerDistancia)

        val btnWhatsapp = findViewById<LinearLayout>(R.id.btnWhatsapp)
        val iconeWhatsapp = findViewById<ImageView>(R.id.ic_whatsapp)
        val textoWhatsapp = findViewById<TextView>(R.id.txtWhatsapp)

        val btnDownloadIR = findViewById<LinearLayout>(R.id.btnDownloadIR)
        val btnSalvar = findViewById<Button>(R.id.btnSalvar)

        // ► Bottom Navigation
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationView)
        bottomNav.selectedItemId = R.id.navigation_recados

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_financeiro -> {
                    startActivity(Intent(this, FinanceiroActivity::class.java))
                    true
                }
                R.id.navigation_localizacao -> {
                    startActivity(Intent(this, MapActivity::class.java))
                    true
                }
                R.id.navigation_recados -> true
                else -> false
            }
        }

        // -------------------------------------------------------------------
        //   POPULA A TELA COM OS DADOS DO FILHO 1 (AlunoDTO)
        // -------------------------------------------------------------------
        val aluno = AppSingleton.filho1
        val usuario = AppSingleton.loggedUser

        if (aluno != null) {

            fun limpar(numero: String?): String {
                return numero?.replace(Regex("[^0-9]"), "") ?: ""
            }

            editNome1.setText(aluno.contatoNome1 ?: "")
            editTelefone1.setText(limpar(aluno.contatoTelefone1))
            editEmail.setText(aluno.contatoEmail1 ?: "")

            editNome2.setText(aluno.contatoNome2 ?: "")
            editTelefone2.setText(limpar(aluno.contatoTelefone2))

            editNome3.setText(aluno.contatoNome3 ?: "")
            editTelefone3.setText(limpar(aluno.contatoTelefone3))
        }

        // ► Selecionar a distância mais próxima do loggedUser
        usuario?.let { user ->
            val distancia = user.distanciaAlerta
            val valores = listOf(0, 500, 1000, 2000, 5000, 10000)

            if (distancia <= 0) {
                spinnerDistancia.setSelection(0)
            } else {
                var bestIndex = 0
                var bestDiff = Int.MAX_VALUE
                for ((index, value) in valores.withIndex()) {
                    val diff = kotlin.math.abs(distancia - value)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestIndex = index
                    }
                }
                spinnerDistancia.setSelection(bestIndex)
            }
        }

        // -------------------------------------------------------------------
        //   FUNÇÃO DE ABRIR WHATSAPP
        // -------------------------------------------------------------------
        fun abrirWhatsapp() {
            val telefoneMotorista = "48999664943"
            val numero = telefoneMotorista.replace(Regex("[^0-9]"), "")
            val url = "https://wa.me/55$numero"

            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                intent.setPackage("com.whatsapp")
                startActivity(intent)
            } catch (e: Exception) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }

        // ► Aplica o MESMO clique no layout, ícone e texto
        btnWhatsapp.setOnClickListener { abrirWhatsapp() }
        iconeWhatsapp.setOnClickListener { abrirWhatsapp() }
        textoWhatsapp.setOnClickListener { abrirWhatsapp() }

        // ► Download IR
        btnDownloadIR.setOnClickListener {
            val url = "https://seudominio.com/ir/ano-passado.pdf"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        // ► Botão Salvar
        btnSalvar.setOnClickListener {
            val nomePrincipal = editNome1.text.toString()
            Toast.makeText(this, "Configurações de $nomePrincipal salvas!", Toast.LENGTH_SHORT).show()
        }
    }

    // ► Spinner de distância
    private fun setupSpinner(spinner: Spinner) {
        val distancias = listOf(
            "Selecione a distância",
            "500 metros",
            "1 km",
            "2 km",
            "5 km",
            "10 km"
        )

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            distancias
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
    }
}
