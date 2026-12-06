package com.inventario.sihcp.offline;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OfflineIntegrityChecker - Integridade Referencial SQLite")
class OfflineIntegrityCheckerTest {

    private void criarSchemaLocal(Connection conn) throws Exception {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE local_campus (remote_id INTEGER PRIMARY KEY)");
            stmt.execute("CREATE TABLE local_setor (remote_id INTEGER PRIMARY KEY, id_campus INTEGER)");
            stmt.execute("CREATE TABLE local_sala (remote_id INTEGER PRIMARY KEY, id_setor INTEGER)");
            stmt.execute("CREATE TABLE local_usuario (remote_id INTEGER PRIMARY KEY, id_setor INTEGER)");
            stmt.execute("CREATE TABLE local_patrimonio (remote_id INTEGER PRIMARY KEY, id_sala INTEGER)");
            stmt.execute("CREATE TABLE local_inventario (remote_id INTEGER PRIMARY KEY)");
            stmt.execute("CREATE TABLE local_coleta (remote_id INTEGER PRIMARY KEY, id_patrimonio INTEGER, id_inventario INTEGER, id_usuario INTEGER)");
        }
    }

    @Test
    @DisplayName("Calcula score 100% quando todas as referências são válidas")
    void deveCalcularScoreCemPorCentoSemOrfaos() throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            criarSchemaLocal(conn);
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("INSERT INTO local_campus VALUES (1)");
                stmt.execute("INSERT INTO local_setor VALUES (10, 1)");
                stmt.execute("INSERT INTO local_sala VALUES (100, 10)");
                stmt.execute("INSERT INTO local_usuario VALUES (200, 10)");
                stmt.execute("INSERT INTO local_patrimonio VALUES (300, 100)");
                stmt.execute("INSERT INTO local_inventario VALUES (400)");
                stmt.execute("INSERT INTO local_coleta VALUES (500, 300, 400, 200)");
            }

            var report = OfflineIntegrityChecker.verificarIntegridadeDados(conn);

            assertEquals(1, report.campusCount);
            assertEquals(0, report.setoresOrfaos);
            assertEquals(0, report.salasOrfaos);
            assertEquals(0, report.usuariosOrfaos);
            assertEquals(0, report.patrimoniosOrfaos);
            assertEquals(0, report.coletasOrfaos);
            assertEquals(100.0, report.integrityScore, 0.01);
        }
    }

    @Test
    @DisplayName("Detecta registros órfãos em setores, salas, patrimônios e coletas")
    void deveDetectarRegistrosOrfaos() throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            criarSchemaLocal(conn);
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("INSERT INTO local_campus VALUES (1)");
                stmt.execute("INSERT INTO local_setor VALUES (10, 1), (11, 999)");
                stmt.execute("INSERT INTO local_sala VALUES (100, 10), (101, 888)");
                stmt.execute("INSERT INTO local_usuario VALUES (200, 10)");
                stmt.execute("INSERT INTO local_patrimonio VALUES (300, 777)");
                stmt.execute("INSERT INTO local_inventario VALUES (400)");
                stmt.execute("INSERT INTO local_coleta VALUES (500, 666, 400, 200)");
            }

            var report = OfflineIntegrityChecker.verificarIntegridadeDados(conn);

            assertEquals(1, report.setoresOrfaos);
            assertEquals(1, report.salasOrfaos);
            assertEquals(0, report.usuariosOrfaos);
            assertEquals(1, report.patrimoniosOrfaos);
            assertEquals(1, report.coletasOrfaos);
            assertTrue(report.integrityScore < 100.0 && report.integrityScore > 50.0);
        }
    }
}
