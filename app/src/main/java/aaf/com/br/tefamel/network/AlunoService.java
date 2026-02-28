package aaf.com.br.tefamel.network;

import com.google.gson.JsonElement;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;

public interface AlunoService {

    // Retorna um aluno por ID
    @GET("EscolarWebService/rest/students/{idAluno}")
    Call<JsonElement> getAlunoById(
            @Path("idAluno") Long idAluno
    );

}
