package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.network.ContratoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.LocationServices
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.aaf.escolar.AlunoDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class EditarCriancaActivity : AppCompatActivity() {

    private lateinit var service: ContratoService
    private var aluno: AlunoDTO? = null

    // Escolas disponíveis (nome exibido → valor do enum)
    private val escolas = listOf(
        "Adonai"              to "ADONAI",
        "Cema"                to "CEMA",
        "Venceslau Bueno"     to "VENCESLAU",
        "João Silveira"       to "JOAO_SILVEIRA",
        "Evandra Sueli"       to "EVANDRA_SUELI",
        "Inês Marta"          to "INES_MARTA",
        "Vovó Maria"          to "VOVO_MARIA",
        "Voo Livre"           to "VOO_LIVRE",
        "Dom Jaime"           to "DOM_JAIME",
        "Interação"           to "ITERACAO",
        "Projeto Esperança"   to "PROJETO_ESPERANCA",
        "Prof. Guilherme"     to "PROF_GUILHERME",
        "Porta do Céu"        to "MULLER",
        "Modelo"              to "MODELO",
        "Crescer e Aprender"  to "MULTIPLA_ESCOLHA"
    )

    private val periodos = listOf(
        "Manhã"    to "MANHA",
        "Tarde"    to "TARDE",
        "Integral" to "INTEGRAL"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar_crianca)

        aluno = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            intent.getSerializableExtra("ALUNO_SELECIONADO", AlunoDTO::class.java)
        else
            @Suppress("DEPRECATION") intent.getSerializableExtra("ALUNO_SELECIONADO") as? AlunoDTO

        if (aluno == null) { finish(); return }

        val retrofit: Retrofit = Retrofit.Builder()
            .baseUrl(Util.getEndPoint())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        service = retrofit.create(ContratoService::class.java)

        val toolbar = findViewById<Toolbar>(R.id.toolbarEditar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Editar: ${aluno!!.nomeAluno}"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        setupSpinners()
        preencherCampos()
        configurarBotoes()
    }

    private fun setupSpinners() {
        val spinnerEscola = findViewById<Spinner>(R.id.spinnerEscola)
        spinnerEscola.adapter = ArrayAdapter(this,
            android.R.layout.simple_spinner_dropdown_item,
            escolas.map { it.first })

        val spinnerPeriodo = findViewById<Spinner>(R.id.spinnerPeriodo)
        spinnerPeriodo.adapter = ArrayAdapter(this,
            android.R.layout.simple_spinner_dropdown_item,
            periodos.map { it.first })
    }

    private fun preencherCampos() {
        // Escola
        val spinnerEscola = findViewById<Spinner>(R.id.spinnerEscola)
        val escolaEnum = aluno!!.escola?.name
        val idxEscola = escolas.indexOfFirst { it.second == escolaEnum }
        if (idxEscola >= 0) spinnerEscola.setSelection(idxEscola)

        // Período
        val spinnerPeriodo = findViewById<Spinner>(R.id.spinnerPeriodo)
        val idxPeriodo = periodos.indexOfFirst { it.second == aluno!!.periodo }
        if (idxPeriodo >= 0) spinnerPeriodo.setSelection(idxPeriodo)

        // Endereço
        findViewById<EditText>(R.id.editEndereco).setText(aluno!!.enderecoAluno ?: "")

        // Coordenadas
        val lat = aluno!!.latitudeAluno
        val lon = aluno!!.longitudeAluno
        if (lat != 0.0 && lon != 0.0) {
            findViewById<EditText>(R.id.editLatitude).setText("%.7f".format(lat))
            findViewById<EditText>(R.id.editLongitude).setText("%.7f".format(lon))
            findViewById<TextView>(R.id.txtCoordenadas).text = "%.5f, %.5f".format(lat, lon)
        }
    }

    private fun configurarBotoes() {
        // GPS atual
        findViewById<Button>(R.id.btnUsarGPS).setOnClickListener { btn ->
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 201)
                return@setOnClickListener
            }
            btn.isEnabled = false
            LocationServices.getFusedLocationProviderClient(this)
                .lastLocation.addOnSuccessListener { loc ->
                    btn.isEnabled = true
                    if (loc != null) {
                        findViewById<EditText>(R.id.editLatitude).setText("%.7f".format(loc.latitude))
                        findViewById<EditText>(R.id.editLongitude).setText("%.7f".format(loc.longitude))
                        findViewById<TextView>(R.id.txtCoordenadas).text =
                            "%.5f, %.5f".format(loc.latitude, loc.longitude)
                    } else {
                        Toast.makeText(this, "GPS não disponível. Active a localização.", Toast.LENGTH_LONG).show()
                    }
                }
        }

        // Salvar
        val btnSalvar = findViewById<Button>(R.id.btnSalvarEdicao)
        btnSalvar.setOnClickListener {
            val memberId = AppSingleton.loggedUser?.id ?: return@setOnClickListener
            val idAluno  = aluno!!.id ?: return@setOnClickListener
            btnSalvar.isEnabled = false

            val spinnerEscola  = findViewById<Spinner>(R.id.spinnerEscola)
            val spinnerPeriodo = findViewById<Spinner>(R.id.spinnerPeriodo)
            val endereco = findViewById<EditText>(R.id.editEndereco).text.toString().trim()
            val latStr   = findViewById<EditText>(R.id.editLatitude).text.toString().trim()
            val lonStr   = findViewById<EditText>(R.id.editLongitude).text.toString().trim()

            val escolaEnum  = escolas[spinnerEscola.selectedItemPosition].second
            val periodoEnum = periodos[spinnerPeriodo.selectedItemPosition].second

            // 1. Salvar dados (escola, período, endereço)
            val dadosBody = JsonObject().apply {
                addProperty("escola", escolaEnum)
                addProperty("periodo", periodoEnum)
                addProperty("enderecoAluno", endereco)
            }
            service.atualizarDados(idAluno, memberId, dadosBody).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                    if (!response.isSuccessful) {
                        runOnUiThread {
                            btnSalvar.isEnabled = true
                            Toast.makeText(this@EditarCriancaActivity,
                                "Erro ao salvar dados.", Toast.LENGTH_SHORT).show()
                        }
                        return
                    }
                    // 2. Salvar coordenadas se preenchidas
                    val lat = latStr.toDoubleOrNull()
                    val lon = lonStr.toDoubleOrNull()
                    if (lat != null && lon != null) {
                        val coordBody = JsonObject().apply {
                            addProperty("latitudeAluno", lat)
                            addProperty("longitudeAluno", lon)
                        }
                        service.atualizarCoordenadas(idAluno, memberId, coordBody)
                            .enqueue(object : Callback<JsonElement> {
                                override fun onResponse(call: Call<JsonElement>, r: Response<JsonElement>) {
                                    runOnUiThread { concluir(btnSalvar) }
                                }
                                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                                    runOnUiThread { concluir(btnSalvar) }
                                }
                            })
                    } else {
                        runOnUiThread { concluir(btnSalvar) }
                    }
                }
                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                    runOnUiThread {
                        btnSalvar.isEnabled = true
                        Toast.makeText(this@EditarCriancaActivity,
                            "Sem conexão.", Toast.LENGTH_SHORT).show()
                    }
                }
            })
        }
    }

    private fun concluir(btnSalvar: Button) {
        btnSalvar.isEnabled = true
        Toast.makeText(this, "Dados salvos com sucesso!", Toast.LENGTH_SHORT).show()
        setResult(RESULT_OK)
        finish()
    }
}
