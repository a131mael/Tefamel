package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.network.ContratoService
import aaf.com.br.tefamel.network.LoginService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.utils.PDFUtils
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider
import com.google.android.gms.location.LocationServices
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.gson.JsonObject
import com.google.gson.JsonElement
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.io.FileOutputStream

class ConfiguracoesActivity : AppCompatActivity() {

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(Util.getEndPoint())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
    private val loginService: LoginService by lazy { retrofit.create(LoginService::class.java) }
    private val contratoService: ContratoService by lazy { retrofit.create(ContratoService::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracoes)

        // ► Toolbar
        val toolbar: Toolbar = findViewById(R.id.toolbarConfiguracoes)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Geral"

        // ► Meus Dados
        val editMeuTelefone     = findViewById<EditText>(R.id.editMeuTelefone)
        val txtMinhaLocalizacao = findViewById<TextView>(R.id.txtMinhaLocalizacao)
        val btnDefinirLoc       = findViewById<Button>(R.id.btnDefinirLocalizacao)

        // Preenche o telefone do utilizador logado
        val meuTelefone = AppSingleton.loggedUser?.telefone
        if (!meuTelefone.isNullOrBlank()) editMeuTelefone.setText(meuTelefone)

        // Mostra coordenadas já salvas
        val lat = AppSingleton.loggedUser?.latitude ?: 0.0
        val lon = AppSingleton.loggedUser?.longitude ?: 0.0
        if (lat != 0.0 && lon != 0.0) {
            txtMinhaLocalizacao.text = "Casa: %.5f, %.5f".format(lat, lon)
        }

        // Captura GPS atual como localização da casa
        btnDefinirLoc.setOnClickListener {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 200)
                return@setOnClickListener
            }
            btnDefinirLoc.isEnabled = false
            btnDefinirLoc.text = "Obtendo..."
            LocationServices.getFusedLocationProviderClient(this)
                .lastLocation.addOnSuccessListener { location ->
                    btnDefinirLoc.isEnabled = true
                    btnDefinirLoc.text = "📍 Definir"
                    if (location != null) {
                        val userId = AppSingleton.loggedUser?.id ?: return@addOnSuccessListener
                        val body = JsonObject().apply {
                            addProperty("latitude", location.latitude)
                            addProperty("longitude", location.longitude)
                        }
                        loginService.atualizarDados(userId, body).enqueue(object : Callback<JsonElement> {
                            override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                                if (response.isSuccessful) {
                                    txtMinhaLocalizacao.text = "Casa: %.5f, %.5f".format(location.latitude, location.longitude)
                                    AppSingleton.loggedUser?.latitude = location.latitude
                                    AppSingleton.loggedUser?.longitude = location.longitude
                                    Toast.makeText(this@ConfiguracoesActivity, "Localização da casa salva!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(this@ConfiguracoesActivity, "Erro ao salvar localização.", Toast.LENGTH_SHORT).show()
                                }
                            }
                            override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                                Toast.makeText(this@ConfiguracoesActivity, "Sem conexão.", Toast.LENGTH_SHORT).show()
                            }
                        })
                    } else {
                        Toast.makeText(this, "GPS não disponível. Active a localização.", Toast.LENGTH_LONG).show()
                    }
                }
        }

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

        // ► Download IR — usa o primeiro contrato ativo disponível
        btnDownloadIR.setOnClickListener {
            val contratos = AppSingleton.contratos
            if (contratos.isNullOrEmpty()) {
                Toast.makeText(this, "Nenhum contrato encontrado para gerar o IR.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val idContrato = contratos[0].idContrato
            Toast.makeText(this, "Aguarde, gerando declaração IR...", Toast.LENGTH_SHORT).show()
            contratoService.getPDFDeclaracaoIR(idContrato).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                    if (response.isSuccessful && response.body()?.isJsonObject == true) {
                        val items = response.body()!!.asJsonObject.getAsJsonArray("@items") ?: return
                        try {
                            val pdfBytes = PDFUtils.converterJsonParaByteArray(items.toString())
                            val pdfFile = File(externalCacheDir, "declaracao_ir.pdf")
                            FileOutputStream(pdfFile).use { it.write(pdfBytes) }
                            val uri = FileProvider.getUriForFile(this@ConfiguracoesActivity, "${packageName}.fileprovider", pdfFile)
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(intent, "Abrir Declaração IR"))
                        } catch (e: Exception) {
                            Toast.makeText(this@ConfiguracoesActivity, "Erro ao abrir IR: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        Toast.makeText(this@ConfiguracoesActivity, "Erro ao obter declaração IR.", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                    Toast.makeText(this@ConfiguracoesActivity, "Falha de rede ao baixar IR.", Toast.LENGTH_SHORT).show()
                }
            })
        }

        // ► Botão Salvar — envia contatos E distância de alerta para o servidor
        btnSalvar.setOnClickListener {
            val userId = AppSingleton.loggedUser?.id ?: return@setOnClickListener
            val idAluno = AppSingleton.filho1?.id ?: return@setOnClickListener
            val btnSalvarView = btnSalvar
            btnSalvarView.isEnabled = false

            // 1. Salvar distância de alerta
            val valores = listOf(0, 500, 1000, 2000, 5000, 10000)
            val distancia = valores.getOrElse(spinnerDistancia.selectedItemPosition) { 0 }
            val prefBody = JsonObject().apply { addProperty("distanciaAlerta", distancia) }
            loginService.atualizarPreferencias(userId, prefBody).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {}
                override fun onFailure(call: Call<JsonElement>, t: Throwable) {}
            })

            // 1b. Salvar telefone próprio
            val telefone = editMeuTelefone.text.toString().trim()
            if (telefone.isNotEmpty()) {
                val dadosBody = JsonObject().apply { addProperty("telefone", telefone) }
                loginService.atualizarDados(userId, dadosBody).enqueue(object : Callback<JsonElement> {
                    override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                        if (response.isSuccessful) AppSingleton.loggedUser?.telefone = telefone
                    }
                    override fun onFailure(call: Call<JsonElement>, t: Throwable) {}
                })
            }

            // 2. Salvar contatos
            val contatosBody = JsonObject().apply {
                addProperty("contatoNome1", editNome1.text.toString())
                addProperty("contatoTelefone1", editTelefone1.text.toString())
                addProperty("contatoEmail1", editEmail.text.toString())
                addProperty("contatoNome2", editNome2.text.toString())
                addProperty("contatoTelefone2", editTelefone2.text.toString())
                addProperty("contatoNome3", editNome3.text.toString())
                addProperty("contatoTelefone3", editTelefone3.text.toString())
            }
            contratoService.atualizarContatos(idAluno, userId, contatosBody).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                    runOnUiThread {
                        btnSalvarView.isEnabled = true
                        if (response.isSuccessful) {
                            Toast.makeText(this@ConfiguracoesActivity, "Configurações salvas!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this@ConfiguracoesActivity, "Erro ao salvar. Tente novamente.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                    runOnUiThread {
                        btnSalvarView.isEnabled = true
                        Toast.makeText(this@ConfiguracoesActivity, "Sem conexão. Verifique a internet.", Toast.LENGTH_SHORT).show()
                    }
                }
            })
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
