package aaf.com.br.tefamel.network;

import java.util.List;

import aaf.com.br.tefamel.models.Coordenada;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Path;
import retrofit2.http.Query;

// Ajuste no nome da classe e método conforme necessário
public interface CarLocationService {
    @GET("trajetos/{idVeiculo}/{inicio}/{fim}")
    Call<List<Coordenada>> getCarLocations(
            @Header("Authorization") String authorization,
            @Path("idVeiculo") int vehicleId,  // Parametrizando o idVeiculo
            @Path("inicio") String startDate,  // Parametrizando o inicio
            @Path("fim") String endDate  // Parametrizando o fim
    );
}