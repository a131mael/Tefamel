package aaf.com.br.tefamel.utils;

import android.content.Context;
import android.os.Environment;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import aaf.com.br.tefamel.network.ContratoService;

public class PDFManager {

    private static final String TAG = "PDFManager";

    public static void baixarBoletoPDF(Context context, ContratoService service, Long idBoleto, String nomeArquivo) {
        service.getBoletoPDF(idBoleto).enqueue(new Callback<ResponseBody>() {
            @Override


            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        byte[] pdfBytes = response.body().bytes();
                        salvarPDF(context, pdfBytes, nomeArquivo);
                    } catch (Exception e) {
                        Log.e(TAG, "Erro ao salvar boleto PDF: " + e.getMessage());
                    }
                } else {
                    Log.e(TAG, "Erro boleto PDF. Código: " + response.code());
                }
            }
            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Log.e(TAG, "Falha de rede boleto.", t);
            }
        });
    }

    public static void baixarDeclaracaoIR(Context context, ContratoService service, Long idContrato, String nomeArquivo) {
        service.getPDFDeclaracaoIR(idContrato).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        byte[] pdfBytes = response.body().bytes();
                        salvarPDF(context, pdfBytes, nomeArquivo);
                    } catch (Exception e) {
                        Log.e(TAG, "Erro ao salvar IR PDF: " + e.getMessage());
                    }
                } else {
                    Log.e(TAG, "Erro IR PDF. Código: " + response.code());
                }
            }
            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Log.e(TAG, "Falha de rede IR.", t);
            }
        });
    }

    private static void salvarPDF(Context context, byte[] pdfBytes, String nomeArquivo) {
        try {
            File file = new File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), nomeArquivo + ".pdf");
            FileOutputStream fos = new FileOutputStream(file);
            fos.write(pdfBytes);
            fos.close();
            Log.d(TAG, "PDF salvo: " + file.getAbsolutePath());
        } catch (IOException e) {
            Log.e(TAG, "Erro ao salvar PDF: " + e.getMessage());
        }
    }
}
