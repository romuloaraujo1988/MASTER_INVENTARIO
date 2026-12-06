package com.inventario.sihcp.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ImportacaoPatrimonioNormalizer - Normalização de Campos")
class ImportacaoPatrimonioNormalizerTest {

    @Test
    @DisplayName("Normaliza cabeçalhos removendo acentos, pontuação e espaços extras")
    void deveNormalizarCabecalhos() {
        assertEquals("NUMERO DO PATRIMONIO", ImportacaoPatrimonioNormalizer.normalizarCabecalho("  Número do Patrimônio:  "));
        assertEquals("ESTADO DE CONSERVACAO", ImportacaoPatrimonioNormalizer.normalizarCabecalho("Estado_de_Conservação"));
        assertEquals("", ImportacaoPatrimonioNormalizer.normalizarCabecalho(null));
    }

    @Test
    @DisplayName("Extrai responsável e setor do formato Carga Atual")
    void deveExtrairResponsavelESetor() {
        String carga = "Maria da Silva (DTI - Campus Cuiabá)";
        assertEquals("Maria da Silva", ImportacaoPatrimonioNormalizer.extrairNomeResponsavel(carga));
        assertEquals("DTI - Campus Cuiabá", ImportacaoPatrimonioNormalizer.extrairSetorDaCargaAtual(carga));
        assertEquals("", ImportacaoPatrimonioNormalizer.extrairNomeResponsavel("-"));
        assertEquals("", ImportacaoPatrimonioNormalizer.extrairSetorDaCargaAtual("Sem Setor"));
    }

    @Test
    @DisplayName("Converte valores monetários BR, US e com símbolo R$")
    void deveConverterValoresMonetarios() {
        assertEquals(new BigDecimal("1250.50"), ImportacaoPatrimonioNormalizer.parseValorMonetario("R$ 1.250,50"));
        assertEquals(new BigDecimal("99.90"), ImportacaoPatrimonioNormalizer.parseValorMonetario("99,90"));
        assertEquals(new BigDecimal("1250.50"), ImportacaoPatrimonioNormalizer.parseValorMonetario("1,250.50"));
        assertEquals(BigDecimal.ZERO, ImportacaoPatrimonioNormalizer.parseValorMonetario("-"));
        assertEquals(BigDecimal.ZERO, ImportacaoPatrimonioNormalizer.parseValorMonetario("inválido"));
    }

    @Test
    @DisplayName("Normaliza estados de conservação incluindo IRRECUPERÁVEL composto")
    void deveNormalizarEstadosDeConservacao() {
        List<String> avisos = new ArrayList<>();
        assertEquals("BOM", ImportacaoPatrimonioNormalizer.normalizarEstadoConservacao("Ótimo", avisos::add));
        assertEquals("OCIOSO", ImportacaoPatrimonioNormalizer.normalizarEstadoConservacao("Sem Uso", avisos::add));
        assertEquals("ANTIECONÔMICO", ImportacaoPatrimonioNormalizer.normalizarEstadoConservacao("Antieconomico", avisos::add));
        assertEquals("RECUPERÁVEL", ImportacaoPatrimonioNormalizer.normalizarEstadoConservacao("Regular", avisos::add));
        assertEquals("IRRECUPERÁVEL", ImportacaoPatrimonioNormalizer.normalizarEstadoConservacao("Bem Irrecuperável", avisos::add));
        assertTrue(avisos.isEmpty());

        assertEquals("BOM", ImportacaoPatrimonioNormalizer.normalizarEstadoConservacao("Desconhecido XYZ", avisos::add));
        assertEquals(1, avisos.size());
    }
}
