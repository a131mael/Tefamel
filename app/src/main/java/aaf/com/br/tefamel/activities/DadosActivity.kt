package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.R
import aaf.com.br.tefamel.network.LoginService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.utils.configurarNavegacao
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.LocationServices
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class DadosActivity : AppCompatActivity() {

    private val retrofit by lazy {
        Retrofit.Builder().baseUrl(Util.getEndPoint())
            .addConverterFactory(GsonConverterFactory.create()).build()
    }
    private val loginService by lazy { retrofit.create(LoginService::class.java) }

    private val distancias = listOf("Desactivado", "100m", "200m", "300m", "500m", "1km", "2km", "5km")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dados)

        val toolbar: Toolbar = findViewById(R.id.toolbarDados)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Minha Conta"

        val usuario = AppSingleton.loggedUser

        // ── Meus dados ────────────────────────────────────────────────
        findViewById<TextView>(R.id.txtNomeResponsavel).text  = usuario?.name ?: "—"
        findViewById<TextView>(R.id.txtCpfResponsavel).text   = formatarCpf(usuario?.login)

        val editTel   = findViewById<EditText>(R.id.editTelefoneResp)
        val editTel2  = findViewById<EditText>(R.id.editTelefone2Resp)
        val editTel3  = findViewById<EditText>(R.id.editTelefone3Resp)
        val editEmail = findViewById<EditText>(R.id.editEmailResp)

        // Telefone: servidor > phoneNumber > contacto do aluno > dispositivo
        var tel = listOf(usuario?.telefone, usuario?.phoneNumber).firstOrNull { !it.isNullOrBlank() } ?: ""
        if (tel.isBlank()) tel = AppSingleton.filho1?.contatoTelefone1?.replace(Regex("[^0-9]"), "") ?: ""
        if (tel.isBlank()) {
            try {
                val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                    @Suppress("DEPRECATION")
                    val n = tm.line1Number
                    if (!n.isNullOrBlank()) tel = n
                }
            } catch (_: Exception) {}
        }
        editTel.setText(tel)

        // Email: servidor > contacto do aluno
        var email = usuario?.email ?: ""
        if (email.isBlank()) email = AppSingleton.filho1?.contatoEmail1 ?: ""
        editEmail.setText(email)

        // uid como namespace por utilizador
        val uid = usuario?.id?.toString() ?: "anon"

        // Telefones 2 e 3 guardados localmente nas SharedPreferences
        val telPrefs = getSharedPreferences("minha_conta_$uid", Context.MODE_PRIVATE)
        editTel2.setText(telPrefs.getString("tel2", ""))
        editTel3.setText(telPrefs.getString("tel3", ""))

        findViewById<Button>(R.id.btnSalvarResp).setOnClickListener {
            val userId = usuario?.id ?: return@setOnClickListener
            val t  = editTel.text.toString().trim()
            val e  = editEmail.text.toString().trim()
            val t2 = editTel2.text.toString().trim()
            val t3 = editTel3.text.toString().trim()

            // Guarda tel2/tel3 localmente
            telPrefs.edit().putString("tel2", t2).putString("tel3", t3).apply()

            val body = JsonObject().apply {
                if (t.isNotEmpty()) addProperty("telefone", t)
                if (e.isNotEmpty()) addProperty("email", e)
            }
            loginService.atualizarDados(userId, body).enqueue(object : Callback<JsonElement> {
                override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                    runOnUiThread {
                        if (r.isSuccessful) {
                            usuario?.apply { telefone = t; setEmail(e) }
                            Toast.makeText(this@DadosActivity, "Dados guardados!", Toast.LENGTH_SHORT).show()
                        } else {
                            val msg = if (r.code() == 500) "Email já em uso por outra conta." else "Erro ${r.code()}"
                            Toast.makeText(this@DadosActivity, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                override fun onFailure(c: Call<JsonElement>, t: Throwable) {
                    runOnUiThread { Toast.makeText(this@DadosActivity, "Sem conexão.", Toast.LENGTH_SHORT).show() }
                }
            })
        }

        // Alterar senha
        val editSenha = findViewById<EditText>(R.id.editNovaSenha)
        findViewById<Button>(R.id.btnAlterarSenha).setOnClickListener {
            val userId = usuario?.id ?: return@setOnClickListener
            val senha = editSenha.text.toString().trim()
            if (senha.length < 4) { Toast.makeText(this, "Senha deve ter pelo menos 4 caracteres.", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            val body = JsonObject().apply { addProperty("senha", senha) }
            loginService.atualizarDados(userId, body).enqueue(object : Callback<JsonElement> {
                override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                    runOnUiThread {
                        if (r.isSuccessful) {
                            editSenha.text?.clear()
                            Toast.makeText(this@DadosActivity, "Senha alterada!", Toast.LENGTH_SHORT).show()
                        } else Toast.makeText(this@DadosActivity, "Erro ao alterar senha.", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onFailure(c: Call<JsonElement>, t: Throwable) {
                    runOnUiThread { Toast.makeText(this@DadosActivity, "Sem conexão.", Toast.LENGTH_SHORT).show() }
                }
            })
        }

        // ── Contactos de emergência ───────────────────────────────────
        val aluno = AppSingleton.filho1
        fun limpar(n: String?) = n?.replace(Regex("[^0-9]"), "") ?: ""

        val editC1Nome = findViewById<EditText>(R.id.editContato1Nome)
        val editC1Tel  = findViewById<EditText>(R.id.editContato1Tel)
        val editC2Nome = findViewById<EditText>(R.id.editContato2Nome)
        val editC2Tel  = findViewById<EditText>(R.id.editContato2Tel)
        val editC3Nome = findViewById<EditText>(R.id.editContato3Nome)
        val editC3Tel  = findViewById<EditText>(R.id.editContato3Tel)

        editC1Nome.setText(aluno?.contatoNome1 ?: "")
        editC1Tel.setText(limpar(aluno?.contatoTelefone1))
        editC2Nome.setText(aluno?.contatoNome2 ?: "")
        editC2Tel.setText(limpar(aluno?.contatoTelefone2))
        editC3Nome.setText(aluno?.contatoNome3 ?: "")
        editC3Tel.setText(limpar(aluno?.contatoTelefone3))

        findViewById<Button>(R.id.btnSalvarContatos).setOnClickListener {
            val userId2 = usuario?.id ?: return@setOnClickListener
            val alunoId = aluno?.id ?: run {
                Toast.makeText(this, "Sem aluno vinculado para guardar contactos.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val body = com.google.gson.JsonObject().apply {
                addProperty("contatoNome1",     editC1Nome.text.toString())
                addProperty("contatoTelefone1", editC1Tel.text.toString())
                addProperty("contatoNome2",     editC2Nome.text.toString())
                addProperty("contatoTelefone2", editC2Tel.text.toString())
                addProperty("contatoNome3",     editC3Nome.text.toString())
                addProperty("contatoTelefone3", editC3Tel.text.toString())
            }
            val svc = RetrofitClient.getClient(Util.getEndPoint()).create(aaf.com.br.tefamel.network.ContratoService::class.java)
            svc.atualizarContatos(alunoId, userId2, body).enqueue(object : Callback<JsonElement> {
                override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                    runOnUiThread {
                        if (r.isSuccessful) {
                            aluno.apply {
                                contatoNome1 = editC1Nome.text.toString(); contatoTelefone1 = editC1Tel.text.toString()
                                contatoNome2 = editC2Nome.text.toString(); contatoTelefone2 = editC2Tel.text.toString()
                                contatoNome3 = editC3Nome.text.toString(); contatoTelefone3 = editC3Tel.text.toString()
                            }
                            Toast.makeText(this@DadosActivity, "Contactos guardados!", Toast.LENGTH_SHORT).show()
                        } else Toast.makeText(this@DadosActivity, "Erro ${r.code()}", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onFailure(c: Call<JsonElement>, t: Throwable) {
                    runOnUiThread { Toast.makeText(this@DadosActivity, "Sem conexão.", Toast.LENGTH_SHORT).show() }
                }
            })
        }

        // ── Localizações ──────────────────────────────────────────────
        val txtLoc    = findViewById<TextView>(R.id.txtMinhaLocalizacao)
        val txtLocAlt = findViewById<TextView>(R.id.txtLocalizacaoAlt)

        val lat = usuario?.latitude ?: 0.0
        val lon = usuario?.longitude ?: 0.0
        if (lat != 0.0 && lon != 0.0) txtLoc.text = "%.5f, %.5f".format(lat, lon)

        val prefs = getSharedPreferences("locais_alt_$uid", Context.MODE_PRIVATE)
        val lat2 = prefs.getFloat("lat2", 0f).toDouble()
        val lon2 = prefs.getFloat("lon2", 0f).toDouble()
        if (lat2 != 0.0 && lon2 != 0.0) txtLocAlt.text = "%.5f, %.5f".format(lat2, lon2)

        findViewById<Button>(R.id.btnDefinirLocalizacao).setOnClickListener   { solicitarLoc(1, txtLoc) }
        findViewById<Button>(R.id.btnDefinirLocalizacaoAlt).setOnClickListener { solicitarLoc(2, txtLocAlt) }

        // ── Distâncias ────────────────────────────────────────────────
        val distPrefs = getSharedPreferences("dist_alertas_$uid", Context.MODE_PRIVATE)
        val spinners = listOf(
            findViewById<Spinner>(R.id.spinnerDist1),
            findViewById<Spinner>(R.id.spinnerDist2),
            findViewById<Spinner>(R.id.spinnerDist3)
        )
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, distancias)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)

        spinners.forEachIndexed { i, sp ->
            sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, distancias)
                .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            val saved = distPrefs.getInt("dist${i + 1}", if (i == 0) 4 else if (i == 1) 5 else 0) // defaults: 500m, 1km, off
            sp.setSelection(saved.coerceIn(0, distancias.size - 1))
        }

        findViewById<Button>(R.id.btnSalvarDistancias).setOnClickListener {
            distPrefs.edit().apply {
                spinners.forEachIndexed { i, sp -> putInt("dist${i + 1}", sp.selectedItemPosition) }
                apply()
            }
            val distUserId = usuario?.id
            if (distUserId != null) {
                val d1 = distanciaEmMetros(spinners[0].selectedItemPosition)
                val d2 = distanciaEmMetros(spinners[1].selectedItemPosition)
                val d3 = distanciaEmMetros(spinners[2].selectedItemPosition)
                // Envia as 3 distâncias ao monitoramento-escolar via token endpoint
                val body = com.google.gson.JsonObject().apply {
                    addProperty("login", usuario.login ?: "")
                    addProperty("tokenFCM", usuario.tokenFCM ?: "")
                    addProperty("distanciaAlerta",  d1)
                    addProperty("distanciaAlerta2", d2)
                    addProperty("distanciaAlerta3", d3)
                }
                val monitorService = RetrofitClient.getClient(Util.getMonitorEndPoint()).create(aaf.com.br.tefamel.network.LoginService::class.java)
                monitorService.registrarTokenFCMPorLogin(body).enqueue(object : Callback<JsonElement> {
                    override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {}
                    override fun onFailure(c: Call<JsonElement>, t: Throwable) {}
                })
            }
            Toast.makeText(this, "Alertas guardados!", Toast.LENGTH_SHORT).show()
        }

        // ── WhatsApp ──────────────────────────────────────────────────
        val btnWA = findViewById<LinearLayout>(R.id.btnWhatsapp)
        val icWA  = findViewById<ImageButton>(R.id.ic_whatsapp)
        val tvWA  = findViewById<TextView>(R.id.txtWhatsapp)
        fun abrirWA() {
            val url = "https://wa.me/5548999664943"
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { setPackage("com.whatsapp") }) }
            catch (_: Exception) { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
        btnWA.setOnClickListener { abrirWA() }
        icWA.setOnClickListener  { abrirWA() }
        tvWA.setOnClickListener  { abrirWA() }

        // ── Bottom Navigation ─────────────────────────────────────────
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationView)
        configurarNavegacao(bottomNav,
            itemActivoMotorista = null,
            itemActivoPai       = R.id.nav_criancas
        )
    }

    private fun solicitarLoc(ponto: Int, tv: TextView) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 200 + ponto)
            return
        }
        LocationServices.getFusedLocationProviderClient(this).lastLocation.addOnSuccessListener { loc ->
            if (loc == null) { Toast.makeText(this, "GPS não disponível.", Toast.LENGTH_LONG).show(); return@addOnSuccessListener }
            val label = if (ponto == 1) "para pegar/deixar o aluno (endereço principal)" else "para o endereço alternativo"
            AlertDialog.Builder(this)
                .setTitle("Confirmar localização")
                .setMessage("Esta localização é correcta $label?\n\n%.5f, %.5f\n\nConfirme apenas se este for o endereço correcto.".format(loc.latitude, loc.longitude))
                .setPositiveButton("Confirmar") { _, _ ->
                    if (ponto == 1) {
                        val uid = AppSingleton.loggedUser?.id ?: return@setPositiveButton
                        loginService.atualizarDados(uid, JsonObject().apply {
                            addProperty("latitude", loc.latitude); addProperty("longitude", loc.longitude)
                        }).enqueue(object : Callback<JsonElement> {
                            override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                                if (r.isSuccessful) {
                                    tv.text = "%.5f, %.5f".format(loc.latitude, loc.longitude)
                                    AppSingleton.loggedUser?.apply { latitude = loc.latitude; longitude = loc.longitude }
                                    runOnUiThread { Toast.makeText(this@DadosActivity, "Localização principal guardada!", Toast.LENGTH_SHORT).show() }
                                }
                            }
                            override fun onFailure(c: Call<JsonElement>, t: Throwable) { runOnUiThread { Toast.makeText(this@DadosActivity, "Sem conexão.", Toast.LENGTH_SHORT).show() } }
                        })
                    } else {
                        val u = AppSingleton.loggedUser?.id?.toString() ?: "anon"
                        getSharedPreferences("locais_alt_$u", Context.MODE_PRIVATE).edit()
                            .putFloat("lat2", loc.latitude.toFloat()).putFloat("lon2", loc.longitude.toFloat()).apply()
                        tv.text = "%.5f, %.5f".format(loc.latitude, loc.longitude)
                        Toast.makeText(this, "Endereço alternativo guardado!", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancelar", null).show()
        }
    }

    private fun distanciaEmMetros(index: Int) = when (index) {
        1 -> 100; 2 -> 200; 3 -> 300; 4 -> 500; 5 -> 1000; 6 -> 2000; 7 -> 5000; else -> 0
    }

    private fun formatarCpf(cpf: String?): String {
        val d = cpf?.replace(Regex("[^0-9]"), "") ?: return ""
        return if (d.length == 11) "CPF: ${d.substring(0,3)}.${d.substring(3,6)}.${d.substring(6,9)}-${d.substring(9)}" else "Login: $d"
    }
}
