package com.inventario.sihcp.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RelatorioFiltroEngine - Filtragem de Relatórios")
class RelatorioFiltroEngineTest {

    private List<Map<String, Object>> dadosExemplo() {
        return List.of(
                Map.of("Status Coleta", "Encontrado", "Valor", 1500.0, "Sala", "101", "Estado", "Bom"),
                Map.of("Status Coleta", "Não Encontrado", "Valor", 300.0, "Sala", "102", "Estado", "Ruim"),
                Map.of("Status Coleta", "", "Valor", 0.0, "Sala", "101", "Estado", "Regular")
        );
    }

    @Test
    @DisplayName("Aplica filtro de situação mesmo sem filtros avançados ativos")
    void deveFiltrarSituacaoSemFiltrosAvancados() {
        var criteria = new RelatorioFiltroEngine.FiltroCriteria(
                "Encontrado", false, null, null, null, null, false);

        var resultado = RelatorioFiltroEngine.aplicarFiltros(dadosExemplo(), criteria);

        assertEquals(1, resultado.size());
        assertEquals("Encontrado", resultado.get(0).get("Status Coleta"));
    }

    @Test
    @DisplayName("Filtra corretamente itens sem status quando situação é Não Coletado")
    void deveTratarStatusVazioComoNaoColetado() {
        var criteria = new RelatorioFiltroEngine.FiltroCriteria(
                "Não Coletado", false, null, null, null, null, false);

        var resultado = RelatorioFiltroEngine.aplicarFiltros(dadosExemplo(), criteria);

        assertEquals(1, resultado.size());
        assertEquals(0.0, resultado.get(0).get("Valor"));
    }

    @Test
    @DisplayName("Aplica filtros avançados combinados (sala, valor mínimo, estado, excluir sem valor)")
    void deveAplicarFiltrosAvancadosCombinados() {
        var criteria = new RelatorioFiltroEngine.FiltroCriteria(
                "Todos", true, 500.0, 2000.0, "101 - Laboratório (2 itens)", "Bom", true);

        var resultado = RelatorioFiltroEngine.aplicarFiltros(dadosExemplo(), criteria);

        assertEquals(1, resultado.size());
        assertEquals(1500.0, resultado.get(0).get("Valor"));
    }

    @Test
    @DisplayName("Extrai número da sala corretamente de rótulos formatados do combo")
    void deveExtrairNumeroSalaDoCombo() {
        assertEquals("101", RelatorioFiltroEngine.extrairNumeroSalaDoCombo("101 - Lab Info (12 itens)"));
        assertEquals("SALA 05", RelatorioFiltroEngine.extrairNumeroSalaDoCombo("SALA 05 (3 itens)"));
    }
}
