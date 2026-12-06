package com.inventario.sihcp.util;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RelatorioTableExporter - Exportação XLSX e CSV")
class RelatorioTableExporterTest {

    private static final String[] COLUNAS = {"Número", "Descrição", "Sala"};
    private static final String[] CHAVES = {"numero", "descricao", "sala"};

    @Test
    @DisplayName("Exporta CSV escapando aspas duplas e preservando cabeçalhos")
    void deveExportarCsvComEscapeDeAspas(@TempDir Path tempDir) throws Exception {
        List<Map<String, Object>> dados = List.of(
                Map.of("numero", "001", "descricao", "Monitor \"24\" Full HD", "sala", "Lab 01"),
                Map.of("numero", "002", "descricao", "Cadeira Giratória", "sala", "Sala 02")
        );

        String original = tempDir.resolve("relatorio.xlsx").toString();
        String csvPath = RelatorioTableExporter.exportarParaCSV(dados, COLUNAS, CHAVES, original);

        assertTrue(csvPath.endsWith(".csv"));
        List<String> linhas = Files.readAllLines(Path.of(csvPath));
        assertEquals(3, linhas.size());
        assertEquals("\"Número\",\"Descrição\",\"Sala\"", linhas.get(0));
        assertEquals("\"001\",\"Monitor \"\"24\"\" Full HD\",\"Lab 01\"", linhas.get(1));
        assertEquals("\"002\",\"Cadeira Giratória\",\"Sala 02\"", linhas.get(2));
    }

    @Test
    @DisplayName("Exporta XLSX válido com título, cabeçalho, dados sanitizados e totalizador")
    void deveExportarXlsxValido(@TempDir Path tempDir) throws Exception {
        List<Map<String, Object>> dados = List.of(
                Map.of("numero", "100", "descricao", "Notebook\u0007 Dell", "sala", "TI")
        );

        Path xlsxFile = tempDir.resolve("relatorio.xlsx");
        RelatorioTableExporter.exportarComApachePOI(
                dados, COLUNAS, CHAVES, "RELATÓRIO TESTE", xlsxFile.toString(), null);

        assertTrue(Files.exists(xlsxFile));
        try (FileInputStream fis = new FileInputStream(xlsxFile.toFile());
             XSSFWorkbook wb = new XSSFWorkbook(fis)) {
            var sheet = wb.getSheetAt(0);
            assertEquals("RELATÓRIO TESTE", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Número", sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals("100", sheet.getRow(5).getCell(0).getStringCellValue());
            assertEquals("Notebook Dell", sheet.getRow(5).getCell(1).getStringCellValue());
            assertEquals("TOTAL DE REGISTROS:", sheet.getRow(7).getCell(0).getStringCellValue());
            assertEquals(1.0, sheet.getRow(7).getCell(1).getNumericCellValue());
        }
    }
}
