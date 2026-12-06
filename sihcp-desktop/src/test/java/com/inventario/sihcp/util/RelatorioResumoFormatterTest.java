package com.inventario.sihcp.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RelatorioResumoFormatter - Formatação do Resumo Executivo")
class RelatorioResumoFormatterTest {

    @Test
    @DisplayName("Classifica como EXCELENTE quando taxa de coleta >= 90%")
    void deveFormatarResumoExcelente() {
        List<Map<String, Object>> dados = List.of(
                Map.of("status_coleta", "COLETADO", "sem_etiqueta", false),
                Map.of("status_coleta", "COLETADO", "sem_etiqueta", false)
        );

        String resumo = RelatorioResumoFormatter.formatarResumo(
                dados, "Relatório Geral", "DTI", "Maria", "Todos");

        assertTrue(resumo.contains("STATUS GERAL: EXCELENTE"));
        assertTrue(resumo.contains("Excelente trabalho!"));
        assertTrue(resumo.contains("Setor: DTI"));
    }

    @Test
    @DisplayName("Sinaliza risco ALTO e recomendações quando taxa de não encontrados > 10%")
    void deveSinalizarRiscoAltoERecomendacoes() {
        List<Map<String, Object>> dados = List.of(
                Map.of("status_coleta", "NAO_ENCONTRADO", "sem_etiqueta", true),
                Map.of("status_coleta", "DANIFICADO", "sem_etiqueta", false)
        );

        String resumo = RelatorioResumoFormatter.formatarResumo(
                dados, "Divergências", "Todos", "Todos", "Todos");

        assertTrue(resumo.contains("STATUS GERAL: CRÍTICO"));
        assertTrue(resumo.contains("ALTO: Taxa de itens não encontrados acima de 10%"));
        assertTrue(resumo.contains("MANUTENÇÃO: 1 itens necessitam reparo"));
        assertTrue(resumo.contains("Providenciar etiquetagem"));
    }
}
