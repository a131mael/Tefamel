package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.R
import aaf.com.br.tefamel.network.AlunoService
import aaf.com.br.tefamel.network.ContratoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.aaf.escolar.AlunoDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ConfigurarTrocasActivity : AppCompatActivity() {

    private lateinit var service: ContratoService
    private val gson = Gson()

    // Carros disponíveis: (id, nome) — índice 0 = "Nenhum"
    private val carrosIds   = mutableListOf<Long?>()   // null = nenhum
    private val carrosNomes = mutableListOf<String>()

    // Spinners IDA
    private lateinit var spIda:    Spinner
    private lateinit var spIdaT1:  Spinner
    private lateinit var spIdaT2:  Spinner
    private lateinit var spIdaT3:  Spinner
    // Spinners VOLTA
    private lateinit var spVolta:  Spinner
    private lateinit var spVoltaT1: Spinner
    private lateinit var spVoltaT2: Spinner
    private lateinit var spVoltaT3: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configurar_trocas)

        val aluno = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            intent.getSerializableExtra("ALUNO_SELECIONADO", AlunoDTO::class.java)
        else
            @Suppress("DEPRECATION") intent.getSerializableExtra("ALUNO_SELECIONADO") as? AlunoDTO

        if (aluno == null) { finish(); return }

        val retrofit: Retrofit = Retrofit.Builder()
            .baseUrl(Util.getEndPoint())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        service = retrofit.create(ContratoService::class.java)

        val toolbar = findViewById<Toolbar>(R.id.toolbarTrocas)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Trocas: ${aluno.nomeAluno}"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        spIda    = findViewById(R.id.spinnerCarroIda)
        spIdaT1  = findViewById(R.id.spinnerCarroIdaTroca1)
        spIdaT2  = findViewById(R.id.spinnerCarroIdaTroca2)
        spIdaT3  = findViewById(R.id.spinnerCarroIdaTroca3)
        spVolta  = findViewById(R.id.spinnerCarroVolta)
        spVoltaT1 = findViewById(R.id.spinnerCarroVoltaTroca1)
        spVoltaT2 = findViewById(R.id.spinnerCarroVoltaTroca2)
        spVoltaT3 = findViewById(R.id.spinnerCarroVoltaTroca3)

        carregarCarrosEConfigurar(aluno)
    }

    private fun carregarCarrosEConfigurar(aluno: AlunoDTO) {
        // Usa endpoint escolar (sem carros de turismo) com nome do motorista
        val monitorSvc = aaf.com.br.tefamel.network.RetrofitClient
            .getClient(aaf.com.br.tefamel.network.Util.getMonitorEndPoint())
            .create(aaf.com.br.tefamel.network.LoginService::class.java)
        monitorSvc.getCarrosEscolares().enqueue(object : Callback<JsonElement> {
            override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                if (!response.isSuccessful || response.body() == null) {
                    Toast.makeText(this@ConfigurarTrocasActivity,
                        "Erro ao carregar carros.", Toast.LENGTH_SHORT).show()
                    return
                }

                carrosIds.clear(); carrosNomes.clear()
                carrosIds.add(null); carrosNomes.add("— Nenhum —")

                val arr = response.body()!!.takeIf { it.isJsonArray }?.asJsonArray
                arr?.forEach { el ->
                    try {
                        val obj  = el.asJsonObject
                        val id   = obj.get("id")?.asLong ?: return@forEach
                        val nome = obj.get("nome")?.asString?.trim() ?: return@forEach
                        // Mostra motoristas por período — ex: "Ducato — Hilton/Paulo"
                        val motManha = obj.get("motorista_manha")?.takeIf { !it.isJsonNull }?.asString
                        val motMeio  = obj.get("motorista_meiodia")?.takeIf { !it.isJsonNull }?.asString
                        val motNoite = obj.get("motorista_noite")?.takeIf { !it.isJsonNull }?.asString
                        val motoristas = listOfNotNull(motManha, motMeio, motNoite).distinct()
                        carrosIds.add(id)
                        carrosNomes.add(if (motoristas.isNotEmpty()) "$nome — ${motoristas.joinToString("/")}" else nome)
                    } catch (_: Exception) {}
                }

                val adapter = ArrayAdapter(this@ConfigurarTrocasActivity,
                    android.R.layout.simple_spinner_dropdown_item, carrosNomes)

                listOf(spIda, spIdaT1, spIdaT2, spIdaT3,
                       spVolta, spVoltaT1, spVoltaT2, spVoltaT3)
                    .forEach { it.adapter = adapter }

                // Carrega trocas actuais do servidor e pré-selecciona os spinners
                val alunoService2 = RetrofitClient.getClient(Util.getEndPoint()).create(AlunoService::class.java)
                alunoService2.getTrocasAluno(aluno.id ?: 0L).enqueue(object : Callback<JsonElement> {
                    override fun onResponse(call: Call<JsonElement>, r: Response<JsonElement>) {
                        runOnUiThread {
                            try {
                                val obj = r.body()?.asJsonObject
                                if (obj != null) {
                                    fun preSeleccionar(spinner: Spinner, key: String) {
                                        val carroId = obj.get(key)?.takeIf { !it.isJsonNull }?.asLong
                                        if (carroId != null) {
                                            val idx = carrosIds.indexOf(carroId)
                                            if (idx >= 0) spinner.setSelection(idx)
                                        }
                                    }
                                    preSeleccionar(spIda,    "idCarroIda")
                                    preSeleccionar(spIdaT1,  "idCarroIdaTroca1")
                                    preSeleccionar(spIdaT2,  "idCarroIdaTroca2")
                                    preSeleccionar(spIdaT3,  "idCarroIdaTroca3")
                                    preSeleccionar(spVolta,  "idCarroVolta")
                                    preSeleccionar(spVoltaT1,"idCarroVoltaTroca1")
                                    preSeleccionar(spVoltaT2,"idCarroVoltaTroca2")
                                    preSeleccionar(spVoltaT3,"idCarroVoltaTroca3")
                                }
                            } catch (_: Exception) {}
                            findViewById<View>(R.id.progressTrocas).visibility = View.GONE
                            findViewById<View>(R.id.layoutConteudo).visibility = View.VISIBLE
                            configurarBotaoSalvar(aluno)
                        }
                    }
                    override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                        runOnUiThread {
                            findViewById<View>(R.id.progressTrocas).visibility = View.GONE
                            findViewById<View>(R.id.layoutConteudo).visibility = View.VISIBLE
                            configurarBotaoSalvar(aluno)
                        }
                    }
                })
            }

            override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                Toast.makeText(this@ConfigurarTrocasActivity,
                    "Sem conexão.", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun configurarBotaoSalvar(aluno: AlunoDTO) {
        val btnSalvar = findViewById<Button>(R.id.btnSalvarTrocas)
        btnSalvar.setOnClickListener {
            val memberId = AppSingleton.loggedUser?.id ?: return@setOnClickListener
            val idAluno  = aluno.id ?: return@setOnClickListener
            btnSalvar.isEnabled = false

            val body = JsonObject().apply {
                idCarroOuNull(spIda,    "idCarroIda")
                idCarroOuNull(spIdaT1,  "idCarroIdaTroca1")
                idCarroOuNull(spIdaT2,  "idCarroIdaTroca2")
                idCarroOuNull(spIdaT3,  "idCarroIdaTroca3")
                idCarroOuNull(spVolta,  "idCarroVolta")
                idCarroOuNull(spVoltaT1,"idCarroVoltaTroca1")
                idCarroOuNull(spVoltaT2,"idCarroVoltaTroca2")
                idCarroOuNull(spVoltaT3,"idCarroVoltaTroca3")
            }

            service.atualizarTrocas(idAluno, memberId, body)
                .enqueue(object : Callback<JsonElement> {
                    override fun onResponse(call: Call<JsonElement>, r: Response<JsonElement>) {
                        runOnUiThread {
                            btnSalvar.isEnabled = true
                            if (r.isSuccessful) {
                                Toast.makeText(this@ConfigurarTrocasActivity,
                                    "Trocas salvas!", Toast.LENGTH_SHORT).show()
                                setResult(RESULT_OK)
                                finish()
                            } else {
                                Toast.makeText(this@ConfigurarTrocasActivity,
                                    "Erro ao salvar. Tente novamente.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                        runOnUiThread {
                            btnSalvar.isEnabled = true
                            Toast.makeText(this@ConfigurarTrocasActivity,
                                "Sem conexão.", Toast.LENGTH_SHORT).show()
                        }
                    }
                })
        }
    }

    /** Adiciona o id do carro seleccionado ao JsonObject, ou null se "Nenhum" */
    private fun JsonObject.idCarroOuNull(spinner: Spinner, key: String) {
        val idx = spinner.selectedItemPosition
        val id  = carrosIds.getOrNull(idx)
        if (id != null) addProperty(key, id) else addProperty(key, null as Long?)
    }
}
