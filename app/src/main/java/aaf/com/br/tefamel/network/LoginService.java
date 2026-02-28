package aaf.com.br.tefamel.network;

import org.aaf.escolar.MemberDTO;

import java.util.List;

import aaf.com.br.tefamel.models.Coordenada;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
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
}
