package com.inventario.sihcp.util;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Utilitário compartilhado de normalização e parsing de campos de patrimônio
 * durante importações (CSV e Excel). Fonte única de verdade para evitar divergências
 * entre {@link ImportacaoCSV} e {@link ImportacaoExcel}.
 */
public final class ImportacaoPatrimonioNormalizer {

    private ImportacaoPatrimonioNormalizer() {}

    public static String normalizarCabecalho(String s) {
        if (s == null) {
            return "";
        }
        String semAcento = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        semAcento = semAcento.replaceAll("[^A-Za-z0-9 ]", " ");
        return semAcento.replaceAll("\\s+", " ").trim().toUpperCase(Locale.ROOT);
    }

    public static String truncar(String valor, int maxLen) {
        if (valor == null) {
            return "";
        }
        return valor.length() > maxLen ? valor.substring(0, maxLen) : valor;
    }

    /**
     * Extrai nome do responsável do formato "Nome do Responsável(SIGLA SETOR)".
     */
    public static String extrairNomeResponsavel(String cargaAtual) {
        if (cargaAtual == null || cargaAtual.trim().isEmpty() || "-".equals(cargaAtual.trim())) {
            return "";
        }
        int indiceParen = cargaAtual.indexOf('(');
        if (indiceParen > 0) {
            return cargaAtual.substring(0, indiceParen).trim();
        }
        return cargaAtual.trim();
    }

    /**
     * Extrai sigla/nome do setor entre parênteses do formato "Nome(SIGLA SETOR)".
     */
    public static String extrairSetorDaCargaAtual(String cargaAtual) {
        if (cargaAtual == null || !cargaAtual.contains("(") || !cargaAtual.contains(")")) {
            return "";
        }
        int start = cargaAtual.lastIndexOf('(') + 1;
        int end = cargaAtual.lastIndexOf(')');
        if (start > 0 && start < end) {
            return cargaAtual.substring(start, end).trim();
        }
        return "";
    }

    /**
     * Extrai o primeiro token puramente numérico do nome da sala, ou retorna o nome completo.
     */
    public static String extrairNumeroSala(String nomeSala) {
        if (nomeSala == null) {
            return "";
        }
        for (String parte : nomeSala.split("\\s+")) {
            if (parte.matches("\\d+")) {
                return parte;
            }
        }
        return nomeSala;
    }

    /**
     * Converte string monetária (formatos BR "1.250,50", "R$ 1.250,50" ou US "1250.50") em {@link BigDecimal}.
     */
    public static BigDecimal parseValorMonetario(String valor) {
        if (valor == null || valor.trim().isEmpty() || "-".equals(valor.trim())) {
            return BigDecimal.ZERO;
        }
        try {
            String limpo = valor.trim().replace("R$", "").replaceAll("\\s+", "");
            if (limpo.contains(",") && limpo.contains(".")) {
                // Formato brasileiro com separador de milhar (ex: 1.250,50)
                if (limpo.lastIndexOf(',') > limpo.lastIndexOf('.')) {
                    limpo = limpo.replace(".", "").replace(",", ".");
                } else {
                    limpo = limpo.replace(",", "");
                }
            } else if (limpo.contains(",")) {
                limpo = limpo.replace(",", ".");
            }
            return new BigDecimal(limpo);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /**
     * Normaliza o estado de conservação para os valores padronizados do sistema:
     * {@code BOM}, {@code OCIOSO}, {@code ANTIECONÔMICO}, {@code RECUPERÁVEL}, {@code IRRECUPERÁVEL}.
     */
    public static String normalizarEstadoConservacao(String estadoOriginal, Consumer<String> onUnknownInfo) {
        if (estadoOriginal == null || estadoOriginal.trim().isEmpty() || "-".equals(estadoOriginal.trim())) {
            return "BOM";
        }

        String estado = Normalizer.normalize(estadoOriginal.trim().toUpperCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");

        return switch (estado) {
            case "BOM", "OTIMO", "EXCELENTE" -> "BOM";
            case "OCIOSO", "NAO UTILIZADO", "SEM USO" -> "OCIOSO";
            case "ANTIECONOMICO", "NAO ECONOMICO" -> "ANTIECONÔMICO";
            case "RECUPERAVEL", "PODE SER RECUPERADO", "CONSERTAVEL", "REGULAR" -> "RECUPERÁVEL";
            case "IRRECUPERAVEL", "NAO RECUPERAVEL", "INSERVIVEL", "RUIM", "PESSIMO", "SUCATA" -> "IRRECUPERÁVEL";
            default -> {
                if (estado.contains("BOM") || estado.contains("OTIMO")) {
                    yield "BOM";
                }
                if (estado.contains("OCIOSO")) {
                    yield "OCIOSO";
                }
                if (estado.contains("ANTIECONOMICO") || estado.contains("ECONOMICO")) {
                    yield "ANTIECONÔMICO";
                }
                if (estado.contains("IRRECUPERAVEL") || estado.contains("INSERVIVEL")
                        || estado.contains("RUIM") || estado.contains("PESSIMO") || estado.contains("SUCATA")) {
                    yield "IRRECUPERÁVEL";
                }
                if (estado.contains("RECUPERAVEL") || estado.contains("REGULAR") || estado.contains("CONSERT")) {
                    yield "RECUPERÁVEL";
                }
                if (onUnknownInfo != null) {
                    onUnknownInfo.accept("Estado não reconhecido: '" + estadoOriginal + "' - usando 'BOM' como padrão");
                }
                yield "BOM";
            }
        };
    }
}
