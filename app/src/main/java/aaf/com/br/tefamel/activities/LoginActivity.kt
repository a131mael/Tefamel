package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.R
import aaf.com.br.tefamel.network.LoginService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.utils.PreferencesManager
import aaf.com.br.tefamel.utils.AlunoLoader
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.messaging.FirebaseMessaging
import org.aaf.escolar.MemberDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginActivity : AppCompatActivity() {
    private lateinit var btnLogin: Button
    private lateinit var etCpf: EditText
    private lateinit var etPassword: EditText
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        Util.init(this)  // detectar rede (local vs externa) uma única vez
        btnLogin    = findViewById(R.id.btnLogin)
        etCpf       = findViewById(R.id.etCpf)
        etPassword  = findViewById(R.id.etPassword)
        progressBar = findViewById(R.id.progressBarLogin)

        val preferencesManager = PreferencesManager(this)
        val id = preferencesManager.recuperarDados("id")

        if (id != null) {
            mostrarLoading(true)
            val service = RetrofitClient.getClient(Util.getEndPoint()).create(LoginService::class.java)
            service.getById(id).enqueue(object : Callback<MemberDTO> {
                override fun onResponse(call: Call<MemberDTO>, response: Response<MemberDTO>) {
                    mostrarLoading(false)
                    val member = if (response.isSuccessful) response.body() else null
                    if (member != null) {
                        AppSingleton.filho1 = null; AppSingleton.filho2 = null
                        AppSingleton.filho3 = null; AppSingleton.filho4 = null
                        AppSingleton.filho5 = null; AppSingleton.contratos = null
                        AppSingleton.loggedUser = member
                        navegarAposLogin(member)
                    } else {
                        // Sessão expirou ou erro — mostra o form de login
                        preferencesManager.limparDados()
                    }
                }
                override fun onFailure(call: Call<MemberDTO>, t: Throwable) {
                    mostrarLoading(false)
                    Toast.makeText(
                        this@LoginActivity,
                        "Sem conexão com o servidor. Verifique sua internet.",
                        Toast.LENGTH_LONG
                    ).show()
                    preferencesManager.limparDados()
                }
            })
        }

        btnLogin.setOnClickListener {
            val cpf      = etCpf.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (cpf.isEmpty()) { etCpf.error = "CPF obrigatório"; return@setOnClickListener }
            if (password.isEmpty()) { etPassword.error = "Senha obrigatória"; return@setOnClickListener }

            mostrarLoading(true)
            btnLogin.isEnabled = false

            val service = RetrofitClient.getClient(Util.getEndPoint()).create(LoginService::class.java)
            service.login(cpf, password).enqueue(object : Callback<MemberDTO> {
                override fun onResponse(call: Call<MemberDTO>, response: Response<MemberDTO>) {
                    mostrarLoading(false)
                    btnLogin.isEnabled = true

                    if (response.isSuccessful) {
                        val member = response.body()
                        if (member != null) {
                            // Limpa dados do utilizador anterior
                            AppSingleton.filho1 = null; AppSingleton.filho2 = null
                            AppSingleton.filho3 = null; AppSingleton.filho4 = null
                            AppSingleton.filho5 = null; AppSingleton.contratos = null
                            AppSingleton.loggedUser = member
                            preferencesManager.salvarDados("usuario", cpf)
                            preferencesManager.salvarDados("senha", password)
                            preferencesManager.salvarDados("id", member.id.toString())
                            navegarAposLogin(member)
                        } else {
                            Toast.makeText(this@LoginActivity, "CPF ou senha incorretos.", Toast.LENGTH_LONG).show()
                        }
                    } else if (response.code() == 401 || response.code() == 403) {
                        Toast.makeText(this@LoginActivity, "CPF ou senha incorretos.", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this@LoginActivity, "Erro no servidor (${response.code()}). Tente novamente.", Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<MemberDTO>, t: Throwable) {
                    mostrarLoading(false)
                    btnLogin.isEnabled = true
                    Toast.makeText(
                        this@LoginActivity,
                        "Sem conexão com o servidor. Verifique sua internet.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            })
        }
    }

    private fun navegarAposLogin(member: MemberDTO) {
        if (member.tipoMembro == 1 || member.tipoMembro == 9) {
            startActivity(Intent(this, RotaActivity::class.java))
            finish()
        } else {
            AlunoLoader.carregarAlunos(member) {
                startActivity(Intent(this, DashboardActivity::class.java))
                finish()
            }
        }
    }


    private fun mostrarLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        btnLogin.visibility    = if (show) View.GONE    else View.VISIBLE
    }
}
