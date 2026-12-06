package com.inventario.sihcp.service;

import com.inventario.sihcp.util.ConnectionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Serviço de diagnóstico pós-importação de patrimônios.
 * Centraliza consultas de verificação de pendências (sem responsável, sem sala, sem estado),
 * evitando acesso JDBC direto na camada de View.
 */
public final class ImportacaoAjusteService {

    private static final Logger logger = LoggerFactory.getLogger(ImportacaoAjusteService.class);

    private ImportacaoAjusteService() {}

    /**
     * Gera resumo textual das pendências de cadastro encontradas na tabela de patrimônio.
     */
    public static String gerarRelatorioAjustes() {
        StringBuilder relatorio = new StringBuilder();
        Connection conn = null;
        try {
            conn = ConnectionManager.getConnection();
            int semResponsavel = countQuery(conn, "SELECT COUNT(*) FROM TABELA_PATRIMONIO WHERE ID_RESPONSAVEL IS NULL");
            int semSala = countQuery(conn, "SELECT COUNT(*) FROM TABELA_PATRIMONIO WHERE ID_SALA IS NULL");
            int semEstado = countQuery(conn,
                    "SELECT COUNT(*) FROM TABELA_PATRIMONIO WHERE ESTADO_CONSERVACAO IS NULL OR ESTADO_CONSERVACAO = ''");

            if (semResponsavel > 0 || semSala > 0 || semEstado > 0) {
                relatorio.append("Patrimônios que precisam de ajustes:\n");
                if (semResponsavel > 0) {
                    relatorio.append(String.format("• %d sem responsável\n", semResponsavel));
                }
                if (semSala > 0) {
                    relatorio.append(String.format("• %d sem sala\n", semSala));
                }
                if (semEstado > 0) {
                    relatorio.append(String.format("• %d sem estado de conservação\n", semEstado));
                }
            }
        } catch (Exception e) {
            logger.error("Erro ao gerar relatório de ajustes pós-importação: {}", e.getMessage(), e);
        } finally {
            ConnectionManager.closeConnection(conn);
        }
        return relatorio.toString();
    }

    /**
     * Lista os primeiros 20 patrimônios pendentes em cada categoria de ajuste.
     */
    public static String gerarListaPatrimoniosParaAjuste() {
        StringBuilder lista = new StringBuilder();
        Connection conn = null;
        try {
            conn = ConnectionManager.getConnection();
            appendLista(conn, lista,
                    "\nPATRIMÔNIOS SEM RESPONSÁVEL (primeiros 20):\n",
                    "SELECT numero, descricao FROM TABELA_PATRIMONIO WHERE id_responsavel IS NULL LIMIT 20",
                    "  ✓ Nenhum patrimônio sem responsável\n");
            appendLista(conn, lista,
                    "\nPATRIMÔNIOS SEM SALA (primeiros 20):\n",
                    "SELECT numero, descricao FROM TABELA_PATRIMONIO WHERE id_sala IS NULL LIMIT 20",
                    "  ✓ Nenhum patrimônio sem sala\n");
            appendLista(conn, lista,
                    "\nPATRIMÔNIOS SEM ESTADO DE CONSERVAÇÃO (primeiros 20):\n",
                    "SELECT numero, descricao FROM TABELA_PATRIMONIO WHERE estado_conservacao IS NULL OR estado_conservacao = '' LIMIT 20",
                    "  ✓ Nenhum patrimônio sem estado de conservação\n");
        } catch (Exception e) {
            logger.error("Erro ao gerar lista de patrimônios para ajuste: {}", e.getMessage(), e);
            lista.append("\nErro ao gerar lista detalhada: ").append(e.getMessage()).append("\n");
        } finally {
            ConnectionManager.closeConnection(conn);
        }
        return lista.toString();
    }

    private static int countQuery(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void appendLista(Connection conn, StringBuilder sb, String header, String sql, String emptyMsg)
            throws SQLException {
        sb.append(header);
        int count = 0;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                count++;
                sb.append(String.format("  %d. %s - %s\n",
                        count, rs.getString("numero"), rs.getString("descricao")));
            }
        }
        if (count == 0) {
            sb.append(emptyMsg);
        }
    }
}
