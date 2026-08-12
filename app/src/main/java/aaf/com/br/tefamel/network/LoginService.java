package aaf.com.br.tefamel.network;

import org.aaf.escolar.MemberDTO;


import com.google.gson.JsonElement;
import org.aaf.escolar.MemberDTO;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

public interface LoginService {
    @POST("EscolarWebService/rest/members")
    Call<Void> sendDeviceToken(@Body MemberDTO request);


    @GET("EscolarWebService/rest/login/{login}/{senha}/")
    Call<MemberDTO> login(
            @Path("login") String login,  // Parametrizando o inicio
            @Path("senha") String senha  // Parametrizando o fim
    );

    @GET("EscolarWebService/rest/login/{id}")
    Call<MemberDTO> getById(
            @Path("id") String login

    );

    // NOVO: actualizar preferências do pai (distância alerta, notif email, etc.)
    @PUT("EscolarWebService/rest/members/{id}/preferencias")
    Call<JsonElement> atualizarPreferencias(
            @Path("id") Long id,
            @Body JsonElement body
    );

    // NOVO: actualizar token FCM + localização
    @PUT("EscolarWebService/rest/members/{id}/token")
    Call<JsonElement> atualizarToken(
            @Path("id") Long id,
            @Body JsonElement body
    );

    // Registar token FCM pelo login — usa EscolarWebService
    @PUT("EscolarWebService/rest/members/token/by-login")
    Call<JsonElement> registrarTokenFCMPorLogin(@Body JsonElement body);

    // Carros escolares com motoristas por período
    @GET("monitoramento-escolar/api/carros/escolar")
    Call<JsonElement> getCarrosEscolares();

    // Associar motorista a carro num período (guarda no servidor)
    @PUT("monitoramento-escolar/api/carros/{id}/motorista")
    Call<JsonElement> setMotoristaEmCarro(
            @retrofit2.http.Path("id") Long carroId,
            @retrofit2.http.Query("periodo") String periodo,
            @retrofit2.http.Query("nome") String nome);

    // Editar dados pessoais (telefone + localização da casa)
    @PUT("EscolarWebService/rest/members/{id}/dados")
    Call<JsonElement> atualizarDados(
            @Path("id") Long id,
            @Body JsonElement body
    );
}
