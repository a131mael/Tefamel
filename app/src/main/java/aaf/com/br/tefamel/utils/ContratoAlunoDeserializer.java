package aaf.com.br.tefamel.utils;

import com.google.gson.*;
import org.aaf.escolar.BoletoDTO;
import org.aaf.escolar.ContratoAlunoDTO;
import org.aaf.escolar.AlunoDTO;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * Desserializador customizado para ContratoAlunoDTO,
 * garantindo que 'boletos' e 'aluno' sejam tratados corretamente.
 */
public class ContratoAlunoDeserializer implements JsonDeserializer<ContratoAlunoDTO> {

    @Override
    public ContratoAlunoDTO deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        if (json == null || !json.isJsonObject()) {
            return null;
        }

        JsonObject jsonObject = json.getAsJsonObject();
        ContratoAlunoDTO contrato = new ContratoAlunoDTO();

        // Desserializar campos simples
        if (jsonObject.has("idContrato") && !jsonObject.get("idContrato").isJsonNull()) {
            contrato.setIdContrato(jsonObject.get("idContrato").getAsLong());
        }

        if (jsonObject.has("ano") && !jsonObject.get("ano").isJsonNull()) {
            contrato.setAno(jsonObject.get("ano").getAsShort());
        }

        if (jsonObject.has("nomeResponsavel") && !jsonObject.get("nomeResponsavel").isJsonNull()) {
            contrato.setNomeResponsavel(jsonObject.get("nomeResponsavel").getAsString());
        }

        if (jsonObject.has("valorContrato") && !jsonObject.get("valorContrato").isJsonNull()) {
            contrato.setValorContrato(jsonObject.get("valorContrato").getAsDouble());
        }

        if (jsonObject.has("dataCriacao") && !jsonObject.get("dataCriacao").isJsonNull()) {
            contrato.setDataCriacao(context.deserialize(jsonObject.get("dataCriacao"), java.util.Date.class));
        }

        // Desserializar o objeto aluno
        if (jsonObject.has("aluno") && !jsonObject.get("aluno").isJsonNull()) {
            contrato.setAluno(context.deserialize(jsonObject.get("aluno"), AlunoDTO.class));
        }

        // Desserializar a lista de boletos
        List<BoletoDTO> boletos = new ArrayList<>();
        if (jsonObject.has("boletos") && !jsonObject.get("boletos").isJsonNull()) {
            JsonElement boletosElement = jsonObject.get("boletos");

            if (boletosElement.isJsonObject() && boletosElement.getAsJsonObject().has("@items")) {
                JsonArray itemsArray = boletosElement.getAsJsonObject().getAsJsonArray("@items");
                for (JsonElement item : itemsArray) {
                    boletos.add(context.deserialize(item, BoletoDTO.class));
                }
            } else if (boletosElement.isJsonArray()) {
                for (JsonElement item : boletosElement.getAsJsonArray()) {
                    boletos.add(context.deserialize(item, BoletoDTO.class));
                }
            }
        }
        contrato.setBoletos(boletos);

        return contrato;
    }
}
