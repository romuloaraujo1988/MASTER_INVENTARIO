package com.inventario.sihcp.offline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Serviço de inspeção e diagnóstico do banco local SQLite (modo offline).
 * Centraliza contagens e validação de dados mínimos, evitando SQL direto na camada de View.
 */
public final class OfflineDatabaseInspector {

    private static final Logger logger = LoggerFactory.getLogger(OfflineDatabaseInspector.class);
    private static final String DEFAULT_DB_PATH = "data/inventario.db";

    private OfflineDatabaseInspector() {}

    /**
     * Resumo das tabelas principais no banco local SQLite.
     */
    public record LocalDatabaseSummary(
            boolean databaseExists,
            int inventarios,
            int usuarios,
            int patrimonios,
            int salas,
            int responsaveis,
            int compatInventarios,
            int compatSalas
    ) {
        public boolean hasMinimumOfflineData() {
            return databaseExists && inventarios > 0 && usuarios > 0 && salas > 0;
        }
    }

    /**
     * Verifica se o banco SQLite padrão possui os dados mínimos para operação offline
     * (inventário, usuários e salas).
     */
    public static boolean hasMinimumOfflineData() {
        return inspectDefaultDatabase().hasMinimumOfflineData();
    }

    /**
     * Inspeciona o banco SQLite padrão (data/inventario.db) com fallback entre tabelas
     * de compatibilidade e tabelas {@code local_*}.
     */
    public static LocalDatabaseSummary inspectDefaultDatabase() {
        return inspectDatabase(DEFAULT_DB_PATH);
    }

    /**
     * Inspeciona um banco SQLite no caminho informado com fallback entre tabelas
     * de compatibilidade e tabelas {@code local_*}.
     */
    public static LocalDatabaseSummary inspectDatabase(String dbPath) {
        File dbFile = new File(dbPath);
        if (!dbFile.exists()) {
            logger.warn("Banco SQLite não encontrado em {}", dbFile.getAbsolutePath());
            return new LocalDatabaseSummary(false, 0, 0, 0, 0, 0, -1, -1);
        }

        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath)) {
            int inventarios = countWithFallback(conn, "TABELA_INVENTARIO", "local_inventario");
            int usuarios = countWithFallback(conn, "USUARIO", "local_usuario");
            int patrimonios = countWithFallback(conn, "PATRIMONIO", "local_patrimonio");
            int salas = countWithFallback(conn, "SALA", "local_sala");
            int responsaveis = countWithFallback(conn, "RESPONSAVEL", "local_responsavel");
            int compatInventarios = countSafe(conn, "TABELA_INVENTARIO");
            int compatSalas = countSafe(conn, "SALA");

            logger.info("Diagnóstico SQLite: inventários={}, usuários={}, patrimônios={}, salas={}, responsáveis={}",
                    inventarios, usuarios, patrimonios, salas, responsaveis);

            return new LocalDatabaseSummary(
                    true, inventarios, usuarios, patrimonios, salas, responsaveis, compatInventarios, compatSalas);
        } catch (SQLException e) {
            logger.error("Erro ao inspecionar banco local SQLite: {}", e.getMessage(), e);
            return new LocalDatabaseSummary(true, 0, 0, 0, 0, 0, -1, -1);
        }
    }

    /**
     * Inspeciona as contagens das tabelas {@code local_*} e de compatibilidade usando a
     * conexão ativa do {@link SQLiteConnection}.
     */
    public static LocalDatabaseSummary inspectImportedData() throws SQLException {
        Connection conn = SQLiteConnection.getInstance().getConnection();
        int patrimonios = countSafe(conn, "local_patrimonio");
        int salas = countSafe(conn, "local_sala");
        int responsaveis = countSafe(conn, "local_responsavel");
        int inventarios = countSafe(conn, "local_inventario");
        int usuarios = countSafe(conn, "local_usuario");
        int compatInventarios = countSafe(conn, "TABELA_INVENTARIO");
        int compatSalas = countSafe(conn, "SALA");

        return new LocalDatabaseSummary(
                true, inventarios, usuarios, patrimonios, salas, responsaveis, compatInventarios, compatSalas);
    }

    private static int countWithFallback(Connection conn, String primaryTable, String fallbackTable) {
        int primary = countSafe(conn, primaryTable);
        if (primary >= 0) {
            return primary;
        }
        int fallback = countSafe(conn, fallbackTable);
        return Math.max(fallback, 0);
    }

    private static int countSafe(Connection conn, String tableName) {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + tableName)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            logger.debug("Tabela '{}' indisponível no SQLite: {}", tableName, e.getMessage());
            return -1;
        }
    }
}
