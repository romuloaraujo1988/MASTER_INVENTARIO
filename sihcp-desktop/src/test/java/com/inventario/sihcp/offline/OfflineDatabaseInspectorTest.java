package com.inventario.sihcp.offline;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OfflineDatabaseInspector - Diagnóstico SQLite")
class OfflineDatabaseInspectorTest {

    @Test
    @DisplayName("Retorna databaseExists=false quando arquivo não existe")
    void deveRetornarFalsoQuandoArquivoNaoExiste(@TempDir Path tempDir) {
        String missingPath = tempDir.resolve("nao_existe.db").toString();

        var summary = OfflineDatabaseInspector.inspectDatabase(missingPath);

        assertFalse(summary.databaseExists());
        assertFalse(summary.hasMinimumOfflineData());
    }

    @Test
    @DisplayName("Usa fallback para tabelas local_* e valida dados mínimos")
    void deveUsarFallbackLocalEValidarDadosMinimos(@TempDir Path tempDir) throws Exception {
        String dbPath = tempDir.resolve("offline_local.db").toString();
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE local_inventario (id INTEGER PRIMARY KEY)");
            stmt.execute("CREATE TABLE local_usuario (id INTEGER PRIMARY KEY)");
            stmt.execute("CREATE TABLE local_sala (id INTEGER PRIMARY KEY)");
            stmt.execute("CREATE TABLE local_patrimonio (id INTEGER PRIMARY KEY)");
            stmt.execute("INSERT INTO local_inventario VALUES (1)");
            stmt.execute("INSERT INTO local_usuario VALUES (1), (2)");
            stmt.execute("INSERT INTO local_sala VALUES (10)");
        }

        var summary = OfflineDatabaseInspector.inspectDatabase(dbPath);

        assertTrue(summary.databaseExists());
        assertEquals(1, summary.inventarios());
        assertEquals(2, summary.usuarios());
        assertEquals(1, summary.salas());
        assertEquals(0, summary.patrimonios());
        assertTrue(summary.hasMinimumOfflineData());
    }

    @Test
    @DisplayName("Retorna hasMinimumOfflineData=false se faltar salas")
    void deveFalharDadosMinimosQuandoSemSalas(@TempDir Path tempDir) throws Exception {
        String dbPath = tempDir.resolve("incompleto.db").toString();
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE TABELA_INVENTARIO (id INTEGER PRIMARY KEY)");
            stmt.execute("CREATE TABLE USUARIO (id INTEGER PRIMARY KEY)");
            stmt.execute("CREATE TABLE SALA (id INTEGER PRIMARY KEY)");
            stmt.execute("INSERT INTO TABELA_INVENTARIO VALUES (1)");
            stmt.execute("INSERT INTO USUARIO VALUES (1)");
        }

        var summary = OfflineDatabaseInspector.inspectDatabase(dbPath);

        assertTrue(summary.databaseExists());
        assertEquals(1, summary.inventarios());
        assertEquals(1, summary.usuarios());
        assertEquals(0, summary.salas());
        assertFalse(summary.hasMinimumOfflineData());
    }
}
