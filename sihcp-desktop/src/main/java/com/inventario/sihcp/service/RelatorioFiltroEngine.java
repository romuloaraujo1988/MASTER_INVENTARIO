package com.inventario.sihcp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Motor puro de filtragem de registros de relatórios (situação, faixa de valor,
 * sala, estado de conservação e exclusão de itens sem valor).
 * Extraído de {@code RelatorioFrame} para isolar regras de negócio da camada Swing.
 */
public final class RelatorioFiltroEngine {

    private static final Logger logger = LoggerFactory.getLogger(RelatorioFiltroEngine.class);
    private static final double DEFAULT_MAX_VALUE = 999999999.0;

    private RelatorioFiltroEngine() {}

    /**
     * Critérios de filtragem extraídos dos controles da tela de relatório.
     */
    public record FiltroCriteria(
            String situacao,
            boolean filtrosAvancadosAtivos,
            Double valorMinimo,
            Double valorMaximo,
            String salaSelecionada,
            String estadoConservacao,
            boolean excluirSemValor
    ) {}

    /**
     * Aplica o filtro de situação (sempre ativo quando diferente de "Todos") e,
     * se habilitados, os filtros avançados sobre a lista de dados.
     */
    public static List<Map<String, Object>> aplicarFiltros(
            List<Map<String, Object>> dados,
            FiltroCriteria criteria) {
        if (dados == null || dados.isEmpty() || criteria == null) {
            return dados;
        }

        List<Map<String, Object>> filtrados = new ArrayList<>(dados);

        // 1. Situação é aplicada sempre que diferente de "Todos"
        if (criteria.situacao() != null && !"Todos".equals(criteria.situacao())) {
            String filtroSituacao = criteria.situacao().toLowerCase();
            filtrados = filtrados.stream()
                    .filter(item -> matchesSituacao(item, filtroSituacao))
                    .collect(Collectors.toList());
        }

        if (!criteria.filtrosAvancadosAtivos()) {
            return filtrados;
        }

        try {
            // 2. Valor mínimo
            if (criteria.valorMinimo() != null && criteria.valorMinimo() > 0) {
                double minValue = criteria.valorMinimo();
                filtrados = filtrados.stream()
                        .filter(item -> parseDoubleSafe(obterValorItem(item))
                                .map(v -> v >= minValue).orElse(false))
                        .collect(Collectors.toList());
            }

            // 3. Valor máximo
            if (criteria.valorMaximo() != null && criteria.valorMaximo() < DEFAULT_MAX_VALUE) {
                double maxValue = criteria.valorMaximo();
                filtrados = filtrados.stream()
                        .filter(item -> parseDoubleSafe(obterValorItem(item))
                                .map(v -> v <= maxValue).orElse(false))
                        .collect(Collectors.toList());
            }

            // 4. Sala
            String salaSel = criteria.salaSelecionada();
            if (salaSel != null && !"Todas as Salas".equals(salaSel) && !salaSel.isEmpty()) {
                String numeroSala = extrairNumeroSalaDoCombo(salaSel);
                String filtroNorm = numeroSala.toLowerCase().replaceAll("\\s+", " ").trim();
                String filtroOrig = numeroSala.toLowerCase().trim();
                filtrados = filtrados.stream()
                        .filter(item -> matchesSala(item, filtroNorm, filtroOrig))
                        .collect(Collectors.toList());
            }

            // 5. Estado de conservação
            String estadoSel = criteria.estadoConservacao();
            if (estadoSel != null && !"Todos".equals(estadoSel)) {
                String filtroEstado = estadoSel.toLowerCase();
                filtrados = filtrados.stream()
                        .filter(item -> matchesEstado(item, filtroEstado))
                        .collect(Collectors.toList());
            }

            // 6. Excluir sem valor
            if (criteria.excluirSemValor()) {
                filtrados = filtrados.stream()
                        .filter(item -> parseDoubleSafe(obterValorItem(item))
                                .map(v -> v > 0).orElse(false))
                        .collect(Collectors.toList());
            }
        } catch (Exception e) {
            logger.error("Erro ao aplicar filtros avançados: {}", e.getMessage(), e);
            return dados;
        }

        return filtrados;
    }

