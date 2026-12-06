package com.inventario.sihcp.offline;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OfflineSyncLocalStore - Persistência SQLite in-memory")
class OfflineSyncLocalStoreTest {

    private void criarSchema(Connection conn) throws Exception {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE sync_control (table_name TEXT, record_id INTEGER, synced BOOLEAN)");
            stmt.execute("CREATE TABLE local_campus (remote_id INTEGER PRIMARY KEY, nome TEXT, endereco TEXT, cidade TEXT, estado TEXT, cep TEXT, telefone TEXT, email TEXT, data_ultima_alteracao TIMESTAMP)");
            stmt.execute("CREATE TABLE local_setor (remote_id INTEGER PRIMARY KEY, nome TEXT, descricao TEXT, id_campus INTEGER, responsavel TEXT, telefone TEXT, email TEXT, data_ultima_alteracao TIMESTAMP)");
            stmt.execute("CREATE TABLE local_sala (remote_id INTEGER PRIMARY KEY, numero TEXT, nome TEXT, descricao TEXT, id_setor INTEGER, capacidade INTEGER, tipo TEXT, observacoes TEXT, data_ultima_alteracao TIMESTAMP)");
            stmt.execute("CREATE TABLE local_usuario (remote_id INTEGER PRIMARY KEY, nome TEXT, email TEXT, login TEXT, perfil TEXT, ativo BOOLEAN, id_setor INTEGER, telefone TEXT, data_ultima_alteracao TIMESTAMP)");
            stmt.execute("CREATE TABLE local_patrimonio (remote_id INTEGER PRIMARY KEY, numero TEXT, descricao TEXT, descricao_resumida TEXT, marca TEXT, modelo TEXT, numero_serie TEXT, situacao TEXT, valor REAL, data_aquisicao TEXT, id_setor INTEGER, id_sala INTEGER, observacoes TEXT, data_ultima_alteracao TIMESTAMP)");
            stmt.execute("CREATE TABLE local_inventario (remote_id INTEGER PRIMARY KEY, nome TEXT, descricao TEXT, data_inicio DATE, data_fim DATE, status TEXT, id_responsavel INTEGER, observacoes TEXT, data_ultima_alteracao TIMESTAMP)");
            stmt.execute("CREATE TABLE local_participante_inventario (id_participante INTEGER PRIMARY KEY, id_inventario INTEGER, id_usuario INTEGER, papel TEXT, ativo BOOLEAN, data_inclusao TIMESTAMP)");
            stmt.execute("CREATE TABLE local_coleta (id INTEGER PRIMARY KEY AUTOINCREMENT, remote_id INTEGER, id_patrimonio INTEGER, id_inventario INTEGER, id_usuario INTEGER, data_coleta TIMESTAMP, status TEXT, observacoes TEXT, localizacao_atual TEXT, data_ultima_alteracao TIMESTAMP, sync_status TEXT)");
        }
    }

    @Test
    @DisplayName("Insere, verifica existência, atualiza e limpa registros locais")
    void deveInserirAtualizarELimparPatrimonioLocal() throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            criarSchema(conn);
            OfflineSyncLocalStore store = new OfflineSyncLocalStore(() -> conn, false);

            Map<String, Object> pat = new HashMap<>();
            pat.put("id", 42);
            pat.put("numero", "PAT-001");
            pat.put("descricao", "Notebook Dell");
            pat.put("situacao", "ATIVO");

            assertFalse(store.existePatrimonioLocal(pat));

            store.inserirPatrimonioLocal(pat);
            assertTrue(store.existePatrimonioLocal(pat));

            pat.put("descricao", "Notebook Dell Latitude");
            store.atualizarPatrimonioLocal(pat);

            try (Statement stmt = conn.createStatement();
                 var rs = stmt.executeQuery("SELECT descricao FROM local_patrimonio WHERE remote_id = 42")) {
                assertTrue(rs.next());
                assertEquals("Notebook Dell Latitude", rs.getString("descricao"));
            }

            store.limparDadosLocais();
            assertFalse(store.existePatrimonioLocal(pat));
        }
    }

    @Test
    @DisplayName("Atualiza sync_control e sync_status ao marcar coleta sincronizada")
    void deveMarcarColetaSincronizada() throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            criarSchema(conn);
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("INSERT INTO sync_control (table_name, record_id, synced) VALUES ('local_coleta', 7, 0)");
                stmt.execute("INSERT INTO local_coleta (id, status, sync_status) VALUES (7, 'ENCONTRADO', 'PENDING')");
            }

            OfflineSyncLocalStore store = new OfflineSyncLocalStore(() -> conn, false);
            store.atualizarIdRemoto("local_coleta", 7, 999);

            try (Statement stmt = conn.createStatement();
                 var rs1 = stmt.executeQuery("SELECT synced FROM sync_control WHERE record_id = 7")) {
                assertTrue(rs1.next());
                assertEquals(1, rs1.getInt("synced"));
            }
            try (Statement stmt = conn.createStatement();
                 var rs2 = stmt.executeQuery("SELECT sync_status FROM local_coleta WHERE id = 7")) {
                assertTrue(rs2.next());
                assertEquals("SYNCED", rs2.getString("sync_status"));
            }
        }
    }

    @Test
    @DisplayName("Converte Timestamp e Date com segurança sem lançar exceção")
    void deveConverterDatasETimestampsComSeguranca() {
        Timestamp ts = OfflineSyncLocalStore.toTimestamp("2026-12-05 10:30:00", false);
        assertNotNull(ts);
        assertNull(OfflineSyncLocalStore.toTimestamp(null, false));
        assertNotNull(OfflineSyncLocalStore.toTimestamp(null, true));
        assertNotNull(OfflineSyncLocalStore.toSqlDate(new java.util.Date()));
        assertNull(OfflineSyncLocalStore.toSqlDate("nao-e-data"));
    }
}
