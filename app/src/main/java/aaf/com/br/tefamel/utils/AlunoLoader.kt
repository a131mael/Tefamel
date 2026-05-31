package aaf.com.br.tefamel.utils

import aaf.com.br.tefamel.network.AlunoService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import android.util.Log
import org.aaf.escolar.AlunoDTO
import org.aaf.escolar.MemberDTO
import com.google.gson.Gson
import com.google.gson.JsonElement
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

object AlunoLoader {

    /**
     * Carrega os AlunoDTOs correspondentes aos IDs do MemberDTO (idCrianca1..5)
     * Preenche AppSingleton.filho1..5
     * Chama callback quando todos forem carregados
     */
    fun carregarAlunos(member: MemberDTO, callback: () -> Unit) {

        val alunoService = RetrofitClient.getClient(Util.getEndPoint()).create(AlunoService::class.java)

        // Lista de pares de ID e referência no AppSingleton
        val filhos = listOf(
            Pair(member.idCrianca1, "filho1"),
            Pair(member.idCrianca2, "filho2"),
            Pair(member.idCrianca3, "filho3"),
            Pair(member.idCrianca4, "filho4"),
            Pair(member.idCrianca5, "filho5")
        )

        // Lista para controlar quantos callbacks já terminaram
        var totalToLoad = filhos.count { it.first != null }
        if (totalToLoad == 0) {
            // Nenhum filho para carregar, chama callback imediatamente
            callback()
            return
        }

        filhos.forEach { (idStr, campo) ->
            if (!idStr.isNullOrEmpty()) {
                val id = idStr.toLongOrNull()
                if (id != null) {
                    alunoService.getAlunoById(id).enqueue(object : Callback<JsonElement> {
                        override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                            if (response.isSuccessful && response.body() != null) {
                                try {
                                    val json = response.body()!!
                                    val aluno = Gson().fromJson(json, AlunoDTO::class.java)

                                    // Seta no AppSingleton
                                    when (campo) {
                                        "filho1" -> AppSingleton.filho1 = aluno
                                        "filho2" -> AppSingleton.filho2 = aluno
                                        "filho3" -> AppSingleton.filho3 = aluno
                                        "filho4" -> AppSingleton.filho4 = aluno
                                        "filho5" -> AppSingleton.filho5 = aluno
                                    }
                                } catch (e: Exception) {
                                    Log.e("AlunoLoader", "Erro ao desserializar aluno: ${e.message}")
                                }
                            } else {
                                Log.e("AlunoLoader", "Erro ao carregar aluno ID $id: ${response.code()}")
                            }

                            // Verifica se todos terminaram
                            totalToLoad--
                            if (totalToLoad == 0) {
                                callback()
                            }
                        }

                        override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                            Log.e("AlunoLoader", "Falha ao carregar aluno ID $id: ${t.message}")
                            totalToLoad--
                            if (totalToLoad == 0) {
                                callback()
                            }
                        }
                    })
                } else {
                    totalToLoad--
                    if (totalToLoad == 0) callback()
                }
            }
        }
    }
}
