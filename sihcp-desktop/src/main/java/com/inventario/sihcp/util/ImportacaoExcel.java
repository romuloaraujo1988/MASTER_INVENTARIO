package com.inventario.sihcp.util;

import com.inventario.sihcp.dao.PatrimonioDAO;
import com.inventario.sihcp.dao.ResponsavelDAO;
import com.inventario.sihcp.dao.SalaDAO;
import com.inventario.sihcp.dao.SetorDAO;
import com.inventario.sihcp.model.Patrimonio;
import com.inventario.sihcp.model.Responsavel;
import com.inventario.sihcp.model.Sala;
import com.inventario.sihcp.model.Setor;
import com.inventario.sihcp.event.DashboardEvent;
import com.inventario.sihcp.event.DashboardEventBus;
import com.inventario.sihcp.event.DashboardEventType;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;

import java.io.File;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

/**
 * Classe responsável pela importação de dados Excel do SUAP
 * Processa arquivos .xlsx/.xls exportados do SUAP e importa os dados para o
 * banco
 * Mapeia o cabeçalho do Excel para os índices esperados pela importação CSV.
 */
public class ImportacaoExcel {

    // DAOs para acesso aos dados
    private final PatrimonioDAO patrimonioDAO;
    private final ImportacaoEntityResolver entityResolver;

    // Callback para progresso
    private ImportacaoCSV.ProgressCallback progressCallback;

    // Contadores para relatório
    private int linhasProcessadas = 0;
    private int itensInseridos = 0;
    private int itensAtualizados = 0;
    private int erros = 0;
    private final List<String> listaErros = new ArrayList<>();

    public ImportacaoExcel() {
        this.patrimonioDAO = new PatrimonioDAO();
        this.entityResolver = new ImportacaoEntityResolver(
                this.patrimonioDAO, new ResponsavelDAO(), new SalaDAO(), new SetorDAO());
    }

