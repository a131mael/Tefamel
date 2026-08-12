package aaf.com.br.tefamel.utils

import aaf.com.br.tefamel.network.LoginService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.google.gson.JsonElement
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

object FcmTokenHelper {

    fun registrar(context: android.content.Context? = null) {
        val user = AppSingleton.loggedUser ?: return
        val id = user.id ?: return

        val endpoint = Util.getEndPoint()
        Log.d("FcmTokenHelper", "id=$id endpoint=$endpoint")

        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                Log.d("FcmTokenHelper", "Token FCM obtido para id=$id")
                val body = com.google.gson.JsonObject().apply {
                    addProperty("tokenFCM", token)
                }
                val service = RetrofitClient.getClient(endpoint).create(LoginService::class.java)
                service.atualizarToken(id, body).enqueue(object : Callback<JsonElement> {
                    override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                        Log.d("FcmTokenHelper", "Token registado: ${response.code()}")
                    }
                    override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                        Log.w("FcmTokenHelper", "Falha: ${t.message}")
                    }
                })
            }
            .addOnFailureListener { e ->
                Log.w("FcmTokenHelper", "Firebase erro: ${e.message}")
            }
    }
}
