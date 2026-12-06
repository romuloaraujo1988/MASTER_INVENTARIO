package com.inventario.sihcp.offline;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OfflineJsonCodec - Round-trip JSON para fila de sincronização")
class OfflineJsonCodecTest {

    @Test
    @DisplayName("Garante round-trip válido com quebras de linha, barras invertidas, vírgulas e Timestamp")
    void deveFazerRoundTripCompletoComCaracteresEspeciais() {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("numero", "PAT-001");
        original.put("observacoes", "Linha 1,\nLinha 2: \"aspas\" e caminho C:\\dados\\foto.jpg");
        original.put("ativo", true);
        original.put("quantidade", 5);
        original.put("valor", 1999.95);
        original.put("data_coleta", Timestamp.valueOf("2026-12-05 14:30:00"));
        original.put("nulo", null);

        String json = OfflineJsonCodec.toJson(original);
        Map<String, Object> parsed = OfflineJsonCodec.fromJson(json);

        assertEquals("PAT-001", parsed.get("numero"));
        assertEquals("Linha 1,\nLinha 2: \"aspas\" e caminho C:\\dados\\foto.jpg", parsed.get("observacoes"));
        assertEquals(true, parsed.get("ativo"));
        assertEquals(5, parsed.get("quantidade"));
        assertEquals(1999.95, parsed.get("valor"));
        assertNotNull(parsed.get("data_coleta"));
        assertTrue(parsed.containsKey("nulo"));
        assertNull(parsed.get("nulo"));
    }

    @Test
    @DisplayName("Lida com entradas nulas, vazias e inválidas sem lançar exceção")
    void deveLidarComEntradasNulasEVazias() {
        assertEquals("{}", OfflineJsonCodec.toJson(null));
        assertEquals("{}", OfflineJsonCodec.toJson(Map.of()));
        assertTrue(OfflineJsonCodec.fromJson(null).isEmpty());
        assertTrue(OfflineJsonCodec.fromJson("").isEmpty());
        assertTrue(OfflineJsonCodec.fromJson("{}").isEmpty());
        assertTrue(OfflineJsonCodec.fromJson("{quebrado").isEmpty());
    }
}
