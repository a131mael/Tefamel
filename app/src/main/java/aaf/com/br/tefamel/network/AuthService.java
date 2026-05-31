package aaf.com.br.tefamel.network;

import java.util.Map;

import aaf.com.br.tefamel.network.AuthResponse;
import retrofit2.Call;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.Header;
import retrofit2.http.HeaderMap;
import retrofit2.http.POST;

public interface AuthService {
    @FormUrlEncoded
    @POST("newkoauth/oauth/token")
    Call<AuthResponse> getAuthToken(
            @HeaderMap Map<String, String> headers,  // Correção aqui
            @Field("grant_type") String grantType,
            @Field("username") String username,
            @Field("password") String password
    );
}
