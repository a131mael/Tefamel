package aaf.com.br.tefamel.utils;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.lang.reflect.Type;
import java.util.Date;

public class DateDeserializer implements JsonDeserializer<Date> {

    @Override
    public Date deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) {
        if (json == null || json.isJsonNull()) {
            return null;
        }

        try {
            // Caso 1: valor simples (ex: 1760009894000)
            if (json.isJsonPrimitive()) {
                long time = json.getAsLong();
                return new Date(time);
            }

            // Caso 2: objeto Timestamp vindo do servidor
            if (json.isJsonObject()) {
                JsonObject obj = json.getAsJsonObject();

                if (obj.has("time")) {
                    JsonElement timeElem = obj.get("time");
                    long time = timeElem.getAsLong();
                    return new Date(time);
                }
            }

            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
