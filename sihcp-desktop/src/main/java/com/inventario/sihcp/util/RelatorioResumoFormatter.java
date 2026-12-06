package com.inventario.sihcp.util;

import java.util.List;
import java.util.Map;

/**
 * Formatador puro do texto de resumo executivo/estatístico dos relatórios.
 * Extraído de {@code RelatorioFrame} para isolar cálculo e formatação da camada Swing.
 */
public final class RelatorioResumoFormatter {

    private RelatorioResumoFormatter() {}

    public static String formatarResumo(
            List<Map<String, Object>> dados,
            Object tipoRelatorio,
            Object setor,
            Object responsavel,
            Object situacao) {

        int totalItens = dados.size();
        int itensColetados = 0;
        int itensNaoEncontrados = 0;
        int itensDanificados = 0;
        int itensSemEtiqueta = 0;

        for (Map<String, Object> item : dados) {
            String status = (String) item.get("status_coleta");
            Boolean semEtiqueta = (Boolean) item.get("sem_etiqueta");

            if (Boolean.TRUE.equals(semEtiqueta)) {
                itensSemEtiqueta++;
            }

            if (status != null) {
                switch (status) {
                    case "COLETADO" -> itensColetados++;
                    case "NAO_ENCONTRADO" -> itensNaoEncontrados++;
                    case "DANIFICADO" -> itensDanificados++;
                    default -> { /* Status não contabilizado */ }
                }
            }
        }

        double percentualColetado = totalItens > 0 ? (itensColetados * 100.0) / totalItens : 0;
        double percentualNaoEncontrado = totalItens > 0 ? (itensNaoEncontrados * 100.0) / totalItens : 0;
        double percentualDanificado = totalItens > 0 ? (itensDanificados * 100.0) / totalItens : 0;

        String statusGeral;
        String emoji;
        if (percentualColetado >= 90) {
            statusGeral = "EXCELENTE";
            emoji = "🟢";
        } else if (percentualColetado >= 75) {
            statusGeral = "BOM";
            emoji = "🟡";
        } else if (percentualColetado >= 50) {
            statusGeral = "REGULAR";
            emoji = "🟠";
        } else {
            statusGeral = "CRÍTICO";
            emoji = "🔴";
        }

        StringBuilder resumo = new StringBuilder();
        resumo.append("📊 RESUMO EXECUTIVO - INVENTÁRIO DE PATRIMÔNIO\n");
        resumo.append("==============================================\n\n");
        resumo.append(String.format("%s STATUS GERAL: %s (%.1f%% coletado)\n\n", emoji, statusGeral, percentualColetado));

        resumo.append("📈 INDICADORES PRINCIPAIS\n");
        resumo.append("-------------------------\n");
        resumo.append(String.format("• Total de Patrimônios: %,d itens\n", totalItens));
        resumo.append(String.format("• Taxa de Coleta: %.1f%% (%,d itens)\n", percentualColetado, itensColetados));
        resumo.append(String.format("• Itens Não Localizados: %.1f%% (%,d itens)\n", percentualNaoEncontrado, itensNaoEncontrados));
        resumo.append(String.format("• Itens Danificados: %.1f%% (%,d itens)\n", percentualDanificado, itensDanificados));
        resumo.append(String.format("• Itens Sem Etiqueta: %,d itens\n\n", itensSemEtiqueta));

        resumo.append("⚠️ ANÁLISE DE RISCOS\n");
        resumo.append("--------------------\n");
        if (percentualNaoEncontrado > 10) {
            resumo.append("🔴 ALTO: Taxa de itens não encontrados acima de 10%\n");
        } else if (percentualNaoEncontrado > 5) {
            resumo.append("🟡 MÉDIO: Taxa de itens não encontrados entre 5-10%\n");
        } else {
            resumo.append("🟢 BAIXO: Taxa de itens não encontrados controlada\n");
        }
        if (itensSemEtiqueta > totalItens * 0.05) {
            resumo.append("🔴 ATENÇÃO: Muitos itens sem etiqueta de patrimônio\n");
        }
        if (itensDanificados > 0) {
            resumo.append(String.format("⚠️ MANUTENÇÃO: %d itens necessitam reparo\n", itensDanificados));
        }
        resumo.append("\n");

        resumo.append("📋 INFORMAÇÕES DO RELATÓRIO\n");
        resumo.append("---------------------------\n");
        resumo.append("Data de Geração: ").append(DateFormatUtils.formatDateTimeFull(DateFormatUtils.nowAsDate())).append("\n");
        resumo.append("Tipo de Relatório: ").append(tipoRelatorio).append("\n");
        resumo.append("Filtros Aplicados:\n");
        resumo.append("  • Setor: ").append(setor).append("\n");
        resumo.append("  • Responsável: ").append(responsavel).append("\n");
        resumo.append("  • Situação: ").append(situacao).append("\n\n");

        resumo.append("💡 RECOMENDAÇÕES\n");
        resumo.append("----------------\n");
        if (percentualColetado < 75) {
            resumo.append("• Intensificar esforços de localização de patrimônios\n");
        }
        if (itensNaoEncontrados > 0) {
            resumo.append("• Investigar causas dos itens não localizados\n");
        }
        if (itensDanificados > 0) {
            resumo.append("• Programar manutenção para itens danificados\n");
        }
        if (itensSemEtiqueta > 0) {
            resumo.append("• Providenciar etiquetagem dos itens sem identificação\n");
        }
        if (percentualColetado >= 90) {
            resumo.append("• Excelente trabalho! Manter padrão de qualidade\n");
        }

        return resumo.toString();
    }
}
