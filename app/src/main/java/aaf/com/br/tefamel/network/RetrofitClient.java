package aaf.com.br.tefamel.network;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {

    // Um mapa para armazenar instâncias de Retrofit baseadas no baseUrl
    private static final Map<String, Retrofit> retrofitInstances = new HashMap<>();

    public static Retrofit getClient(String baseUrl) {
        // Verifica se já existe uma instância para o baseUrl
        if (!retrofitInstances.containsKey(baseUrl)) {
            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            retrofitInstances.put(baseUrl, retrofit); // Salva a nova instância no mapa
        }
        return retrofitInstances.get(baseUrl); // Retorna a instância correspondente ao baseUrl
    }
}
