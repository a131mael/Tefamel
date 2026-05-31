package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.network.LoginService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.utils.PreferencesManager
import aaf.com.br.tefamel.utils.AlunoLoader
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import org.aaf.escolar.MemberDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginActivity : AppCompatActivity() {
    private lateinit var btnLogin: Button
    private lateinit var etCpf: EditText
    private lateinit var etPassword: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val preferencesManager = PreferencesManager(this)

        val usuario = preferencesManager.recuperarDados("usuario")
        val senha = preferencesManager.recuperarDados("senha")

        if (usuario != null && senha != null) {
            val id = preferencesManager.recuperarDados("id") ?: return

            val service = RetrofitClient.getClient(Util.getEndPoint()).create(LoginService::class.java)
            service.getById(id).enqueue(object : Callback<MemberDTO> {
                override fun onResponse(call: Call<MemberDTO>, response: Response<MemberDTO>) {
                    if (response.isSuccessful) {
                        val member = response.body() ?: return
                        AppSingleton.loggedUser = member

                        // Motorista (1) ou Monitor (9) vão direto para Lista de Crianças
                        if (member.tipoMembro == 1 || member.tipoMembro == 9) {
                            val intent = Intent(this@LoginActivity, ListaCriancasActivity::class.java)
                            startActivity(intent)
                            finish()
                        } else {
                            // Responsável: carrega filhos e vai para Dashboard
                            AlunoLoader.carregarAlunos(member) {
                                val intent = Intent(this@LoginActivity, DashboardActivity::class.java)
                                startActivity(intent)
                                finish()
                            }
                        }

                    } else {
                        Log.e("LoginActivity", "Erro ao recuperar usuário: ${response.code()}")
                    }
                }

                override fun onFailure(call: Call<MemberDTO>, t: Throwable) {
                    Log.e("LoginActivity", "Falha na chamada de login automático: ${t.message}")
                }
            })

        } else {
            // Inicializar os elementos do layout
            btnLogin = findViewById(R.id.btnLogin)
            etCpf = findViewById(R.id.etCpf)
            etPassword = findViewById(R.id.etPassword)

            btnLogin.setOnClickListener {
                val cpf = etCpf.text.toString()
                val password = etPassword.text.toString()

                if (cpf.isNotEmpty() && password.isNotEmpty()) {

                    val service = RetrofitClient.getClient(Util.getEndPoint()).create(LoginService::class.java)
                    service.login(cpf, password).enqueue(object : Callback<MemberDTO> {
                        override fun onResponse(call: Call<MemberDTO>, response: Response<MemberDTO>) {
                            if (response.isSuccessful) {
                                val member = response.body() ?: return
                                AppSingleton.loggedUser = member

                                // Salva dados no PreferencesManager
                                preferencesManager.salvarDados("usuario", cpf)
                                preferencesManager.salvarDados("senha", password)
                                preferencesManager.salvarDados("id", member.id.toString())

                                // Motorista (1) ou Monitor (9) vão direto para Lista de Crianças
                                if (member.tipoMembro == 1 || member.tipoMembro == 9) {
                                    val intent = Intent(this@LoginActivity, ListaCriancasActivity::class.java)
                                    startActivity(intent)
                                    finish()
                                } else {
                                    // Responsável: carrega filhos e vai para Dashboard
                                    AlunoLoader.carregarAlunos(member) {
                                        val intent = Intent(this@LoginActivity, DashboardActivity::class.java)
                                        startActivity(intent)
                                        finish()
                                    }
                                }

                            } else {
                                Log.e("LoginActivity", "Erro ao fazer login: ${response.code()}")
                            }
                        }

                        override fun onFailure(call: Call<MemberDTO>, t: Throwable) {
                            Log.e("LoginActivity", "Falha na chamada de login: ${t.message}")
                        }
                    })
                } else {
                    etCpf.error = "CPF é obrigatório"
                    etPassword.error = "Senha é obrigatória"
                }
            }
        }
    }
}
