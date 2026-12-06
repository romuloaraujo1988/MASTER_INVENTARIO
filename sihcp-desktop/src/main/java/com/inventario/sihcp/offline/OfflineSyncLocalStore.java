package com.inventario.sihcp.offline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Map;

/**
 * Repositório de persistência local SQLite utilizado pelo {@link DataSynchronizer}.
 * Isola operações de limpeza, upsert local e marcação de sincronização, permitindo
 * testes unitários em SQLite in-memory.
 */
public final class OfflineSyncLocalStore {

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection get() throws SQLException;
    }

    private static final Logger logger = LoggerFactory.getLogger(OfflineSyncLocalStore.class);

    private static final String[] TABELAS_LIMPEZA = {
            "local_coleta",
            "local_patrimonio",
            "local_inventario",
            "local_participante_inventario",
            "local_sala",
            "local_setor",
            "local_campus",
            "local_usuario"
    };

    private final ConnectionSupplier connectionSupplier;
    private final boolean closeConnectionPerCall;

    public OfflineSyncLocalStore() {
        this(() -> SQLiteConnection.getInstance().getConnection(), true);
    }

    public OfflineSyncLocalStore(ConnectionSupplier connectionSupplier, boolean closeConnectionPerCall) {
        this.connectionSupplier = connectionSupplier;
        this.closeConnectionPerCall = closeConnectionPerCall;
    }

    /**
     * Limpa todas as tabelas locais na ordem de dependências para importação completa.
     */
    public void limparDadosLocais() throws SQLException {
        logger.info("Limpando dados locais para importação completa");
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement("PRAGMA foreign_keys = OFF")) {
                stmt.execute();
            }
            for (String tabela : TABELAS_LIMPEZA) {
                try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM " + tabela)) {
                    int deleted = stmt.executeUpdate();
                    logger.info("Removidos {} registros de {}", deleted, tabela);
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement("PRAGMA foreign_keys = ON")) {
                stmt.execute();
            }
            if (!conn.getAutoCommit()) {
                conn.commit();
            }
        });
    }

    /**
     * Marca registro como sincronizado na {@code sync_control} e atualiza {@code sync_status}
     * em {@code local_coleta} quando aplicável.
     */
    public void atualizarIdRemoto(String tabela, int localId, int remoteId) throws SQLException {
        withConnection(conn -> {
            String sql1 = "UPDATE sync_control SET synced = TRUE WHERE table_name = ? AND record_id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql1)) {
                stmt.setString(1, tabela);
                stmt.setInt(2, localId);
                if (stmt.executeUpdate() > 0) {
                    logger.info("Sincronização marcada na sync_control: {} local={} -> remoto={}",
                            tabela, localId, remoteId);
                }
            }

            if ("local_coleta".equals(tabela)) {
                String sql2 = "UPDATE local_coleta SET sync_status = 'SYNCED' WHERE id = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql2)) {
                    stmt.setInt(1, localId);
                    if (stmt.executeUpdate() > 0) {
                        logger.info("sync_status atualizado: local_coleta id={}", localId);
                    }
                }
            }
        });
    }

    public boolean existePatrimonioLocal(Map<String, Object> patrimonio) throws SQLException {
        return existePorRemoteId("local_patrimonio", patrimonio.get("id"));
    }

    public void atualizarPatrimonioLocal(Map<String, Object> patrimonio) throws SQLException {
        String sql = """
                UPDATE local_patrimonio SET
                numero = ?, descricao = ?, descricao_resumida = ?, marca = ?, modelo = ?,
                numero_serie = ?, situacao = ?, valor = ?, data_aquisicao = ?,
                id_setor = ?, id_sala = ?, observacoes = ?, data_ultima_alteracao = ?
                WHERE remote_id = ?
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, (String) patrimonio.get("numero"));
                stmt.setString(2, (String) patrimonio.get("descricao"));
                stmt.setString(3, (String) patrimonio.get("descricao_resumida"));
                stmt.setString(4, (String) patrimonio.get("marca"));
                stmt.setString(5, (String) patrimonio.get("modelo"));
                stmt.setString(6, (String) patrimonio.get("numero_serie"));
                stmt.setString(7, (String) patrimonio.get("situacao"));
                stmt.setObject(8, patrimonio.get("valor"));
                stmt.setObject(9, patrimonio.get("data_aquisicao"));
                stmt.setObject(10, patrimonio.get("id_setor"));
                stmt.setObject(11, patrimonio.get("id_sala"));
                stmt.setString(12, (String) patrimonio.get("observacoes"));
                stmt.setTimestamp(13, toTimestamp(patrimonio.get("data_ultima_alteracao"), false));
                stmt.setObject(14, patrimonio.get("id"));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirPatrimonioLocal(Map<String, Object> patrimonio) throws SQLException {
        String sql = """
                INSERT INTO local_patrimonio
                (remote_id, numero, descricao, descricao_resumida, marca, modelo, numero_serie,
                 situacao, valor, data_aquisicao, id_setor, id_sala, observacoes, data_ultima_alteracao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, patrimonio.get("id"));
                stmt.setString(2, (String) patrimonio.get("numero"));
                stmt.setString(3, (String) patrimonio.get("descricao"));
                stmt.setString(4, (String) patrimonio.get("descricao_resumida"));
                stmt.setString(5, (String) patrimonio.get("marca"));
                stmt.setString(6, (String) patrimonio.get("modelo"));
                stmt.setString(7, (String) patrimonio.get("numero_serie"));
                stmt.setString(8, (String) patrimonio.get("situacao"));
                stmt.setObject(9, patrimonio.get("valor"));
                stmt.setObject(10, patrimonio.get("data_aquisicao"));
                stmt.setObject(11, patrimonio.get("id_setor"));
                stmt.setObject(12, patrimonio.get("id_sala"));
                stmt.setString(13, (String) patrimonio.get("observacoes"));
                stmt.setTimestamp(14, toTimestamp(patrimonio.get("data_ultima_alteracao"), false));
                stmt.executeUpdate();
            }
        });
    }

    public boolean existeInventarioLocal(Map<String, Object> inventario) throws SQLException {
        return existePorRemoteId("local_inventario", inventario.get("id"));
    }

    public void atualizarInventarioLocal(Map<String, Object> inventario) throws SQLException {
        String sql = """
                UPDATE local_inventario SET
                nome = ?, descricao = ?, data_inicio = ?, data_fim = ?,
                status = ?, id_responsavel = ?, observacoes = ?, data_ultima_alteracao = ?
                WHERE remote_id = ?
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, (String) inventario.get("nome"));
                stmt.setString(2, (String) inventario.get("descricao"));
                stmt.setDate(3, toSqlDate(inventario.get("data_inicio")));
                stmt.setDate(4, toSqlDate(inventario.get("data_fim")));
                stmt.setString(5, (String) inventario.get("status"));
                stmt.setObject(6, inventario.get("id_responsavel"));
                stmt.setString(7, (String) inventario.get("observacoes"));
                stmt.setTimestamp(8, toTimestamp(inventario.get("data_ultima_alteracao"), false));
                stmt.setObject(9, inventario.get("id"));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirInventarioLocal(Map<String, Object> inventario) throws SQLException {
        String sql = """
                INSERT INTO local_inventario
                (remote_id, nome, descricao, data_inicio, data_fim, status, id_responsavel, observacoes, data_ultima_alteracao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, inventario.get("id"));
                stmt.setString(2, (String) inventario.get("nome"));
                stmt.setString(3, (String) inventario.get("descricao"));
                stmt.setDate(4, toSqlDate(inventario.get("data_inicio")));
                stmt.setDate(5, toSqlDate(inventario.get("data_fim")));
                stmt.setString(6, (String) inventario.get("status"));
                stmt.setObject(7, inventario.get("id_responsavel"));
                stmt.setString(8, (String) inventario.get("observacoes"));
                stmt.setTimestamp(9, toTimestamp(inventario.get("data_ultima_alteracao"), false));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirParticipanteLocal(Map<String, Object> participante) throws SQLException {
        String sql = """
                INSERT OR REPLACE INTO local_participante_inventario
                (id_participante, id_inventario, id_usuario, papel, ativo, data_inclusao)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, (Integer) participante.get("id_participante"));
                stmt.setInt(2, (Integer) participante.get("id_inventario"));
                stmt.setInt(3, (Integer) participante.get("id_usuario"));
                stmt.setString(4, (String) participante.get("papel"));
                stmt.setBoolean(5, (Boolean) participante.getOrDefault("ativo", true));
                stmt.setTimestamp(6, toTimestamp(participante.get("data_inclusao"), true));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirCampusLocal(Map<String, Object> campus) throws SQLException {
        String sql = """
                INSERT OR REPLACE INTO local_campus
                (remote_id, nome, endereco, cidade, estado, cep, telefone, email, data_ultima_alteracao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, campus.get("id"));
                stmt.setString(2, (String) campus.get("nome"));
                stmt.setString(3, (String) campus.get("endereco"));
                stmt.setString(4, (String) campus.get("cidade"));
                stmt.setString(5, (String) campus.get("estado"));
                stmt.setString(6, (String) campus.get("cep"));
                stmt.setString(7, (String) campus.get("telefone"));
                stmt.setString(8, (String) campus.get("email"));
                stmt.setTimestamp(9, toTimestamp(campus.get("data_ultima_alteracao"), false));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirSetorLocal(Map<String, Object> setor) throws SQLException {
        String sql = """
                INSERT OR REPLACE INTO local_setor
                (remote_id, nome, descricao, id_campus, responsavel, telefone, email, data_ultima_alteracao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, setor.get("id"));
                stmt.setString(2, (String) setor.get("nome"));
                stmt.setString(3, (String) setor.get("descricao"));
                stmt.setObject(4, setor.get("id_campus"));
                stmt.setString(5, (String) setor.get("responsavel"));
                stmt.setString(6, (String) setor.get("telefone"));
                stmt.setString(7, (String) setor.get("email"));
                stmt.setTimestamp(8, toTimestamp(setor.get("data_ultima_alteracao"), false));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirSalaLocal(Map<String, Object> sala) throws SQLException {
        String sql = """
                INSERT OR REPLACE INTO local_sala
                (remote_id, numero, nome, descricao, id_setor, capacidade, tipo, observacoes, data_ultima_alteracao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, sala.get("id"));
                stmt.setString(2, (String) sala.get("numero"));
                stmt.setString(3, (String) sala.get("nome"));
                stmt.setString(4, (String) sala.get("descricao"));
                stmt.setObject(5, sala.get("id_setor"));
                stmt.setObject(6, sala.get("capacidade"));
                stmt.setString(7, (String) sala.get("tipo"));
                stmt.setString(8, (String) sala.get("observacoes"));
                stmt.setTimestamp(9, toTimestamp(sala.get("data_ultima_alteracao"), false));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirUsuarioLocal(Map<String, Object> usuario) throws SQLException {
        String sql = """
                INSERT OR REPLACE INTO local_usuario
                (remote_id, nome, email, login, perfil, ativo, id_setor, telefone, data_ultima_alteracao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, usuario.get("id"));
                stmt.setString(2, (String) usuario.get("nome"));
                stmt.setString(3, (String) usuario.get("email"));
                stmt.setString(4, (String) usuario.get("login"));
                stmt.setString(5, (String) usuario.get("perfil"));
                stmt.setBoolean(6, Boolean.TRUE.equals(usuario.get("ativo")));
                stmt.setObject(7, usuario.get("id_setor"));
                stmt.setString(8, (String) usuario.get("telefone"));
                stmt.setTimestamp(9, toTimestamp(usuario.get("data_ultima_alteracao"), false));
                stmt.executeUpdate();
            }
        });
    }

    public void inserirColetaLocal(Map<String, Object> coleta) throws SQLException {
        String sql = """
                INSERT OR REPLACE INTO local_coleta
                (remote_id, id_patrimonio, id_inventario, id_usuario, data_coleta, status, observacoes, localizacao_atual, data_ultima_alteracao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, coleta.get("id"));
                stmt.setObject(2, coleta.get("id_patrimonio"));
                stmt.setObject(3, coleta.get("id_inventario"));
                stmt.setObject(4, coleta.get("id_usuario"));
                stmt.setTimestamp(5, toTimestamp(coleta.get("data_coleta"), false));
                stmt.setString(6, (String) coleta.get("status"));
                stmt.setString(7, (String) coleta.get("observacoes"));
                stmt.setString(8, (String) coleta.get("localizacao_atual"));
                stmt.setTimestamp(9, toTimestamp(coleta.get("data_ultima_alteracao"), true));
                stmt.executeUpdate();
            }
        });
    }

    private boolean existePorRemoteId(String tableName, Object remoteId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + tableName + " WHERE remote_id = ?";
        Connection conn = connectionSupplier.get();
        try {
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setObject(1, remoteId);
                try (ResultSet rs = stmt.executeQuery()) {
                    return rs.next() && rs.getInt(1) > 0;
                }
            }
        } finally {
            if (closeConnectionPerCall && conn != null) {
                conn.close();
            }
        }
    }

    @FunctionalInterface
    private interface SqlConsumer {
        void accept(Connection conn) throws SQLException;
    }

    private void withConnection(SqlConsumer action) throws SQLException {
        Connection conn = connectionSupplier.get();
        try {
            action.accept(conn);
        } finally {
            if (closeConnectionPerCall && conn != null) {
                conn.close();
            }
        }
    }

    static Date toSqlDate(Object value) {
        if (value instanceof Date sqlDate) {
            return sqlDate;
        }
        if (value instanceof java.util.Date utilDate) {
            return new Date(utilDate.getTime());
        }
        return null;
    }

    static Timestamp toTimestamp(Object value, boolean defaultNow) {
        if (value instanceof Timestamp ts) {
            return ts;
        }
        if (value instanceof java.util.Date utilDate) {
            return new Timestamp(utilDate.getTime());
        }
        if (value instanceof String str && !str.isBlank()) {
            try {
                return Timestamp.valueOf(str);
            } catch (IllegalArgumentException e) {
                return new Timestamp(System.currentTimeMillis());
            }
        }
        return defaultNow ? new Timestamp(System.currentTimeMillis()) : null;
    }
}
