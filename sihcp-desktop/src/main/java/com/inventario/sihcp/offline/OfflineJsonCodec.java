package com.inventario.sihcp.offline;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Codec JSON unificado (baseado em Jackson) para a fila de sincronização offline.
 * Garante serialização/desserialização válidas (round-trip) entre {@link OfflineDAO}
 * e {@link DataSynchronizer}, preservando quebras de linha, vírgulas, barras invertidas,
 * datas/timestamps e tipos numéricos.
 */
public final class OfflineJsonCodec {

    private static final Logger logger = LoggerFactory.getLogger(OfflineJsonCodec.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE_REF = new TypeReference<>() {};

    private OfflineJsonCodec() {}

    /**
     * Serializa um mapa de dados para JSON válido.
     */
    public static String toJson(Map<String, Object> map) {
        if (map == null || map.isEmpty()) {
            return "{}";
        }
        try {
            return MAPPER.writeValueAsString(map);
        } catch (Exception e) {
            logger.warn("Erro ao serializar mapa para JSON: {}", e.getMessage(), e);
            return "{}";
        }
    }

    /**
     * Desserializa um JSON de objeto para {@code Map<String, Object>}.
     */
    public static Map<String, Object> fromJson(String json) {
        if (json == null || json.trim().isEmpty() || "{}".equals(json.trim())) {
            return new HashMap<>();
        }
        try {
            Map<String, Object> parsed = MAPPER.readValue(json, MAP_TYPE_REF);
            return parsed != null ? parsed : new HashMap<>();
        } catch (Exception e) {
            logger.warn("Erro ao fazer parse do JSON: {}", json, e);
            return new HashMap<>();
        }
    }
}
