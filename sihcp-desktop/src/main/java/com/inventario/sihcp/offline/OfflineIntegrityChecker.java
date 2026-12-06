package com.inventario.sihcp.offline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Verificador de integridade referencial dos dados armazenados no SQLite offline.
 * Extraído de {@link DataSynchronizer} para isolar diagnósticos e permitir testes em memória.
 */
public final class OfflineIntegrityChecker {

    private static final Logger logger = LoggerFactory.getLogger(OfflineIntegrityChecker.class);

    private OfflineIntegrityChecker() {}

    /**
     * Verifica a integridade usando a conexão padrão do {@link SQLiteConnection}.
     */
    public static IntegrityReport verificarIntegridadeDados() throws SQLException {
        try (Connection conn = SQLiteConnection.getInstance().getConnection()) {
            return verificarIntegridadeDados(conn);
        }
    }

    /**
     * Verifica a integridade referencial das tabelas {@code local_*} na conexão informada.
     */
    public static IntegrityReport verificarIntegridadeDados(Connection conn) throws SQLException {
        IntegrityReport report = new IntegrityReport();

        report.campusCount = contarRegistros(conn, "local_campus");
        report.setoresCount = contarRegistros(conn, "local_setor");
        report.salasCount = contarRegistros(conn, "local_sala");
        report.usuariosCount = contarRegistros(conn, "local_usuario");
        report.patrimoniosCount = contarRegistros(conn, "local_patrimonio");
        report.inventariosCount = contarRegistros(conn, "local_inventario");
        report.coletasCount = contarRegistros(conn, "local_coleta");

        report.setoresOrfaos = executarContagem(conn, """
                SELECT COUNT(*) FROM local_setor s
                LEFT JOIN local_campus c ON s.id_campus = c.remote_id
                WHERE c.remote_id IS NULL AND s.id_campus IS NOT NULL
                """);
        report.salasOrfaos = executarContagem(conn, """
                SELECT COUNT(*) FROM local_sala s
                LEFT JOIN local_setor st ON s.id_setor = st.remote_id
                WHERE st.remote_id IS NULL AND s.id_setor IS NOT NULL
                """);
        report.usuariosOrfaos = executarContagem(conn, """
                SELECT COUNT(*) FROM local_usuario u
                LEFT JOIN local_setor s ON u.id_setor = s.remote_id
                WHERE s.remote_id IS NULL AND u.id_setor IS NOT NULL
                """);
        report.patrimoniosOrfaos = executarContagem(conn, """
                SELECT COUNT(*) FROM local_patrimonio p
                LEFT JOIN local_sala s ON p.id_sala = s.remote_id
                WHERE s.remote_id IS NULL AND p.id_sala IS NOT NULL
                """);
        report.coletasOrfaos = executarContagem(conn, """
                SELECT COUNT(*) FROM local_coleta c
                LEFT JOIN local_patrimonio p ON c.id_patrimonio = p.remote_id
                LEFT JOIN local_inventario i ON c.id_inventario = i.remote_id
                LEFT JOIN local_usuario u ON c.id_usuario = u.remote_id
                WHERE (p.remote_id IS NULL AND c.id_patrimonio IS NOT NULL)
                   OR (i.remote_id IS NULL AND c.id_inventario IS NOT NULL)
                   OR (u.remote_id IS NULL AND c.id_usuario IS NOT NULL)
                """);

        report.calculateIntegrityScore();
        logger.info("Verificação de integridade concluída. Score: {}%", String.format("%.2f", report.integrityScore));
        return report;
    }

    private static int contarRegistros(Connection conn, String tableName) throws SQLException {
        return executarContagem(conn, "SELECT COUNT(*) FROM " + tableName);
    }

    private static int executarContagem(Connection conn, String sql) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    /**
     * Relatório de integridade referencial dos dados locais.
     */
    public static class IntegrityReport {
        public int campusCount = 0;
        public int setoresCount = 0;
        public int salasCount = 0;
        public int usuariosCount = 0;
        public int patrimoniosCount = 0;
        public int inventariosCount = 0;
        public int coletasCount = 0;

        public int setoresOrfaos = 0;
        public int salasOrfaos = 0;
        public int usuariosOrfaos = 0;
        public int patrimoniosOrfaos = 0;
        public int coletasOrfaos = 0;

        public double integrityScore = 0.0;

        public void calculateIntegrityScore() {
            int totalRecords = campusCount + setoresCount + salasCount + usuariosCount
                    + patrimoniosCount + inventariosCount + coletasCount;
            int totalOrphans = setoresOrfaos + salasOrfaos + usuariosOrfaos + patrimoniosOrfaos + coletasOrfaos;

            if (totalRecords == 0) {
                integrityScore = 0.0;
            } else {
                double dataScore = (campusCount > 0 && setoresCount > 0 && salasCount > 0 && usuariosCount > 0)
                        ? 50.0
                        : 0.0;
                double referentialScore = ((double) (totalRecords - totalOrphans) / totalRecords) * 50.0;
                integrityScore = dataScore + referentialScore;
            }
        }

        @Override
        public String toString() {
            return String.format(
                    "Relatório de Integridade:\n"
                            + "- Campus: %d\n"
                            + "- Setores: %d (%d órfãos)\n"
                            + "- Salas: %d (%d órfãs)\n"
                            + "- Usuários: %d (%d órfãos)\n"
                            + "- Patrimônios: %d (%d órfãos)\n"
                            + "- Inventários: %d\n"
                            + "- Coletas: %d (%d órfãs)\n"
                            + "- Score de Integridade: %.2f%%",
                    campusCount, setoresCount, setoresOrfaos, salasCount, salasOrfaos,
                    usuariosCount, usuariosOrfaos, patrimoniosCount, patrimoniosOrfaos,
                    inventariosCount, coletasCount, coletasOrfaos, integrityScore);
        }
    }
}