    /**
     * Importa patrimônios do arquivo Excel (.xlsx/.xls)
     */
    public ImportacaoCSV.RelatorioImportacao importarPatrimonios(String caminhoArquivo,
            ImportacaoCSV.ProgressCallback callback) {
        this.progressCallback = callback;
        resetarContadores();

        if (progressCallback != null) {
            progressCallback.onInfo("Iniciando leitura do arquivo Excel...");
        }

        // OTIMIZAÇÃO: Pré-carregar dados em memória para evitar N queries por linha
        Map<String, Integer> patrimoniosExistentes = preCarregarPatrimonios();
        preCarregarResponsaveis();
        preCarregarSalas();
        preCarregarSetores();

        if (progressCallback != null) {
            progressCallback.onInfo("Cache carregado: " + patrimoniosExistentes.size() + " patrimônios, "
                    + entityResolver.getResponsaveisCacheSize() + " responsáveis, "
                    + entityResolver.getSalasCacheSize() + " salas, "
                    + entityResolver.getSetoresCacheSize() + " setores em memória.");
        }

        Connection conn = null;
        try (Workbook workbook = WorkbookFactory.create(new File(caminhoArquivo))) {
            conn = ConnectionManager.getConnection();
            conn.setAutoCommit(false); // Ativar modo manual para performance
            Sheet sheet = workbook.getNumberOfSheets() > 0 ? workbook.getSheetAt(0) : null;
            if (sheet == null) {
                registrarErro("Arquivo Excel sem planilhas.");
                workbook.close();
                return gerarRelatorio();
            }

            int firstRowNum = sheet.getFirstRowNum();
            int lastRowNum = sheet.getLastRowNum();
            Row headerRow = null;
            int headerRowIndex = -1;

            // Tentar localizar a linha de cabeçalho (procurar nas primeiras 10 linhas)
            for (int i = firstRowNum; i <= Math.min(firstRowNum + 10, lastRowNum); i++) {
                Row r = sheet.getRow(i);
                if (r == null)
                    continue;

                boolean encontrou = false;
                for (Cell c : r) {
                    if (c != null && c.getCellType() == CellType.STRING) {
                        String val = normalizarCabecalho(c.getStringCellValue());
                        if (val.contains("PATRIMONIO") || val.contains("NUMERO") || val.contains("DESCRICAO")) {
                            encontrou = true;
                            break;
                        }
                    }
                }

                if (encontrou) {
                    headerRow = r;
                    headerRowIndex = i;
                    break;
                }
            }

            if (headerRow == null) {
                registrarErro("Cabeçalho não encontrado nas primeiras 10 linhas da planilha.");
                workbook.close();
                return gerarRelatorio();
            }

            System.out.println(">>> 🎯 Linha de cabeçalho detectada: " + (headerRowIndex + 1));

            Map<Integer, Integer> mappingConstanteParaColunaExcel = mapearCabecalho(headerRow);

            if (!mappingConstanteParaColunaExcel.containsKey(ImportacaoCSVConstants.COL_NUMERO)) {
                registrarErro("Cabeçalho identificado mas coluna de Número do patrimônio não encontrada.");
                workbook.close();
                return gerarRelatorio();
            }

            // Processar linhas de dados
            int totalLinhas = sheet.getLastRowNum();
            for (int r = headerRowIndex + 1; r <= totalLinhas; r++) {
                // VERIFICAÇÃO DE CONEXÃO: Recuperar se cair durante o processo longo (ex:
                // timeout)
                try {
                    if (conn == null || conn.isClosed() || !conn.isValid(5)) {
                        System.out.println(">>> ⚠️ Conexão perdida na linha " + (r + 1) + ". Tentando reconectar...");
                        if (progressCallback != null)
                            progressCallback.onInfo("Conexão perdida. Reconectando...");
                        try {
                            if (conn != null)
                                conn.close();
                        } catch (Exception e) {
                        }
                        conn = ConnectionManager.getConnection();
                        conn.setAutoCommit(false);
                    }
                } catch (SQLException e) {
                    registrarErro("Erro ao tentar reconectar na linha " + (r + 1) + ": " + e.getMessage());
                    if (progressCallback != null)
                        progressCallback.onError("Falha crítica de conexão: " + e.getMessage());
                    break; // Se não consegue reconectar, para tudo
                }

                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }

                try {
                    String[] campos = extrairCamposDaLinha(row, mappingConstanteParaColunaExcel);
                    if (campos.length < 18) {
                        registrarErro("Linha " + (r + 1) + ": Número insuficiente de campos");
                        continue;
                    }

                    String numeroPatrimonio = campos[ImportacaoCSVConstants.COL_NUMERO] != null
                            ? campos[ImportacaoCSVConstants.COL_NUMERO].trim()
                            : "";

                    if (numeroPatrimonio.isEmpty()) {
                        registrarErro("Linha " + (r + 1) + ": Número do patrimônio vazio");
                        continue;
                    }

                    Patrimonio patrimonioEncontrado = null;
                    Integer idExistente = patrimoniosExistentes.get(numeroPatrimonio);

                    if (idExistente != null) {
                        try {
                            // OTIMIZAÇÃO: Usar findById básico em vez de buscarPorIdComJoins (que é lento)
                            patrimonioEncontrado = patrimonioDAO.findById(idExistente, conn);
                        } catch (SQLException e) {
                            registrarErro("Linha " + (r + 1) + ": Erro ao buscar id " + idExistente);
                        }
                    }

                    if (patrimonioEncontrado != null) {
                        preencherPatrimonio(patrimonioEncontrado, campos, conn);
                        try {
                            patrimonioDAO.update(patrimonioEncontrado, conn);
                            itensAtualizados++;
                        } catch (SQLException e) {
                            registrarErro("Linha " + (r + 1) + ": Erro ao atualizar " + numeroPatrimonio + " - "
                                    + e.getMessage());
                        }
                    } else {
                        Patrimonio novoPatrimonio = new Patrimonio();
                        preencherPatrimonio(novoPatrimonio, campos, conn);
                        try {
                            patrimonioDAO.insert(novoPatrimonio, conn);
                            itensInseridos++;
                            if (novoPatrimonio.getId() > 0) {
                                patrimoniosExistentes.put(numeroPatrimonio, novoPatrimonio.getId());
                            }
                        } catch (SQLException e) {
                            registrarErro("Linha " + (r + 1) + ": Erro ao inserir " + numeroPatrimonio + " - "
                                    + e.getMessage());
                        }
                    }

                } catch (Exception e) {
                    registrarErro("Linha " + (r + 1) + ": Erro - " + e.getMessage());
                }

                linhasProcessadas++;

                // COMMIT EM LOTE (A cada 100 linhas ou no final)
                if (linhasProcessadas % 100 == 0) {
                    conn.commit();
                    String mensagem = String.format("Processadas %d linhas - Inseridos: %d, Atualizados: %d, Erros: %d",
                            linhasProcessadas, itensInseridos, itensAtualizados, erros);
                    if (progressCallback != null) {
                        progressCallback.onProgress(linhasProcessadas, mensagem);
                    }
                }
            }

            conn.commit(); // Final commit
            workbook.close();

            System.out.println(">>> 🏁 Importação Concluída com Sucesso!");
            System.out.println(">>> 📊 RESUMO DE CRIAÇÃO:");
            System.out.println(">>>    - Setores novos: " + entityResolver.getSetoresCacheSize());
            System.out.println(">>>    - Responsáveis novos: " + entityResolver.getResponsaveisCacheSize());
            System.out.println(">>>    - Salas novas: " + entityResolver.getSalasCacheSize());
            System.out.println(
                    ">>>    - Patrimônios: " + linhasProcessadas + " processados (" + itensInseridos + " novos)");

            if (progressCallback != null) {
                progressCallback.onInfo("Processamento concluído com sucesso.");
            }

        } catch (Exception e) {
            registrarErro("Erro crítico na importação: " + e.getMessage());
            e.printStackTrace();
        } finally {
            if (conn != null) {
                ConnectionManager.closeConnection(conn);
            }
        }

