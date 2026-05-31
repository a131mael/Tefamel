package aaf.com.br.tefamel.utils;

import com.google.gson.*;
import org.aaf.escolar.BoletoDTO;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class BoletoListDeserializer implements JsonDeserializer<List<BoletoDTO>> {

    @Override
    public List<BoletoDTO> deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        if (json == null || !json.isJsonObject()) {
            return new ArrayList<>();
        }

        JsonObject jsonObject = json.getAsJsonObject();

        // Pega o array de boletos dentro de @items
        JsonArray itemsArray = new JsonArray();
        if (jsonObject.has("@items") && jsonObject.get("@items").isJsonArray()) {
            itemsArray = jsonObject.getAsJsonArray("@items");
        }

        List<BoletoDTO> boletos = new ArrayList<>();
        for (JsonElement element : itemsArray) {
            BoletoDTO boleto = context.deserialize(element, BoletoDTO.class);
            boletos.add(boleto);
        }

        return boletos;
    }
}