    /**
     * Extrai o número da sala de itens formatados como
     * {@code "NUMERO_SALA - DESCRICAO (X itens)"} ou {@code "NUMERO_SALA (X itens)"}.
     */
    public static String extrairNumeroSalaDoCombo(String salaSelecionada) {
        String numeroSala = salaSelecionada;
        if (numeroSala.contains(" (") && numeroSala.endsWith(" itens)")) {
            numeroSala = numeroSala.substring(0, numeroSala.lastIndexOf(" (")).trim();
        }
        if (numeroSala.contains(" - ")) {
            numeroSala = numeroSala.substring(0, numeroSala.indexOf(" - ")).trim();
        }
        return numeroSala;
    }

    /**
     * Obtém o valor monetário de um item tentando as chaves usuais retornadas pelos DAOs.
     */
    public static Object obterValorItem(Map<String, Object> item) {
        Object valorObj = item.get("Valor Aquisição");
        if (valorObj == null) valorObj = item.get("Valor");
        if (valorObj == null) valorObj = item.get("valor");
        if (valorObj == null) valorObj = item.get("VALOR");
        return valorObj;
    }

    private static boolean matchesSituacao(Map<String, Object> item, String filtroSituacao) {
        Object statusObj = item.get("Status Coleta");
        if (statusObj == null) statusObj = item.get("Situação");
        if (statusObj == null) statusObj = item.get("situacao");
        if (statusObj == null) statusObj = item.get("status");
        if (statusObj == null) statusObj = item.get("Estado");

        if (statusObj == null || statusObj.toString().isEmpty()) {
            return filtroSituacao.contains("não coletado") || filtroSituacao.contains("nao coletado");
        }

        String statusStr = statusObj.toString().toLowerCase();
        if (filtroSituacao.contains("não encontrado") || filtroSituacao.contains("nao encontrado")) {
            return statusStr.contains("não encontrado")
                    || statusStr.contains("nao encontrado")
                    || statusStr.contains("nao_encontrado");
        }
        if (filtroSituacao.contains("não coletado") || filtroSituacao.contains("nao coletado")) {
            return statusStr.contains("não coletado")
                    || statusStr.contains("nao coletado")
                    || statusStr.isEmpty();
        }
        if (filtroSituacao.contains("encontrado")) {
            return statusStr.equals("encontrado")
                    || statusStr.equals("coletado")
                    || (statusStr.contains("encontrado") && !statusStr.contains("não"));
        }
        return statusStr.contains(filtroSituacao);
    }

    private static boolean matchesSala(Map<String, Object> item, String filtroNorm, String filtroOrig) {
        Object salaObj = item.get("Sala");
        if (salaObj == null) salaObj = item.get("sala");
        if (salaObj == null) salaObj = item.get("Localização Encontrada");
        if (salaObj == null) salaObj = item.get("Localização Cadastrada");

        if (salaObj == null) {
            return false;
        }
        String raw = salaObj.toString();
        if (raw.isEmpty() || "Não informado".equalsIgnoreCase(raw) || "N/A".equalsIgnoreCase(raw)) {
            return false;
        }

        String salaOriginal = raw.toLowerCase().trim();
        String salaNorm = salaOriginal.replaceAll("\\s+", " ");
        return salaNorm.equals(filtroNorm)
                || salaNorm.contains(filtroNorm)
                || filtroNorm.contains(salaNorm)
                || salaOriginal.equals(filtroOrig)
                || salaOriginal.contains(filtroOrig)
                || filtroOrig.contains(salaOriginal);
    }

    private static boolean matchesEstado(Map<String, Object> item, String filtroEstado) {
        Object estadoObj = item.get("Estado Encontrado");
        if (estadoObj == null) estadoObj = item.get("Estado");
        if (estadoObj == null) estadoObj = item.get("estado_conservacao");
        if (estadoObj == null) estadoObj = item.get("estado");
        return estadoObj != null && !estadoObj.toString().isEmpty()
                && estadoObj.toString().toLowerCase().contains(filtroEstado);
    }

    private static java.util.Optional<Double> parseDoubleSafe(Object value) {
        if (value == null) {
            return java.util.Optional.empty();
        }
        try {
            return java.util.Optional.of(Double.parseDouble(value.toString()));
        } catch (NumberFormatException e) {
            return java.util.Optional.empty();
        }
    }
}