        // Notificar Dashboard que dados foram alterados
        DashboardEvent event = DashboardEvent.builder(DashboardEventType.PATRIMONIO_ATUALIZADO)
                .source("ImportacaoExcel")
                .addMetadata("linhasProcessadas", linhasProcessadas)
                .addMetadata("itensAtualizados", itensAtualizados)
                .addMetadata("itensInseridos", itensInseridos)
                .build();
        DashboardEventBus.getInstance().publish(event);

        return gerarRelatorio();
    }

    // ==================== Auxiliares ====================

    /**
     * Mapeia cabeçalhos do Excel para constantes de coluna esperadas.
     */
    private Map<Integer, Integer> mapearCabecalho(Row headerRow) {
        Map<Integer, Integer> mapping = new HashMap<>();

        Map<String, Integer> nomeNormalizadoParaConstante = new HashMap<>();
        nomeNormalizadoParaConstante.put("NUMERO", ImportacaoCSVConstants.COL_NUMERO);
        nomeNormalizadoParaConstante.put("PATRIMONIO", ImportacaoCSVConstants.COL_NUMERO);
        nomeNormalizadoParaConstante.put("STATUS", ImportacaoCSVConstants.COL_STATUS);
        nomeNormalizadoParaConstante.put("SITUACAO", ImportacaoCSVConstants.COL_STATUS);
        nomeNormalizadoParaConstante.put("ED", ImportacaoCSVConstants.COL_ED);
        nomeNormalizadoParaConstante.put("ELEMENTO DE DESPESA", ImportacaoCSVConstants.COL_ED);
        nomeNormalizadoParaConstante.put("DESCRICAO", ImportacaoCSVConstants.COL_DESCRICAO);
        nomeNormalizadoParaConstante.put("BEM", ImportacaoCSVConstants.COL_DESCRICAO);
        nomeNormalizadoParaConstante.put("ROTULOS", ImportacaoCSVConstants.COL_ROTULOS);
        nomeNormalizadoParaConstante.put("CARGA ATUAL", ImportacaoCSVConstants.COL_CARGA_ATUAL);

        // Setor
        nomeNormalizadoParaConstante.put("SETOR", ImportacaoCSVConstants.COL_SETOR_RESPONSAVEL);
        nomeNormalizadoParaConstante.put("SETOR DO RESPONSAVEL", ImportacaoCSVConstants.COL_SETOR_RESPONSAVEL);
        nomeNormalizadoParaConstante.put("NOME DO SETOR", ImportacaoCSVConstants.COL_SETOR_RESPONSAVEL);
        nomeNormalizadoParaConstante.put("UNIDADE", ImportacaoCSVConstants.COL_SETOR_RESPONSAVEL);
        nomeNormalizadoParaConstante.put("DEPARTAMENTO", ImportacaoCSVConstants.COL_SETOR_RESPONSAVEL);

        // Sala
        nomeNormalizadoParaConstante.put("SALA", ImportacaoCSVConstants.COL_SALA);
        nomeNormalizadoParaConstante.put("LOCALIZACAO", ImportacaoCSVConstants.COL_SALA);
        nomeNormalizadoParaConstante.put("LOCAL", ImportacaoCSVConstants.COL_SALA);
        nomeNormalizadoParaConstante.put("AMBIENTE", ImportacaoCSVConstants.COL_SALA);

        nomeNormalizadoParaConstante.put("CAMPUS", ImportacaoCSVConstants.COL_CAMPUS);
        nomeNormalizadoParaConstante.put("CAMPUS DA CARGA", ImportacaoCSVConstants.COL_CAMPUS);
        nomeNormalizadoParaConstante.put("VALOR AQUISICAO", ImportacaoCSVConstants.COL_VALOR_AQUISICAO);
        nomeNormalizadoParaConstante.put("VALOR DEPRECIADO", ImportacaoCSVConstants.COL_VALOR_DEPRECIADO);
        nomeNormalizadoParaConstante.put("NUMERO NOTA FISCAL", ImportacaoCSVConstants.COL_NUMERO_NOTA_FISCAL);
        nomeNormalizadoParaConstante.put("NUMERO SERIE", ImportacaoCSVConstants.COL_NUMERO_SERIE);
        nomeNormalizadoParaConstante.put("MARCA", ImportacaoCSVConstants.COL_MARCA);
        nomeNormalizadoParaConstante.put("MODELO", ImportacaoCSVConstants.COL_MODELO);
        nomeNormalizadoParaConstante.put("FORNECEDOR", ImportacaoCSVConstants.COL_FORNECEDOR);
        nomeNormalizadoParaConstante.put("ESTADO CONSERVACAO", ImportacaoCSVConstants.COL_ESTADO_CONSERVACAO);
        nomeNormalizadoParaConstante.put("DATA DE AQUISICAO", ImportacaoCSVConstants.COL_DATA_ENTRADA);
        nomeNormalizadoParaConstante.put("DATA DA CARGA", ImportacaoCSVConstants.COL_DATA_CARGA);

        logInfo("🔎 Mapeamento de Colunas Detectado:");
        for (int c = headerRow.getFirstCellNum(); c < headerRow.getLastCellNum(); c++) {
            Cell cell = headerRow.getCell(c);
            if (cell != null) {
                String valor = cell.getStringCellValue();
                String normalizado = normalizarCabecalho(valor);
                Integer constante = nomeNormalizadoParaConstante.get(normalizado);
                if (constante != null) {
                    mapping.put(constante, c);
                    logInfo("  ✅ Col " + c + ": '" + valor + "' -> Mapeado para " + normalizado);
                } else if (!valor.trim().isEmpty()) {
                    // Log hexadecimal para detectar caracteres ocultos
                    StringBuilder hex = new StringBuilder();
                    for (char ch : valor.toCharArray()) {
                        hex.append(String.format("\\u%04x", (int) ch));
                    }
                    logInfo("  ❓ Col " + c + ": '" + valor + "' [HEX: " + hex + "]");
                }
            }
        }

        return mapping;
    }

    private void logInfo(String mensagem) {
        System.out.println(">>> " + mensagem);
        if (progressCallback != null) {
            progressCallback.onInfo(mensagem);
        }
    }

    private String normalizarCabecalho(String s) {
        return ImportacaoPatrimonioNormalizer.normalizarCabecalho(s);
    }

    /**
     * Extrai os campos da linha com base no mapeamento de colunas.
     * O array retornado segue o layout do CSV, com índices de 0..17 (0 não usado).
     */
    private String[] extrairCamposDaLinha(Row row, Map<Integer, Integer> mappingConstanteParaColunaExcel) {
        String[] campos = new String[ImportacaoCSVConstants.COL_CATEGORIA + 1]; // Tamanho suficiente para todas as
                                                                                // colunas
        campos[0] = ""; // índice 0 não utilizado

        for (Map.Entry<Integer, Integer> entry : mappingConstanteParaColunaExcel.entrySet()) {
            int constante = entry.getKey();
            int colExcel = entry.getValue();
            Cell cell = row.getCell(colExcel, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            String valor = getCellString(cell);
            campos[constante] = valor;
        }

        // Garantir que campos obrigatórios existam (mesmo que vazios)
        for (int i = 0; i < campos.length; i++) {
            if (campos[i] == null)
                campos[i] = "";
        }
        return campos;
    }

    /**
     * Converte uma célula do Excel para string, respeitando datas e números
     * inteiros.
     */
    private String getCellString(Cell cell) {
        if (cell == null)
            return "";

        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = cell.getCachedFormulaResultType();
        }

        switch (type) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    Date date = cell.getDateCellValue();
                    // Usar formato completo para não perder informação de hora se houver
                    return DateFormatUtils.formatDateTimeFull(date);
                } else {
                    double d = cell.getNumericCellValue();
                    long l = (long) d;
                    if (Double.compare(d, (double) l) == 0) {
                        return String.valueOf(l);
                    } else {
                        // Evitar notação científica
                        BigDecimal bd = new BigDecimal(Double.toString(d));
                        bd = bd.stripTrailingZeros();
                        return bd.toPlainString();
                    }
                }
            case BOOLEAN:
                return cell.getBooleanCellValue() ? "TRUE" : "FALSE";
            case BLANK:
            default:
                return "";
        }
    }

    private String truncar(String valor, int maxLen) {
        if (valor == null)
            return "";
        if (valor.length() > maxLen)
            return valor.substring(0, maxLen);
        return valor;
    }

    /**
     * Preenche um objeto Patrimonio com dados dos campos
     */
    private void preencherPatrimonio(Patrimonio patrimonio, String[] campos, Connection conn) {
        try {
            // Dados básicos
            patrimonio.setNumero(truncar(valor(campos, ImportacaoCSVConstants.COL_NUMERO), 50));
            patrimonio.setStatus(truncar(valor(campos, ImportacaoCSVConstants.COL_STATUS), 50));
            patrimonio.setEd(truncar(valor(campos, ImportacaoCSVConstants.COL_ED), 20));
            patrimonio.setDescricao(valor(campos, ImportacaoCSVConstants.COL_DESCRICAO));
            patrimonio.setRotulos(truncar(valor(campos, ImportacaoCSVConstants.COL_ROTULOS), 500));

            // Valores monetários
            patrimonio
                    .setValorAquisicao(parseValorMonetario(valor(campos, ImportacaoCSVConstants.COL_VALOR_AQUISICAO)));
            patrimonio.setValorDepreciado(
                    parseValorMonetario(valor(campos, ImportacaoCSVConstants.COL_VALOR_DEPRECIADO)));

            // Outros campos
            patrimonio.setNumeroNotaFiscal(truncar(valor(campos, ImportacaoCSVConstants.COL_NUMERO_NOTA_FISCAL), 100));
            patrimonio.setNumeroSerie(truncar(valor(campos, ImportacaoCSVConstants.COL_NUMERO_SERIE), 100));
            patrimonio.setFornecedor(truncar(valor(campos, ImportacaoCSVConstants.COL_FORNECEDOR), 255));

            // Marca, Modelo e Categoria
            String marca = valor(campos, ImportacaoCSVConstants.COL_MARCA);
            if (!marca.isEmpty())
                patrimonio.setMarca(truncar(marca, 255));
            String modelo = valor(campos, ImportacaoCSVConstants.COL_MODELO);
            if (!modelo.isEmpty())
                patrimonio.setModelo(truncar(modelo, 255));
            String categoria = valor(campos, ImportacaoCSVConstants.COL_CATEGORIA);
            if (!categoria.isEmpty())
                patrimonio.setCategoria(truncar(categoria, 50));

            // Normalizar estado de conservação para os valores corretos do sistema
            String estadoOriginal = valor(campos, ImportacaoCSVConstants.COL_ESTADO_CONSERVACAO);
            String estadoNormalizado = normalizarEstadoConservacao(estadoOriginal);
            patrimonio.setEstadoConservacao(truncar(estadoNormalizado, 50));

            // Datas
            // Datas (Parsing robusto para suportar formatos com e sem hora)
            String valDataEntrada = valor(campos, ImportacaoCSVConstants.COL_DATA_ENTRADA);
            String valDataCarga = valor(campos, ImportacaoCSVConstants.COL_DATA_CARGA);

            Date dataEntrada = null;
            if (!valDataEntrada.isEmpty() && !valDataEntrada.equals("-")) {
                dataEntrada = DateFormatUtils.parseAny(valDataEntrada);
            }

            Date dataCarga = null;
            if (!valDataCarga.isEmpty() && !valDataCarga.equals("-")) {
                dataCarga = DateFormatUtils.parseAny(valDataCarga);
            }

            // Regra de Negócio: Se não houver data de entrada, usar a data de carga do
            // arquivo (Data de Aquisição)
            if (dataEntrada == null && dataCarga != null) {
                dataEntrada = dataCarga;
            }

            if (dataEntrada != null) {
                patrimonio.setDataEntrada(new java.sql.Date(dataEntrada.getTime()));
            }

            if (dataCarga != null) {
                patrimonio.setDataCarga(new java.sql.Timestamp(dataCarga.getTime()));
            }

            // Responsável
            String cargaAtual = valor(campos, ImportacaoCSVConstants.COL_CARGA_ATUAL);
            String nomeResponsavel = extrairNomeResponsavel(cargaAtual);
            String setorResponsavel = valor(campos, ImportacaoCSVConstants.COL_SETOR_RESPONSAVEL);

            // Fallback: se o setor estiver vazio na coluna de setor, tentar extrair do
            // parênteses da Carga Atual
            if (setorResponsavel.isEmpty() && !cargaAtual.isEmpty()) {
                setorResponsavel = extrairSetorDaCargaAtual(cargaAtual);
            }

            // LOG DE DIAGNÓSTICO (Apenas se o setor for identificado)
            if (!setorResponsavel.isEmpty()) {
                logInfo("📦 Patr: " + patrimonio.getNumero() + " | Resp: " + nomeResponsavel + " | Setor: "
                        + setorResponsavel);
                // GARANTIR QUE O SETOR SEJA CRIADO, mesmo que não haja responsável
                obterOuCriarSetor(setorResponsavel, conn);
            }

            if (!nomeResponsavel.isEmpty()) {
                if (setorResponsavel.isEmpty()) {
                    logInfo("⚠️ Aviso: Responsável '" + nomeResponsavel + "' sem setor identificado.");
                }
                Responsavel responsavel = obterOuCriarResponsavel(nomeResponsavel, setorResponsavel, conn);
                if (responsavel != null) {
                    patrimonio.setIdResponsavel(responsavel.getId());
                }
            }

            // Sala
            String nomeSala = valor(campos, ImportacaoCSVConstants.COL_SALA);
            if (!nomeSala.isEmpty()) {
                Sala sala = obterOuCriarSala(nomeSala, setorResponsavel, conn);
                if (sala != null) {
                    patrimonio.setIdSala(sala.getIdSala());
                }
            }

        } catch (Exception e) {
            throw new RuntimeException("Erro ao preencher patrimônio: " + e.getMessage(), e);
        }
    }

    private String valor(String[] campos, int idx) {
        return (campos != null && idx >= 0 && idx < campos.length && campos[idx] != null) ? campos[idx].trim() : "";
    }

    private String extrairNomeResponsavel(String cargaAtual) {
        return ImportacaoPatrimonioNormalizer.extrairNomeResponsavel(cargaAtual);
    }

    private String extrairSetorDaCargaAtual(String cargaAtual) {
        return ImportacaoPatrimonioNormalizer.extrairSetorDaCargaAtual(cargaAtual);
    }

    private Responsavel obterOuCriarResponsavel(String nomeCompleto, String nomeSetor, Connection conn) {
        return entityResolver.obterOuCriarResponsavel(
                nomeCompleto, nomeSetor, conn, true,
                this::logInfo);
    }

    private Sala obterOuCriarSala(String nomeSala, String nomeSetor, Connection conn) {
        return entityResolver.obterOuCriarSala(nomeSala, nomeSetor, conn);
    }

    private Setor obterOuCriarSetor(String nomeSetor, Connection conn) {
        return entityResolver.obterOuCriarSetor(nomeSetor, conn);
    }

    private BigDecimal parseValorMonetario(String valor) {
        return ImportacaoPatrimonioNormalizer.parseValorMonetario(valor);
    }

    private String normalizarEstadoConservacao(String estadoOriginal) {
        return ImportacaoPatrimonioNormalizer.normalizarEstadoConservacao(
                estadoOriginal,
                progressCallback != null ? progressCallback::onInfo : null);
    }

    private void resetarContadores() {
        linhasProcessadas = 0;
        itensInseridos = 0;
        itensAtualizados = 0;
        erros = 0;
        listaErros.clear();
        entityResolver.clearCaches();
    }

    private Map<String, Integer> preCarregarPatrimonios() {
        return entityResolver.preCarregarPatrimonios(progressCallback != null ? progressCallback::onInfo : null);
    }

    private void preCarregarResponsaveis() {
        entityResolver.preCarregarResponsaveis(progressCallback != null ? progressCallback::onInfo : null);
    }

    private void preCarregarSalas() {
        entityResolver.preCarregarSalas(progressCallback != null ? progressCallback::onInfo : null);
    }

    private void preCarregarSetores() {
        entityResolver.preCarregarSetores(progressCallback != null ? progressCallback::onInfo : null);
    }

    private void registrarErro(String erro) {
        listaErros.add(erro);
        erros++;
        if (progressCallback != null) {
            progressCallback.onError(erro);
        }
    }

    private ImportacaoCSV.RelatorioImportacao gerarRelatorio() {
        return new ImportacaoCSV.RelatorioImportacao(
                linhasProcessadas,
                itensInseridos,
                itensAtualizados,
                erros,
                new ArrayList<>(listaErros));
    }

    /**
     * Constantes dos índices de coluna esperados, espelhando ImportacaoCSV.
     * Mantemos aqui para evitar acesso a membros privados.
     */
    public static class ImportacaoCSVConstants {
        public static final int COL_NUMERO = 1;
        public static final int COL_STATUS = 2;
        public static final int COL_ED = 3;
        public static final int COL_DESCRICAO = 4;
        public static final int COL_ROTULOS = 5;
        public static final int COL_CARGA_ATUAL = 6;
        public static final int COL_SETOR_RESPONSAVEL = 7;
        public static final int COL_CAMPUS = 8;
        public static final int COL_VALOR_AQUISICAO = 9;
        public static final int COL_VALOR_DEPRECIADO = 10;
        public static final int COL_NUMERO_NOTA_FISCAL = 11;
        public static final int COL_NUMERO_SERIE = 12;
        public static final int COL_DATA_ENTRADA = 13;
        public static final int COL_DATA_CARGA = 14;
        public static final int COL_FORNECEDOR = 15;
        public static final int COL_SALA = 16;
        public static final int COL_ESTADO_CONSERVACAO = 17;
        public static final int COL_MARCA = 18;
        public static final int COL_MODELO = 19;
        public static final int COL_CATEGORIA = 20;
    }
}
