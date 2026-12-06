package com.inventario.sihcp.offline;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DataSynchronizer - Parse JSON com Jackson")
class DataSynchronizerJsonTest {

    @Test
    @DisplayName("Preserva vírgulas, dois-pontos e aspas escapadas em valores de texto")
    void deveFazerParseCorretoDeStringsComVirgulasEDoisPontos() {
        String json = """
                {
                  "descricao": "Mesa, 2 gavetas, madeira: cor \\"mogno\\"",
                  "data_coleta": "2026-12-05T10:30:00",
                  "quantidade": 3,
                  "valor": 1250.75,
                  "ativo": true,
                  "observacao": null
                }
                """;

        Map<String, Object> result = DataSynchronizer.parseJsonToMap(json);

        assertEquals("Mesa, 2 gavetas, madeira: cor \"mogno\"", result.get("descricao"));
        assertEquals("2026-12-05T10:30:00", result.get("data_coleta"));
        assertEquals(3, result.get("quantidade"));
        assertEquals(1250.75, result.get("valor"));
        assertEquals(true, result.get("ativo"));
        assertTrue(result.containsKey("observacao"));
        assertNull(result.get("observacao"));
    }

    @Test
    @DisplayName("Retorna mapa vazio para JSON nulo, vazio ou malformado")
    void deveRetornarMapaVazioParaEntradasInvalidas() {
        assertTrue(DataSynchronizer.parseJsonToMap(null).isEmpty());
        assertTrue(DataSynchronizer.parseJsonToMap("   ").isEmpty());
        assertTrue(DataSynchronizer.parseJsonToMap("{}").isEmpty());
        assertTrue(DataSynchronizer.parseJsonToMap("{invalido").isEmpty());
    }
}
