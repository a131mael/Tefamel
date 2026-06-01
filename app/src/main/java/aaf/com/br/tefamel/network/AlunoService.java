package aaf.com.br.tefamel.network;

import com.google.gson.JsonElement;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface AlunoService {

    // Retorna um aluno por ID
    @GET("EscolarWebService/rest/students/{idAluno}")
    Call<JsonElement> getAlunoById(
            @Path("idAluno") Long idAluno
    );

    // Retorna alunos do carro do motorista/monitor (todos=false, default)
    @GET("EscolarWebService/rest/students")
    Call<JsonElement> getTodosAlunos(
            @Query("memberId") Long memberId
    );

    // Retorna TODOS os alunos do ano (todos=true) para motorista/monitor seleccionar
    @GET("EscolarWebService/rest/students")
    Call<JsonElement> getTodosAlunosGeral(
            @Query("memberId") Long memberId,
            @Query("todos") boolean todos
    );

}
