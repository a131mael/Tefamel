package aaf.com.br.tefamel.utils;

import android.content.Context;
import android.os.Environment;
import android.util.Log;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import aaf.com.br.tefamel.network.ContratoService;

public class PDFManager {

    private static final String TAG = "PDFManager";

    // ------------------- Boletos -------------------
    public static void baixarBoletoPDF(Context context, ContratoService service, Long idBoleto, String nomeArquivo) {

        // CORREÇÃO: Deve esperar JsonElement para processar o objeto JSON complexo
        service.getBoletoPDF(idBoleto).enqueue(new Callback<JsonElement>() {
            @Override
            public void onResponse(Call<JsonElement> call, Response<JsonElement> response) {

                if (response.isSuccessful() && response.body() != null && response.body().isJsonObject()) {

                    JsonObject jsonObject = response.body().getAsJsonObject();

                    // Extrai o array de bytes da chave "@items"
                    if (jsonObject.has("@items") && jsonObject.get("@items").isJsonArray()) {

                        // Converte o JsonArray (a lista de bytes) para String
                        String contentJsonString = jsonObject.getAsJsonArray("@items").toString();

                        try {
                            byte[] pdfBytes = PDFUtils.converterJsonParaByteArray(contentJsonString);
                            salvarPDF(context, pdfBytes, nomeArquivo);
                        } catch (Exception e) {
                            Log.e(TAG, "Erro ao converter ou salvar o PDF do boleto: " + e.getMessage());
                            e.printStackTrace();
                        }
                    } else {
                        Log.e(TAG, "Resposta do servidor não contém o array '@items' esperado.");
                    }
                } else {
                    Log.e(TAG, "Falha na resposta do Boleto PDF. Código: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<JsonElement> call, Throwable t) {
                Log.e(TAG, "Falha de rede ao baixar boleto.", t);
            }
        });
    }

    // ------------------- Declaração IR -------------------
    public static void baixarDeclaracaoIR(Context context, ContratoService service, Long idContrato, String nomeArquivo) {

        // CORREÇÃO: Deve esperar JsonElement
        service.getPDFDeclaracaoIR(idContrato).enqueue(new Callback<JsonElement>() {
            @Override
            public void onResponse(Call<JsonElement> call, Response<JsonElement> response) {

                if (response.isSuccessful() && response.body() != null && response.body().isJsonObject()) {

                    JsonObject jsonObject = response.body().getAsJsonObject();

                    // Extrai o array de bytes da chave "@items"
                    if (jsonObject.has("@items") && jsonObject.get("@items").isJsonArray()) {

                        String contentJsonString = jsonObject.getAsJsonArray("@items").toString();

                        try {
                            byte[] pdfBytes = PDFUtils.converterJsonParaByteArray(contentJsonString);
                            salvarPDF(context, pdfBytes, nomeArquivo);
                        } catch (Exception e) {
                            Log.e(TAG, "Erro ao converter ou salvar o PDF de IR: " + e.getMessage());
                            e.printStackTrace();
                        }
                    } else {
                        Log.e(TAG, "Resposta do servidor não contém o array '@items' esperado.");
                    }
                } else {
                    Log.e(TAG, "Falha na resposta do PDF de IR. Código: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<JsonElement> call, Throwable t) {
                Log.e(TAG, "Falha de rede ao baixar IR.", t);
            }
        });
    }

    // ------------------- Método genérico de salvar PDF -------------------
    private static void salvarPDF(Context context, byte[] pdfBytes, String nomeArquivo) {
        try {
            File file = new File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), nomeArquivo + ".pdf");

            FileOutputStream fos = new FileOutputStream(file);
            fos.write(pdfBytes);
            fos.close();
            Log.d(TAG, "PDF salvo com sucesso em: " + file.getAbsolutePath());
        } catch (IOException e) {
            Log.e(TAG, "Erro ao salvar o PDF: " + e.getMessage());
            e.printStackTrace();
        }
    }
}