package aaf.com.br.tefamel.utils;

import com.google.gson.Gson;

public class PDFUtils {

    public static byte[] converterJsonParaByteArray(String json) {
        if (json == null || json.isEmpty()) return new byte[0];

        Gson gson = new Gson();
        int[] intArray = gson.fromJson(json, int[].class);

        byte[] bytes = new byte[intArray.length];
        for (int i = 0; i < intArray.length; i++) {
            bytes[i] = (byte) intArray[i];
        }

        return bytes;
    }
}
