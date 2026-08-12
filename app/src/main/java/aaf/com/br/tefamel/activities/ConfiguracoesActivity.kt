package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.R
import aaf.com.br.tefamel.network.AlunoService
import aaf.com.br.tefamel.network.ContratoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AlunoLoader
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.utils.configurarNavegacao
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.aaf.escolar.AlunoDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ConfiguracoesActivity : AppCompatActivity() {

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder().baseUrl(Util.getEndPoint())
            .addConverterFactory(GsonConverterFactory.create()).build()
    }
    private val alunoService  by lazy { retrofit.create(AlunoService::class.java) }
    private val contratoService by lazy { retrofit.create(ContratoService::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracoes)

        val toolbar: Toolbar = findViewById(R.id.toolbarConfiguracoes)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Dados do Aluno"

        val container = findViewById<LinearLayout>(R.id.llAlunosContainer)
        val usuario = AppSingleton.loggedUser
        val isMotorista = usuario?.tipoMembro?.let { it == 1 || it == 9 } ?: false

        if (isMotorista) {
            // Motoristas não têm filhos — mostra configurações próprias
            supportActionBar?.title = "Geral"
            mostrarConfigMotorista(container, usuario)
        } else {
            // Pais — carrega dados dos filhos
            val progressBar = ProgressBar(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).also { it.gravity = android.view.Gravity.CENTER_HORIZONTAL }
            }
            val alunosCarregados = listOf(AppSingleton.filho1, AppSingleton.filho2,
                AppSingleton.filho3, AppSingleton.filho4, AppSingleton.filho5).filterNotNull()
            if (alunosCarregados.isNotEmpty()) {
                mostrarAlunos(container, alunosCarregados, usuario?.id)
            } else if (usuario != null) {
                container.addView(progressBar)
                carregarAlunos(container, progressBar, usuario.id)
            } else {
                mostrarMensagem(container, "Faça login para ver os dados do aluno.")
            }
        }

        // ── Bottom Navigation ─────────────────────────────────────────
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationView)
        configurarNavegacao(bottomNav,
            itemActivoMotorista = R.id.nav_mot_config,
            itemActivoPai       = R.id.navigation_recados
        )
    }

    private fun carregarAlunos(container: LinearLayout, progress: View, userId: Long?) {
        if (userId == null) { container.removeView(progress); mostrarMensagem(container, "Utilizador não autenticado."); return }

        // Tenta carregar os filhos pelo idCrianca1..5
        val loggedUser = AppSingleton.loggedUser ?: return
        val ids = listOf(
            loggedUser.idCrianca1?.toLongOrNull(),
            loggedUser.idCrianca2?.toLongOrNull(),
            loggedUser.idCrianca3?.toLongOrNull(),
            loggedUser.idCrianca4?.toLongOrNull(),
            loggedUser.idCrianca5?.toLongOrNull()
        ).filterNotNull()

        if (ids.isEmpty()) {
            container.removeView(progress)
            mostrarMensagem(container, "Nenhum aluno vinculado à sua conta.\n\nSe é motorista, use a lista de crianças no menu principal.")
            return
        }

        val alunos = mutableListOf<AlunoDTO>()
        var pendentes = ids.size

        ids.forEach { id ->
            alunoService.getAlunoById(id).enqueue(object : Callback<JsonElement> {
                override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                    try {
                        if (r.isSuccessful && r.body() != null) {
                            val dto = AlunoLoader.parsearAlunoDTO(r.body()!!)
                            if (dto != null) synchronized(alunos) { alunos.add(dto) }
                        }
                    } catch (_: Exception) {}
                    synchronized(this) {
                        pendentes--
                        if (pendentes == 0) {
                            runOnUiThread {
                                container.removeView(progress)
                                if (alunos.isEmpty()) mostrarMensagem(container, "Não foi possível carregar os dados do aluno.")
                                else mostrarAlunos(container, alunos, userId)
                            }
                        }
                    }
                }
                override fun onFailure(c: Call<JsonElement>, t: Throwable) {
                    synchronized(this) {
                        pendentes--
                        if (pendentes == 0) runOnUiThread {
                            container.removeView(progress)
                            mostrarMensagem(container, "Sem conexão ao carregar dados do aluno.")
                        }
                    }
                }
            })
        }
    }

    private fun mostrarAlunos(container: LinearLayout, alunos: List<AlunoDTO>, userId: Long?) {
        alunos.sortedBy { it.nomeAluno }.forEach { aluno ->
            val card = LayoutInflater.from(this).inflate(R.layout.item_aluno_configuracoes, container, false)

            card.findViewById<TextView>(R.id.tvAlunoHeader).text =
                "👦 ${aluno.nomeAluno ?: "Aluno sem nome"}"

            val escola  = aluno.escola?.getName() ?: aluno.escola?.name ?: "Escola não definida"
            card.findViewById<TextView>(R.id.tvAlunoInfo).text = "🏫 $escola"

            // Endereço
            card.findViewById<EditText>(R.id.editAlunoEndereco).setText(aluno.enderecoAluno ?: "")

            // Período — Spinner
            val periodos = listOf("MANHA" to "Manhã", "TARDE" to "Tarde", "INTEGRAL" to "Integral")
            val spinnerPeriodo = card.findViewById<Spinner>(R.id.spinnerAlunoPeriodo)
            spinnerPeriodo.adapter = android.widget.ArrayAdapter(this,
                android.R.layout.simple_spinner_item, periodos.map { it.second })
                .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            val periodoIdx = periodos.indexOfFirst { it.first == aluno.periodo?.uppercase() }.coerceAtLeast(0)
            spinnerPeriodo.setSelection(periodoIdx)

            // Série — Spinner
            val series = listOf(
                "MATERNAL" to "Maternal", "JARDIM_I" to "Jardim I", "JARDIM_II" to "Jardim II",
                "PRE" to "Pré", "PRIMEIRO_ANO" to "1º ano", "SEGUNDO_ANO" to "2º ano",
                "TERCEIRO_ANO" to "3º ano", "QUARTO_ANO" to "4º ano", "QUINTO_ANO" to "5º ano",
                "SEXTO_ANO" to "6º ano", "SETIMO_ANO" to "7º ano", "OITAVO_ANO" to "8º ano",
                "NONO_ANO" to "9º ano", "PRIMEIRO_MEDIO" to "1º Médio",
                "SEGUNDO_MEDIO" to "2º Médio", "TERCEIRO_MEDIO" to "3º Médio"
            )
            val spinnerSerie = card.findViewById<Spinner>(R.id.spinnerAlunoSerie)
            spinnerSerie.adapter = android.widget.ArrayAdapter(this,
                android.R.layout.simple_spinner_item, series.map { it.second })
                .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            val serieIdx = series.indexOfFirst { it.first == aluno.serie?.uppercase() }.coerceAtLeast(0)
            spinnerSerie.setSelection(serieIdx)

            // Contactos agora estão na aba Conta (Meus Dados)

            card.findViewById<Button>(R.id.btnGuardarAluno).setOnClickListener {
                val uid = userId ?: return@setOnClickListener
                val aid = aluno.id ?: return@setOnClickListener
                val btn = it as Button
                btn.isEnabled = false

                // Salva endereço, período e série
                val periodoSelecionado = periodos[spinnerPeriodo.selectedItemPosition].first
                val serieSelecionada   = series[spinnerSerie.selectedItemPosition].first
                val dadosBody = JsonObject().apply {
                    addProperty("enderecoAluno", card.findViewById<EditText>(R.id.editAlunoEndereco).text.toString())
                    addProperty("periodo", periodoSelecionado)
                    addProperty("serie", serieSelecionada)
                }
                contratoService.atualizarDados(aid, uid, dadosBody).enqueue(object : Callback<JsonElement> {
                    override fun onResponse(c: Call<JsonElement>, r: Response<JsonElement>) {
                        runOnUiThread {
                            if (r.isSuccessful) {
                                aluno.apply {
                                    enderecoAluno = dadosBody.get("enderecoAluno").asString
                                    periodo = dadosBody.get("periodo").asString
                                    serie = dadosBody.get("serie").asString
                                }
                                Toast.makeText(this@ConfiguracoesActivity, "Dados do aluno guardados!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this@ConfiguracoesActivity, if (r.code() == 403) "Só funcionários podem editar escola/período." else "Erro ${r.code()}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    override fun onFailure(c: Call<JsonElement>, t: Throwable) {
                        runOnUiThread { Toast.makeText(this@ConfiguracoesActivity, "Sem conexão.", Toast.LENGTH_SHORT).show() }
                    }
                })
            }

            container.addView(card)
        }
    }

    private fun mostrarConfigMotorista(container: LinearLayout, usuario: org.aaf.escolar.MemberDTO?) {
        val loginService = retrofit.create(aaf.com.br.tefamel.network.LoginService::class.java)
        val contratoService = retrofit.create(aaf.com.br.tefamel.network.ContratoService::class.java)
        val uid = usuario?.id?.toString() ?: "anon"
        val carPrefs = getSharedPreferences("carros_motorista_$uid", android.content.Context.MODE_PRIVATE)

        // Nome + tipo
        val tvNome = TextView(this).apply {
            text = "${usuario?.name ?: "—"}\n${if ((usuario?.tipoMembro ?: 0) == 9) "Administrador" else "Motorista"}"
            textSize = 16f; setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFFFFB657.toInt()); setPadding(0, 0, 0, 16)
        }
        container.addView(tvNome)

        // Telefone
        val tilTel = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(0, 0, 0, 12) }
        val etTel = com.google.android.material.textfield.TextInputEditText(this).apply {
            hint = "Telefone"; setText(listOf(usuario?.telefone, usuario?.phoneNumber).firstOrNull { !it.isNullOrBlank() } ?: "")
            inputType = android.text.InputType.TYPE_CLASS_PHONE; textSize = 14f
        }
        val til1 = com.google.android.material.textfield.TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply { hint = "Telefone"; addView(etTel) }
        container.addView(til1)

        // Email
        val etEmail = com.google.android.material.textfield.TextInputEditText(this).apply {
            setText(usuario?.email ?: ""); inputType = android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; textSize = 14f
        }
        val til2 = com.google.android.material.textfield.TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply {
            hint = "E-mail"; addView(etEmail)
            layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 }
        }
        container.addView(til2)

        // Botão guardar
        val btnGuardar = android.widget.Button(this, null, com.google.android.material.R.attr.materialButtonStyle).apply {
            text = "Guardar"; setBackgroundColor(0xFFFFB657.toInt()); setTextColor(0xFFFFFFFF.toInt())
            layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 8; bottomMargin = 16 }
        }
        btnGuardar.setOnClickListener {
            val uid = usuario?.id ?: return@setOnClickListener
            val body = com.google.gson.JsonObject().apply {
                val t = etTel.text.toString().trim(); val e = etEmail.text.toString().trim()
                if (t.isNotEmpty()) addProperty("telefone", t)
                if (e.isNotEmpty()) addProperty("email", e)
            }
            loginService.atualizarDados(uid, body).enqueue(object : retrofit2.Callback<com.google.gson.JsonElement> {
                override fun onResponse(c: retrofit2.Call<com.google.gson.JsonElement>, r: retrofit2.Response<com.google.gson.JsonElement>) {
                    runOnUiThread { Toast.makeText(this@ConfiguracoesActivity, if (r.isSuccessful) "Guardado!" else "Erro ${r.code()}", Toast.LENGTH_SHORT).show() }
                }
                override fun onFailure(c: retrofit2.Call<com.google.gson.JsonElement>, t: Throwable) {
                    runOnUiThread { Toast.makeText(this@ConfiguracoesActivity, "Sem conexão.", Toast.LENGTH_SHORT).show() }
                }
            })
        }
        container.addView(btnGuardar)

        // WhatsApp admin
        val div = android.view.View(this).apply { setBackgroundColor(0xFFDDDDDD.toInt()); layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1).apply { topMargin = 8; bottomMargin = 16 } }
        container.addView(div)
        val btnWA = android.widget.Button(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "📞 Falar com Administrador"
            layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        btnWA.setOnClickListener {
            try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/5548999484089")).apply { setPackage("com.whatsapp") }) }
            catch (_: Exception) { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/5548999484089"))) }
        }
        container.addView(btnWA)

        // ── Secção de carros por período ──────────────────────────────
        val divCarros = android.view.View(this).apply {
            setBackgroundColor(0xFFDDDDDD.toInt())
            layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1).apply { topMargin = 16; bottomMargin = 16 }
        }
        container.addView(divCarros)

        val tvCarros = android.widget.TextView(this).apply {
            text = "Meus Carros por Período"
            textSize = 16f; setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFFFFB657.toInt())
            layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 12 }
        }
        container.addView(tvCarros)

        // Carrega apenas carros escolares com nome do motorista
        val monitorService = aaf.com.br.tefamel.network.RetrofitClient.getClient(aaf.com.br.tefamel.network.Util.getMonitorEndPoint()).create(aaf.com.br.tefamel.network.LoginService::class.java)
        monitorService.getCarrosEscolares().enqueue(object : retrofit2.Callback<com.google.gson.JsonElement> {
            override fun onResponse(c: retrofit2.Call<com.google.gson.JsonElement>, r: retrofit2.Response<com.google.gson.JsonElement>) {
                // CarroInfo: id, nome, motManha, motMeio, motNoite
                data class CarroInfo(val id: Long, val nome: String,
                    val motManha: String?, val motMeio: String?, val motNoite: String?)
                val carros = mutableListOf<CarroInfo>()
                try {
                    val arr = r.body()?.takeIf { it.isJsonArray }?.asJsonArray
                    arr?.forEach { el ->
                        try {
                            val obj = el.asJsonObject
                            fun s(k: String) = obj.get(k)?.takeIf { !it.isJsonNull }?.asString?.trim()
                            carros.add(CarroInfo(obj.get("id").asLong, obj.get("nome").asString.trim(),
                                s("motorista_manha"), s("motorista_meiodia"), s("motorista_noite")))
                        } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
                if (carros.isEmpty()) return

                runOnUiThread {
                    // Label do carro: mostra motoristas únicos configurados
                    val nomes = listOf("(Nenhum)") + carros.map { c ->
                        val mots = listOfNotNull(c.motManha, c.motMeio, c.motNoite).distinct()
                        if (mots.isNotEmpty()) "${c.nome} — ${mots.joinToString("/")}" else c.nome
                    }
                    val ids = listOf(-1L) + carros.map { it.id }

                    // Encontra o carro deste motorista para cada período (vem do servidor)
                    val nomeMotorista = (usuario?.name ?: "").trim()
                    fun carroIdParaPeriodo(key: String): Long {
                        // Procura no servidor qual carro tem este motorista neste período
                        val servidorId = when (key) {
                            "manha"   -> carros.firstOrNull { it.motManha?.equals(nomeMotorista, ignoreCase=true) == true }?.id
                            "meiodia" -> carros.firstOrNull { it.motMeio?.equals(nomeMotorista, ignoreCase=true) == true }?.id
                            "noite"   -> carros.firstOrNull { it.motNoite?.equals(nomeMotorista, ignoreCase=true) == true }?.id
                            else -> null
                        }
                        // Fallback: SharedPreferences local (para compatibilidade)
                        return servidorId ?: carPrefs.getLong("carro_$key", -1L)
                    }

                    val periodos = listOf("Manhã" to "manha", "Meio dia" to "meiodia", "Tarde/Noite" to "noite")
                    val spinnersMap = mutableMapOf<String, android.widget.Spinner>()

                    periodos.forEach { (label, key) ->
                        val row = android.widget.LinearLayout(this@ConfiguracoesActivity).apply {
                            orientation = android.widget.LinearLayout.HORIZONTAL
                            gravity = android.view.Gravity.CENTER_VERTICAL
                            layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 8 }
                        }
                        val tv = android.widget.TextView(this@ConfiguracoesActivity).apply {
                            text = label; textSize = 14f
                            maxLines = 1
                            setSingleLine(true)
                            layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = 12 }
                        }
                        val sp = android.widget.Spinner(this@ConfiguracoesActivity).apply {
                            adapter = android.widget.ArrayAdapter(this@ConfiguracoesActivity, android.R.layout.simple_spinner_dropdown_item, nomes)
                            layoutParams = android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        // Restaura do servidor (ou SharedPreferences como fallback)
                        val savedId = carroIdParaPeriodo(key)
                        val idx = ids.indexOf(savedId).coerceAtLeast(0)
                        sp.setSelection(idx)
                        spinnersMap[key] = sp
                        row.addView(tv); row.addView(sp); container.addView(row)
                    }

                    val btnSalvarCarros = android.widget.Button(this@ConfiguracoesActivity, null, com.google.android.material.R.attr.materialButtonStyle).apply {
                        text = "Guardar carros"
                        setBackgroundColor(0xFFFFB657.toInt()); setTextColor(0xFFFFFFFF.toInt())
                        layoutParams = android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 4; bottomMargin = 8 }
                    }
                    btnSalvarCarros.setOnClickListener {
                        val edit = carPrefs.edit()
                        val nomeMotorista = usuario?.name ?: return@setOnClickListener
                        val monSvc = aaf.com.br.tefamel.network.RetrofitClient
                            .getClient(aaf.com.br.tefamel.network.Util.getMonitorEndPoint())
                            .create(aaf.com.br.tefamel.network.LoginService::class.java)

                        spinnersMap.forEach { (key, sp) ->
                            val selectedId = ids[sp.selectedItemPosition]
                            edit.putLong("carro_$key", selectedId)
                            if (selectedId > 0) {
                                monSvc.setMotoristaEmCarro(selectedId, key, nomeMotorista)
                                    .enqueue(object : retrofit2.Callback<com.google.gson.JsonElement> {
                                        override fun onResponse(c: retrofit2.Call<com.google.gson.JsonElement>, r: retrofit2.Response<com.google.gson.JsonElement>) {}
                                        override fun onFailure(c: retrofit2.Call<com.google.gson.JsonElement>, t: Throwable) {}
                                    })
                            }
                        }
                        edit.apply()
                        Toast.makeText(this@ConfiguracoesActivity, "Carros guardados!", Toast.LENGTH_SHORT).show()
                    }
                    container.addView(btnSalvarCarros)
                }
            }
            override fun onFailure(c: retrofit2.Call<com.google.gson.JsonElement>, t: Throwable) {}
        })
    }

    private fun mostrarMensagem(container: LinearLayout, msg: String) {
        val tv = TextView(this).apply {
            text = msg; textSize = 14f; setPadding(0, 24, 0, 0); setTextColor(0xFF666666.toInt())
        }
        container.addView(tv)
    }
}
