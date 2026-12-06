package com.inventario.sihcp.util;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Exportador de tabelas de relatórios para Excel (.xlsx via Apache POI) e CSV.
 * Extraído de {@code RelatorioFrame} para isolar lógica de geração de arquivos da camada Swing.
 */
public final class RelatorioTableExporter {

    private static final Logger logger = LoggerFactory.getLogger(RelatorioTableExporter.class);
    private static final int[] DEFAULT_COLUMN_WIDTHS = {4000, 8000, 6000, 3500, 5000, 5000, 3500, 4000};

    private RelatorioTableExporter() {}

    /**
     * Exporta os dados para um arquivo Excel (.xlsx) formatado usando Apache POI.
     */
    public static void exportarComApachePOI(
            List<Map<String, Object>> dados,
            String[] colunas,
            String[] chaves,
            String titulo,
            String caminhoArquivo,
            Consumer<String> statusUpdater) throws IOException {

        Consumer<String> updateStatus = statusUpdater != null ? statusUpdater : msg -> {};
        updateStatus.accept("Criando Excel profissional...");

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Relatório de Patrimônio");

            // Título
            CellStyle tituloStyle = workbook.createCellStyle();
            Font tituloFont = workbook.createFont();
            tituloFont.setBold(true);
            tituloFont.setFontHeightInPoints((short) 16);
            tituloFont.setColor(IndexedColors.WHITE.getIndex());
            tituloStyle.setFont(tituloFont);
            tituloStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            tituloStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            tituloStyle.setAlignment(HorizontalAlignment.CENTER);
            tituloStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            // Cabeçalho
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setFontHeightInPoints((short) 11);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.MEDIUM);
            headerStyle.setBorderTop(BorderStyle.MEDIUM);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);
            headerStyle.setWrapText(true);

            // Dados (linhas pares)
            CellStyle dadosStyle = workbook.createCellStyle();
            dadosStyle.setBorderBottom(BorderStyle.THIN);
            dadosStyle.setBorderTop(BorderStyle.THIN);
            dadosStyle.setBorderLeft(BorderStyle.THIN);
            dadosStyle.setBorderRight(BorderStyle.THIN);
            dadosStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            // Dados alternados (linhas ímpares)
            CellStyle dadosAlternadoStyle = workbook.createCellStyle();
            dadosAlternadoStyle.cloneStyleFrom(dadosStyle);
            dadosAlternadoStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            dadosAlternadoStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Totalizador
            CellStyle totalStyle = workbook.createCellStyle();
            Font totalFont = workbook.createFont();
            totalFont.setBold(true);
            totalFont.setFontHeightInPoints((short) 11);
            totalStyle.setFont(totalFont);
            totalStyle.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
            totalStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            totalStyle.setBorderTop(BorderStyle.DOUBLE);
            totalStyle.setBorderBottom(BorderStyle.DOUBLE);

            // Título
            Row tituloRow = sheet.createRow(0);
            tituloRow.setHeightInPoints(30);
            Cell tituloCell = tituloRow.createCell(0);
            tituloCell.setCellValue(titulo);
            tituloCell.setCellStyle(tituloStyle);
            if (colunas.length > 1) {
                sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, colunas.length - 1));
            }

            sheet.createRow(1);
            Row infoRow = sheet.createRow(2);
            infoRow.createCell(0).setCellValue(
                    "Data: " + DateFormatUtils.formatDateTimeFull(new Date()) + " | Registros: " + dados.size());
            sheet.createRow(3);

            // Cabeçalhos
            Row headerRow = sheet.createRow(4);
            headerRow.setHeightInPoints(25);
            for (int i = 0; i < colunas.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(colunas[i]);
                cell.setCellStyle(headerStyle);
            }

            // Dados
            updateStatus.accept("Adicionando dados...");
            int linhaAtual = 5;
            for (Map<String, Object> dado : dados) {
                Row row = sheet.createRow(linhaAtual);
                row.setHeightInPoints(18);
                boolean linhaImpar = (linhaAtual % 2 != 0);

                for (int i = 0; i < chaves.length; i++) {
                    Cell cell = row.createCell(i);
                    Object valor = dado.get(chaves[i]);
                    if (valor != null) {
                        String valorStr = valor.toString().replaceAll("[\\x00-\\x1F\\x7F]", "");
                        if (valorStr.length() > 32000) {
                            valorStr = valorStr.substring(0, 32000);
                        }
                        cell.setCellValue(valorStr);
                    }
                    cell.setCellStyle(linhaImpar ? dadosAlternadoStyle : dadosStyle);
                }

                linhaAtual++;
                if (linhaAtual % 500 == 0) {
                    updateStatus.accept("Linha " + (linhaAtual - 5) + "...");
                }
            }

            // Total
            linhaAtual++;
            Row totalRow = sheet.createRow(linhaAtual);
            totalRow.setHeightInPoints(22);

            Cell totalLabelCell = totalRow.createCell(0);
            totalLabelCell.setCellValue("TOTAL DE REGISTROS:");
            totalLabelCell.setCellStyle(totalStyle);

            Cell totalValueCell = totalRow.createCell(1);
            totalValueCell.setCellValue(dados.size());
            totalValueCell.setCellStyle(totalStyle);

            // Larguras e freeze
            for (int i = 0; i < Math.min(colunas.length, DEFAULT_COLUMN_WIDTHS.length); i++) {
                sheet.setColumnWidth(i, DEFAULT_COLUMN_WIDTHS[i]);
            }
            sheet.createFreezePane(0, 5);

            // Salvar
            updateStatus.accept("Salvando...");
            try (FileOutputStream fileOut = new FileOutputStream(caminhoArquivo)) {
                workbook.write(fileOut);
                fileOut.flush();
            }

            logger.info("Relatório XLSX exportado com {} linhas em {}", dados.size(), caminhoArquivo);
        }
    }

    /**
     * Exporta os dados em formato CSV compatível com Excel (fallback ou exportação direta).
     *
     * @return caminho final do arquivo CSV gerado
     */
    public static String exportarParaCSV(
            List<Map<String, Object>> dados,
            String[] colunas,
            String[] chaves,
            String caminhoOriginal) throws IOException {

        String caminhoCSV = caminhoOriginal.replaceAll("\\.[^.]*$", "") + ".csv";

        try (BufferedWriter bw = Files.newBufferedWriter(Path.of(caminhoCSV), StandardCharsets.UTF_8)) {

            for (int i = 0; i < colunas.length; i++) {
                bw.write("\"" + colunas[i] + "\"");
                if (i < colunas.length - 1) {
                    bw.write(",");
                }
            }
            bw.newLine();

            for (Map<String, Object> linha : dados) {
                for (int i = 0; i < chaves.length; i++) {
                    Object valor = linha.get(chaves[i]);
                    String valorStr = (valor != null) ? valor.toString().replace("\"", "\"\"") : "";
                    bw.write("\"" + valorStr + "\"");
                    if (i < chaves.length - 1) {
                        bw.write(",");
                    }
                }
                bw.newLine();
            }
        }

        logger.info("Relatório CSV exportado com {} linhas em {}", dados.size(), caminhoCSV);
        return caminhoCSV;
    }
}
