package aaf.com.br.tefamel.network;

import org.aaf.escolar.BoletoDTO;
import com.google.gson.JsonElement; // Novo import necessário

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.Body;
import retrofit2.http.PUT;

public interface ContratoService {

    // Contratos de um aluno
    @GET("EscolarWebService/rest/students/contratos/{idAluno}")
    Call<JsonElement> getContratosAluno(
            @Path("idAluno") Long idAluno
    );


    // Boletos de um contrato
    @GET("EscolarWebService/rest/students/boletos/{idContrato}")
    Call<List<BoletoDTO>> getBoletos(
            @Path("idContrato") Long idContrato
    );

    // PDF de um boleto específico (JSON convertido em byte[])
    @GET("EscolarWebService/rest/students/boleto/{idBoleto}")
    Call<JsonElement> getBoletoPDF( // <-- CORRIGIDO para JsonElement
                                    @Path("idBoleto") Long idBoleto
    );

    // PDF da declaração de IR de um contrato (JSON convertido em byte[])
    @GET("EscolarWebService/rest/students/declaracaoIR/{idContrato}")
    Call<JsonElement> getPDFDeclaracaoIR( // <-- CORRIGIDO para JsonElement
                                          @Path("idContrato") Long idContrato
    );


    @GET("EscolarWebService/rest/students/declaracaoIR/{idContrato}")
    Call<JsonElement> getContratoPDF( // <-- CORRIGIDO para JsonElement
                                          @Path("idContrato") Long idContrato );

    // NOVO: dados Pix de um boleto (Feature pagamento)
    @GET("EscolarWebService/rest/students/boleto/{idBoleto}/pix")
    Call<JsonElement> getPixInfo(
            @Path("idBoleto") Long idBoleto
    );

    // NOVO: editar contatos de emergência (motorista/monitor)
    @PUT("EscolarWebService/rest/students/{id}/contatos")
    Call<JsonElement> atualizarContatos(
            @Path("id") Long idAluno,
            @Query("memberId") Long memberId,
            @Body JsonElement body
    );

    // NOVO: trocar carro IDA/VOLTA (motorista/monitor)
    @PUT("EscolarWebService/rest/students/{id}/carro")
    Call<JsonElement> atualizarCarro(
            @Path("id") Long idAluno,
            @Query("memberId") Long memberId,
            @Body JsonElement body
    );

    // Editar escola, período e endereço
    @PUT("EscolarWebService/rest/students/{id}/dados")
    Call<JsonElement> atualizarDados(
            @Path("id") Long idAluno,
            @Query("memberId") Long memberId,
            @Body JsonElement body
    );

    // Salvar coordenadas GPS da casa do aluno
    @PUT("EscolarWebService/rest/students/{id}/coordenadas")
    Call<JsonElement> atualizarCoordenadas(
            @Path("id") Long idAluno,
            @Query("memberId") Long memberId,
            @Body JsonElement body
    );

    // Configurar trocas (carros IDA/VOLTA e até 3 trocas por sentido)
    @PUT("EscolarWebService/rest/students/{id}/trocas")
    Call<JsonElement> atualizarTrocas(
            @Path("id") Long idAluno,
            @Query("memberId") Long memberId,
            @Body JsonElement body
    );

    // Listar todos os carros disponíveis
    @GET("EscolarWebService/rest/carros")
    Call<JsonElement> listarCarros();
}