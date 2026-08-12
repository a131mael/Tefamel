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

    // Retorna configuração de trocas (IDA/VOLTA) de um aluno
    @GET("EscolarWebService/rest/students/{idAluno}/trocas")
    Call<JsonElement> getTrocasAluno(
            @Path("idAluno") Long idAluno
    );

    // Retorna crianças DO carro com o papel (LEVA/PEGA/LEVA_TROCA/PEGA_TROCA)
    @GET("EscolarWebService/rest/students/rota-carro")
    Call<JsonElement> getRotaCarro(
            @Query("carroId") Long carroId,
            @Query("memberId") Long memberId
    );

    // Retorna alunos do carro do motorista/monitor (todos=false, default)
    @GET("EscolarWebService/rest/students")
    Call<JsonElement> getTodosAlunos(
            @Query("memberId") Long memberId
    );

    // Retorna alunos de um carro específico (para motoristas sem FuncionarioCarro)
    @GET("EscolarWebService/rest/students")
    Call<JsonElement> getTodosAlunosByCarroId(
            @Query("memberId") Long memberId,
            @Query("carroId") Long carroId
    );

    // Retorna TODOS os alunos do ano (todos=true) para motorista/monitor seleccionar
    @GET("EscolarWebService/rest/students")
    Call<JsonElement> getTodosAlunosGeral(
            @Query("memberId") Long memberId,
            @Query("todos") boolean todos
    );

}
