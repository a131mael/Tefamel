package aaf.com.br.tefamel.network;

import org.aaf.escolar.BoletoDTO;
import com.google.gson.JsonElement; // Novo import necessário

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;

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
}