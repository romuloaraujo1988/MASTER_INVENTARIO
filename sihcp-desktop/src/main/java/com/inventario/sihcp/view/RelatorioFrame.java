package com.inventario.sihcp.view;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.border.EmptyBorder;

import java.awt.*;
import java.awt.GridBagLayout;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.io.IOException;
import java.sql.SQLException;
// Formatação de datas centralizada em DateFormatUtils

import com.inventario.sihcp.util.DateFormatUtils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Date;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

import com.inventario.sihcp.model.Responsavel;
import com.inventario.sihcp.model.Setor;
import com.inventario.sihcp.model.Inventario;
import com.inventario.sihcp.model.Patrimonio;
import com.inventario.sihcp.model.Sala;
import com.inventario.sihcp.util.RelatorioExcelGenerator;
import com.inventario.sihcp.util.SoundNotification;
import com.inventario.sihcp.view.ui.ButtonStyleFactory;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

// === MVVM IMPORTS ===

import com.inventario.sihcp.presentation.viewmodel.RelatorioViewModel;
import com.inventario.sihcp.presentation.state.RelatorioState;

// === IMPORTS JFREECHART - FASE 2 ===

import com.inventario.sihcp.view.components.RelatorioChartsPanel;

/**
 * Tela para geração e visualização de relatórios
 */
public class RelatorioFrame extends JFrame {

    private static final Logger logger = LoggerFactory.getLogger(RelatorioFrame.class);

    // Componentes da interface
    private JComboBox<String> comboTipoRelatorio;
    private JSpinner spinnerDataInicio;
    private JSpinner spinnerDataFim;
    private JComboBox<String> comboSetor;
    private JComboBox<String> comboResponsavel;
    private JComboBox<String> comboStatus;
    private JComboBox<String> comboInventario;
    private JCheckBox checkIncluirImagens;
    private JCheckBox checkAgruparPorSetor;

    // === FILTROS INTELIGENTES AVANÇADOS - FASE 2 ===
    private JSpinner spinnerValorMinimo;
    private JSpinner spinnerValorMaximo;
    private JComboBox<String> comboSala;
    private JComboBox<String> comboEstadoConservacao;
    private JComboBox<String> comboOperadorLogico;
    private JCheckBox checkFiltrosAvancados;
    private JCheckBox checkExcluirSemValor;

    // === BUSCA EM TEMPO REAL - FASE 2 ===
    private JTextField campoBusca;
    private JButton btnLimparBusca;
    private JLabel labelResultadosBusca;

    // === COMPONENTES GRÁFICOS - FASE 2 ===
    private RelatorioChartsPanel chartsPanel;

    // === MVVM - ViewModel (substitui acesso direto aos DAOs) ===
    private final RelatorioViewModel viewModel = new RelatorioViewModel();

    // Utilitários
    private com.inventario.sihcp.dao.PatrimonioDAO patrimonioDAO; // Usado apenas para dados de exemplo
    private RelatorioExcelGenerator excelGenerator;

    private JTable tabelaPreview;
    private DefaultTableModel modeloTabela;
    private JTextArea areaResumo;

    private JButton btnGerar, btnExportar, btnImprimir, btnLimpar;
    private JButton btnExportarAtual, btnExportarGeral, btnExportarEstatisticas;
    private JProgressBar progressBar;
    private JLabel labelStatus;

    public RelatorioFrame() {
        super("Relatórios do Sistema");

        try {
            // === MVVM: ViewModel já inicializado na declaração ===

            // Utilitários (não são parte do MVVM)
            this.patrimonioDAO = new com.inventario.sihcp.dao.PatrimonioDAO(); // Apenas para dados de exemplo
            this.excelGenerator = new RelatorioExcelGenerator();

            // Inicializar componentes da interface
            initComponents();
            aplicarEstiloModerno();

            // === MVVM: Observar mudanças no ViewModel ===
            observarViewModel();

            // Carregar dados iniciais via ViewModel
            viewModel.carregarInventarios();
            viewModel.carregarSetores();
            viewModel.carregarResponsaveis();
            viewModel.carregarSalas();

            System.out.println("✅ RelatorioFrame inicializado com sucesso (MVVM)");

        } catch (Exception e) {
            logger.error("❌ Erro ao inicializar RelatorioFrame: {}", e.getMessage(), e);

            JOptionPane.showMessageDialog(null,
                    """
                    \u26a0\ufe0f ERRO AO INICIALIZAR RELAT\u00d3RIOS
                    
                    Erro: """ + e.getMessage() + "\n\n" +
                            "Por favor, use as seguintes alternativas:\n" +
                            "• Dashboard de Coleta (disponível no menu principal)\n" +
                            "• Exportação de dados via Excel nas telas de listagem",
                    "Erro - Relatórios",
                    JOptionPane.ERROR_MESSAGE);

            dispose();
        }
    }

    /**
     * === MVVM: Observer Pattern ===
     * Observa mudanças no ViewModel e atualiza a UI
     */
    private void observarViewModel() {
        viewModel.addPropertyChangeListener(evt -> {
            if ("state".equals(evt.getPropertyName())) {
                RelatorioState newState = (RelatorioState) evt.getNewValue();

                // Atualizar UI na thread do Swing
                SwingUtilities.invokeLater(() -> atualizarUI(newState));
            }
        });
    }

    /**
     * === MVVM: Atualização Centralizada da UI ===
     * Método único que atualiza a UI baseado no estado do ViewModel
     */
    private void atualizarUI(RelatorioState state) {
        if (state instanceof RelatorioState.Idle) {
            progressBar.setVisible(false);
            labelStatus.setText("✅ Pronto para gerar relatório");
            btnGerar.setEnabled(true);

        } else if (state instanceof RelatorioState.Loading) {
            progressBar.setVisible(true);
            progressBar.setIndeterminate(true);
            labelStatus.setText("⏳ Gerando relatório...");
            btnGerar.setEnabled(false);

        } else if (state instanceof RelatorioState.Success success) {
            progressBar.setVisible(false);
            btnGerar.setEnabled(true);
            btnExportar.setEnabled(true);
            btnImprimir.setEnabled(true);
            btnExportarAtual.setEnabled(true);
            btnExportarGeral.setEnabled(true);
            btnExportarEstatisticas.setEnabled(true);

            List<Map<String, Object>> dados = success.getDados();
            
            // === APLICAR FILTROS AVANÇADOS (se ativados) ===
            // Isso inclui filtro por sala, valor, estado de conservação, etc.
            List<Map<String, Object>> dadosFiltrados = aplicarFiltrosAvancados(dados);
            
            // Atualizar label de status com quantidade após filtros
            int totalOriginal = dados.size();
            int totalFiltrado = dadosFiltrados.size();
            if (checkFiltrosAvancados.isSelected() && totalOriginal != totalFiltrado) {
                labelStatus.setText("✅ Relatório gerado! " + totalFiltrado + " itens (filtrados de " + totalOriginal + ")");
            } else {
                labelStatus.setText("✅ Relatório gerado com sucesso! (" + totalFiltrado + " itens)");
            }
            
            if (dadosFiltrados.isEmpty()) {
                String tipoRelatorio = success.getTipoRelatorio();
                String mensagem = "Nenhum dado encontrado para os filtros selecionados.";

                // Mensagens específicas por tipo de relatório
                if (tipoRelatorio != null) {
                    switch (tipoRelatorio) {
                        case "Itens Não Coletados" -> mensagem = 
                            """
                            \u2705 Excelente! Todos os patrim\u00f4nios j\u00e1 foram coletados neste invent\u00e1rio.
                            
                            N\u00e3o h\u00e1 itens pendentes de coleta.""";
                        case "Itens Não Encontrados" -> mensagem = 
                            """
                            \u2705 \u00d3timo! Todos os patrim\u00f4nios foram encontrados durante a coleta.
                            
                            N\u00e3o h\u00e1 itens n\u00e3o localizados.""";
                        case "Itens Sem Plaqueta de Patrimônio" -> mensagem = 
                            "✅ Perfeito! Não há itens sem etiqueta registrados neste inventário.";
                        default -> { 
                            // Se filtros avançados estão ativos, informar que nenhum item passou nos filtros
                            if (checkFiltrosAvancados.isSelected() && totalOriginal > 0) {
                                mensagem = """
                                           Nenhum item encontrado com os filtros avan\u00e7ados selecionados.
                                           
                                           Total de itens antes do filtro: """ + totalOriginal + "\n" +
                                           "Tente ajustar os filtros de sala, valor ou estado de conservação.";
                            }
                        }
                    }
                }

                JOptionPane.showMessageDialog(this,
                        mensagem,
                        "Informação",
                        JOptionPane.INFORMATION_MESSAGE);
            } else {
                preencherTabelaComDados(dadosFiltrados);
                gerarResumoEstatistico(dadosFiltrados);
                atualizarGraficos();
                SoundNotification.playSound(SoundNotification.SoundType.SUCCESS);
            }

        } else if (state instanceof RelatorioState.Error error) {
            progressBar.setVisible(false);
            labelStatus.setText("❌ Erro ao gerar relatório");
            btnGerar.setEnabled(true);
            JOptionPane.showMessageDialog(this,
                    error.getMessage(),
                    "Erro",
                    JOptionPane.ERROR_MESSAGE);

        } else if (state instanceof RelatorioState.InventariosCarregados inventariosState) {
            preencherComboInventarios(inventariosState.getInventarios());

        } else if (state instanceof RelatorioState.SetoresCarregados setoresState) {
            preencherComboSetores(setoresState.getSetores());

        } else if (state instanceof RelatorioState.ResponsaveisCarregados responsaveisState) {
            preencherComboResponsaveis(responsaveisState.getResponsaveis());

        } else if (state instanceof RelatorioState.SalasCarregadas salasState) {
            preencherComboSalas(salasState.getSalas());
        }
    }

    private void initComponents() {
        setLayout(new BorderLayout());

        // Painel superior com filtros
        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        // Painel central com abas
        JTabbedPane abas = new JTabbedPane();

        // Aba Preview
        JPanel abaPreview = criarAbaPreview();
        abas.addTab("Preview", abaPreview);

        // Aba Resumo
        JPanel abaResumo = criarAbaResumo();
        abas.addTab("Resumo", abaResumo);

        // === ABA GRÁFICOS - FASE 2 ===
        JPanel abaGraficos = criarAbaGraficos();
        abas.addTab("Gráficos", abaGraficos);

        add(abas, BorderLayout.CENTER);

        // Painel inferior com botões e status
        JPanel painelInferior = criarPainelInferior();
        add(painelInferior, BorderLayout.SOUTH);

        // Configurar eventos
        configurarEventos();

        // Aplicar filtros iniciais baseado no tipo de relatório selecionado
        // (chamado após todos os componentes serem criados)
        atualizarFiltros();

        setSize(1400, 750);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    private JPanel criarPainelFiltros() {
        JPanel painelPrincipal = new JPanel(new BorderLayout());
        painelPrincipal.setBackground(Color.WHITE);
        painelPrincipal.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createLineBorder(new Color(200, 200, 200), 1),
                        "Filtros do Relatório",
                        0, 0,
                        new Font(Font.SANS_SERIF, Font.BOLD, 12),
                        new Color(60, 60, 60)),
                new EmptyBorder(10, 15, 15, 15)));

        // Criar painéis organizados
        JPanel painelSuperior = new JPanel(new BorderLayout());
        painelSuperior.setBackground(Color.WHITE);

        painelSuperior.add(criarPainelFiltrosBasicos(), BorderLayout.NORTH);
        painelSuperior.add(criarPainelSelecao(), BorderLayout.CENTER);

        JPanel painelInferior = new JPanel(new BorderLayout());
        painelInferior.setBackground(Color.WHITE);

        painelInferior.add(criarPainelOpcoes(), BorderLayout.NORTH);
        painelInferior.add(criarPainelFiltrosAvancados(), BorderLayout.CENTER);

        painelPrincipal.add(painelSuperior, BorderLayout.NORTH);
        painelPrincipal.add(painelInferior, BorderLayout.CENTER);

        return painelPrincipal;
    }

    private JPanel criarPainelFiltrosBasicos() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Filtros Básicos"));

        // Tipo de relatório - DESTAQUE PRINCIPAL
        JLabel labelTipo = new JLabel("Tipo de Relatório:");
        labelTipo.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        labelTipo.setForeground(new Color(0, 100, 200));
        painel.add(labelTipo);

        comboTipoRelatorio = new JComboBox<>(new String[] {
                "Relatório Geral de Patrimônio",
                "Itens Encontrados",
                "Itens Não Encontrados",
                "Itens Sem Plaqueta de Patrimônio",
                "Relatório por Responsável",
                "Itens Não Coletados",
                "Relatório de Divergências",
                "Estatísticas do Inventário",
                "--- RELATÓRIOS POR SALA ---",
                "Relatório de Coletas por Sala",
                "Estatísticas de Coletas por Sala",
                "--- RELATÓRIOS AVANÇADOS ---",
                "Relatório Avançado por Setor",
                "Relatório Avançado por Responsável",
                "Relatório Avançado por Período",
                "Estatísticas Avançadas por Setor",
                "Relatório Consolidado Executivo"
        });
        comboTipoRelatorio.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        comboTipoRelatorio.setPreferredSize(new Dimension(300, 30));
        comboTipoRelatorio.setBackground(new Color(240, 248, 255));
        comboTipoRelatorio.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0, 100, 200), 2),
                BorderFactory.createEmptyBorder(2, 5, 2, 5)));
        painel.add(comboTipoRelatorio);

        // Spinners de data criados mas não exibidos (mantidos para compatibilidade com código existente)
        spinnerDataInicio = new JSpinner(new SpinnerDateModel());
        spinnerDataFim = new JSpinner(new SpinnerDateModel());
        spinnerDataFim.setValue(new Date());

        return painel;
    }

    private JPanel criarPainelSelecao() {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Seleção"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Setor
        gbc.gridx = 0;
        gbc.gridy = 0;
        painel.add(new JLabel("Setor:"), gbc);

        gbc.gridx = 1;
        comboSetor = new JComboBox<>();
        comboSetor.setPreferredSize(new Dimension(200, 25));
        painel.add(comboSetor, gbc);

        // Responsável
        gbc.gridx = 2;
        painel.add(new JLabel("Responsável:"), gbc);

        gbc.gridx = 3;
        comboResponsavel = new JComboBox<>();
        comboResponsavel.setPreferredSize(new Dimension(200, 25));
        painel.add(comboResponsavel, gbc);

        // Inventário - DESTAQUE ESPECIAL
        gbc.gridx = 0;
        gbc.gridy = 1;
        JLabel labelInventario = new JLabel("Inventário:");
        labelInventario.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        labelInventario.setForeground(new Color(200, 0, 0));
        painel.add(labelInventario, gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 3;
        comboInventario = new JComboBox<>();
        comboInventario.setPreferredSize(new Dimension(400, 30));
        comboInventario.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        comboInventario.setBackground(new Color(255, 248, 248));
        comboInventario.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(200, 0, 0), 2),
                BorderFactory.createEmptyBorder(2, 5, 2, 5)));
        painel.add(comboInventario, gbc);
        viewModel.carregarInventarios();

        // Reset gridwidth
        gbc.gridwidth = 1;

        // Situação
        gbc.gridx = 0;
        gbc.gridy = 2;
        painel.add(new JLabel("Situação:"), gbc);

        gbc.gridx = 1;
        comboStatus = new JComboBox<>(new String[] {
                "Todos", "Encontrado", "Não Encontrado", "Não Coletado"
        });
        comboStatus.setPreferredSize(new Dimension(150, 25));
        painel.add(comboStatus, gbc);

        return painel;
    }

    private JPanel criarPainelOpcoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Opções"));

        // Incluir imagens no relatório
        checkIncluirImagens = new JCheckBox("Incluir imagens no relatório");
        checkIncluirImagens.setBackground(Color.WHITE);
        checkIncluirImagens.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        painel.add(checkIncluirImagens);

        // Agrupar por setor
        checkAgruparPorSetor = new JCheckBox("Agrupar por setor");
        checkAgruparPorSetor.setBackground(Color.WHITE);
        checkAgruparPorSetor.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        painel.add(checkAgruparPorSetor);

        return painel;
    }

    private JPanel criarPainelFiltrosAvancados() {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Filtros Avançados"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Primeira linha - Filtros de Valor
        gbc.gridx = 0;
        gbc.gridy = 0;
        painel.add(new JLabel("Valor Mínimo (R$):"), gbc);

        gbc.gridx = 1;
        spinnerValorMinimo = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 999999999.0, 100.0));
        JSpinner.NumberEditor editorMin = new JSpinner.NumberEditor(spinnerValorMinimo, "#,##0.00");
        spinnerValorMinimo.setEditor(editorMin);
        spinnerValorMinimo.setPreferredSize(new Dimension(120, 25));
        painel.add(spinnerValorMinimo, gbc);

        gbc.gridx = 2;
        painel.add(new JLabel("Valor Máximo (R$):"), gbc);

        gbc.gridx = 3;
        spinnerValorMaximo = new JSpinner(new SpinnerNumberModel(999999999.0, 0.0, 999999999.0, 100.0));
        JSpinner.NumberEditor editorMax = new JSpinner.NumberEditor(spinnerValorMaximo, "#,##0.00");
        spinnerValorMaximo.setEditor(editorMax);
        spinnerValorMaximo.setPreferredSize(new Dimension(120, 25));
        painel.add(spinnerValorMaximo, gbc);

        // Segunda linha - Filtros de Localização e Estado
        gbc.gridx = 0;
        gbc.gridy = 1;
        painel.add(new JLabel("Sala:"), gbc);

        gbc.gridx = 1;
        comboSala = new JComboBox<>();
        comboSala.setPreferredSize(new Dimension(150, 25));
        painel.add(comboSala, gbc);

        gbc.gridx = 2;
        painel.add(new JLabel("Estado de Conservação:"), gbc);

        gbc.gridx = 3;
        comboEstadoConservacao = new JComboBox<>(new String[] {
                "Todos", "BOM", "REGULAR", "RUIM", "PÉSSIMO", "NOVO", "USADO"
        });
        comboEstadoConservacao.setPreferredSize(new Dimension(150, 25));
        painel.add(comboEstadoConservacao, gbc);

        // Terceira linha - Checkboxes de filtros avançados
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        checkFiltrosAvancados = new JCheckBox("Ativar filtros avançados");
        checkFiltrosAvancados.setBackground(Color.WHITE);
        checkFiltrosAvancados.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        painel.add(checkFiltrosAvancados, gbc);

        // Operador lógico e excluir sem valor
        gbc.gridx = 2;
        gbc.gridwidth = 1;
        painel.add(new JLabel("Operador:"), gbc);

        gbc.gridx = 3;
        comboOperadorLogico = new JComboBox<>(new String[] { "E (AND)", "OU (OR)" });
        comboOperadorLogico.setPreferredSize(new Dimension(100, 25));
        painel.add(comboOperadorLogico, gbc);

        // Quarta linha - Checkbox adicional
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        checkExcluirSemValor = new JCheckBox("Excluir itens sem valor");
        checkExcluirSemValor.setBackground(Color.WHITE);
        checkExcluirSemValor.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        painel.add(checkExcluirSemValor, gbc);

        // Inicializar filtros avançados desabilitados
        spinnerValorMinimo.setEnabled(false);
        spinnerValorMaximo.setEnabled(false);
        comboSala.setEnabled(false);
        comboEstadoConservacao.setEnabled(false);
        comboOperadorLogico.setEnabled(false);
        checkExcluirSemValor.setEnabled(false);

        // Carregar dados via ViewModel
        viewModel.carregarSetores();
        viewModel.carregarResponsaveis();
        viewModel.carregarSalas();

        return painel;
    }

    // Lista para armazenar os inventários carregados
    private List<Inventario> inventariosCarregados = new ArrayList<>();

    /**
     * Obtém o ID do inventário selecionado no combo
     * 
     * @return ID do inventário selecionado ou -1 se nenhum estiver selecionado
     */
    private int obterIdInventarioSelecionado() {
        int selectedIndex = comboInventario.getSelectedIndex();

        // Se lista vazia ou nenhum item selecionado
        if (selectedIndex < 0 || inventariosCarregados.isEmpty()) {
            return -1;
        }

        // Verificar se o item selecionado é uma mensagem de erro
        String selectedItem = (String) comboInventario.getSelectedItem();
        if (selectedItem != null && selectedItem.contains("Nenhum inventário disponível")) {
            return -1;
        }

        // Se há apenas um inventário (seleção automática)
        if (inventariosCarregados.size() == 1 && selectedIndex == 0) {
            return inventariosCarregados.get(0).getId();
        }

        // Se há múltiplos inventários e "Selecione..." está selecionado
        if (selectedIndex == 0 && selectedItem != null && selectedItem.contains("Selecione")) {
            return -1;
        }

        // Calcular índice correto
        int inventarioIndex = inventariosCarregados.size() == 1 ? 0 : selectedIndex - 1;

        if (inventarioIndex >= 0 && inventarioIndex < inventariosCarregados.size()) {
            return inventariosCarregados.get(inventarioIndex).getId();
        }

        return -1;
    }

    /**
     * === MVVM: Atualiza responsáveis por setor ===
     * Delega para ViewModel
     */
    private void atualizarResponsaveisPorSetor(String nomeSetor) {
        if (nomeSetor != null && !"Todos".equals(nomeSetor)) {
            // Buscar ID do setor pelo nome
            RelatorioState state = viewModel.getState();
            if (state instanceof RelatorioState.SetoresCarregados setoresState) {
                List<Setor> setores = setoresState.getSetores();
                for (Setor setor : setores) {
                    if (setor.getNome().equals(nomeSetor)) {
                        viewModel.carregarResponsaveisPorSetor(setor.getId());
                        return;
                    }
                }
            }
        }
        // Se não encontrou setor ou é "Todos", carregar todos
        viewModel.carregarResponsaveis();
    }

    private JPanel criarAbaPreview() {
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBackground(new Color(245, 245, 245));
        painel.setBorder(new EmptyBorder(10, 10, 10, 10));

        // === PAINEL DE BUSCA EM TEMPO REAL - FASE 2 ===
        JPanel painelBusca = new JPanel(new FlowLayout(FlowLayout.LEFT));
        painelBusca.setBackground(new Color(245, 245, 245));

        JLabel labelBusca = new JLabel("Buscar na tabela:");
        labelBusca.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        painelBusca.add(labelBusca);

        campoBusca = new JTextField(30);
        campoBusca.setToolTipText("Digite para filtrar os resultados em tempo real");
        campoBusca.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        painelBusca.add(campoBusca);

        btnLimparBusca = ButtonStyleFactory.createSecondaryButton("Limpar");
        btnLimparBusca.setToolTipText("Limpar campo de busca");
        btnLimparBusca.setPreferredSize(new Dimension(70, 25));
        painelBusca.add(btnLimparBusca);

        labelResultadosBusca = new JLabel("0 resultados");
        labelResultadosBusca.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 11));
        labelResultadosBusca.setForeground(new Color(100, 100, 100));
        painelBusca.add(labelResultadosBusca);

        painel.add(painelBusca, BorderLayout.NORTH);

        // Tabela de preview
        String[] colunas = { "Número", "Descrição", "Local Cadastrado", "Local Encontrado", "Responsável", "Estado", "Data Coleta" };
        modeloTabela = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaPreview = new JTable(modeloTabela);
        tabelaPreview.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabelaPreview.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);

        JScrollPane scrollTabela = new JScrollPane(tabelaPreview);
        scrollTabela.setBackground(Color.WHITE);
        scrollTabela.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createLineBorder(new Color(200, 200, 200), 1),
                        "Preview dos Dados",
                        0, 0,
                        new Font(Font.SANS_SERIF, Font.BOLD, 12),
                        new Color(60, 60, 60)),
                new EmptyBorder(5, 5, 5, 5)));
        painel.add(scrollTabela, BorderLayout.CENTER);

        return painel;
    }

    private JPanel criarAbaResumo() {
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBackground(new Color(245, 245, 245));
        painel.setBorder(new EmptyBorder(10, 10, 10, 10));

        areaResumo = new JTextArea();
        areaResumo.setEditable(false);
        areaResumo.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        areaResumo.setBackground(new Color(248, 249, 250));
        areaResumo.setForeground(new Color(60, 60, 60));
        areaResumo.setBorder(new EmptyBorder(15, 15, 15, 15));
        areaResumo.setText(
                "Nenhum relatório gerado ainda.\n\nSelecione os filtros e clique em 'Gerar Relatório' para visualizar o resumo.");

        JScrollPane scrollResumo = new JScrollPane(areaResumo);
        scrollResumo.setBackground(Color.WHITE);
        scrollResumo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createLineBorder(new Color(200, 200, 200), 1),
                        "Resumo Estatístico",
                        0, 0,
                        new Font(Font.SANS_SERIF, Font.BOLD, 12),
                        new Color(60, 60, 60)),
                new EmptyBorder(5, 5, 5, 5)));
        painel.add(scrollResumo, BorderLayout.CENTER);

        return painel;
    }

    // === MÉTODO CRIAR ABA GRÁFICOS ===
    private JPanel criarAbaGraficos() {
        chartsPanel = new RelatorioChartsPanel(() -> modeloTabela);
        return chartsPanel;
    }

    private JPanel criarPainelInferior() {
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBackground(new Color(245, 245, 245));
        painel.setBorder(new EmptyBorder(10, 10, 10, 10));

        // Painel principal com layout horizontal
        JPanel painelPrincipal = new JPanel(new BorderLayout());
        painelPrincipal.setBackground(Color.WHITE);
        painelPrincipal.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createLineBorder(new Color(200, 200, 200), 1),
                        "Ações e Controles",
                        0, 0,
                        new Font(Font.SANS_SERIF, Font.BOLD, 12),
                        new Color(60, 60, 60)),
                new EmptyBorder(15, 20, 15, 20)));

        // === PAINEL ESQUERDO - AÇÕES PRINCIPAIS ===
        JPanel painelAcoesPrincipais = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        painelAcoesPrincipais.setBackground(Color.WHITE);
        painelAcoesPrincipais.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(0, 100, 200), 1),
                "Ações Principais",
                0, 0,
                new Font(Font.SANS_SERIF, Font.BOLD, 11),
                new Color(0, 100, 200)));

        btnGerar = ButtonStyleFactory.createPrimaryButton("📊 Gerar Relatório");
        btnGerar.setPreferredSize(new Dimension(160, 40));
        btnGerar.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 11));

        btnLimpar = ButtonStyleFactory.createWarningButton("🗑️ Limpar");
        btnLimpar.setPreferredSize(new Dimension(120, 40));
        btnLimpar.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 11));

        painelAcoesPrincipais.add(btnGerar);
        painelAcoesPrincipais.add(btnLimpar);

        // === PAINEL CENTRO - EXPORTAÇÃO E IMPRESSÃO ===
        JPanel painelExportacao = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        painelExportacao.setBackground(Color.WHITE);
        painelExportacao.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(0, 150, 0), 1),
                "Exportação e Impressão",
                0, 0,
                new Font(Font.SANS_SERIF, Font.BOLD, 11),
                new Color(0, 150, 0)));

        btnExportar = ButtonStyleFactory.createSecondaryButton("📄 PDF");
        btnExportar.setEnabled(false);
        btnExportar.setPreferredSize(new Dimension(100, 35));
        btnExportar.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 10));

        btnImprimir = ButtonStyleFactory.createSecondaryButton("🖨️ Imprimir");
        btnImprimir.setEnabled(false);
        btnImprimir.setPreferredSize(new Dimension(110, 35));
        btnImprimir.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 10));

        btnExportarAtual = ButtonStyleFactory.createInfoButton("📊 Excel Atual");
        btnExportarAtual.setPreferredSize(new Dimension(120, 35));
        btnExportarAtual.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 10));
        btnExportarAtual.setEnabled(false); // Inicialmente desabilitado
        btnExportarAtual.addActionListener(e -> exportarRelatorioAtual());

        btnExportarGeral = ButtonStyleFactory.createInfoButton("📋 Excel Geral");
        btnExportarGeral.setPreferredSize(new Dimension(120, 35));
        btnExportarGeral.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 10));
        btnExportarGeral.setEnabled(false); // Inicialmente desabilitado
        btnExportarGeral.addActionListener(e -> exportarRelatorioGeral());

        painelExportacao.add(btnExportar);
        painelExportacao.add(btnImprimir);
        painelExportacao.add(new JSeparator(SwingConstants.VERTICAL));
        painelExportacao.add(btnExportarAtual);
        painelExportacao.add(btnExportarGeral);

        // === PAINEL DIREITO - ESTATÍSTICAS ===
        JPanel painelEstatisticas = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 10));
        painelEstatisticas.setBackground(Color.WHITE);
        painelEstatisticas.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(150, 0, 150), 1),
                "Estatísticas",
                0, 0,
                new Font(Font.SANS_SERIF, Font.BOLD, 11),
                new Color(150, 0, 150)));

        btnExportarEstatisticas = ButtonStyleFactory.createInfoButton("📈 Estatísticas");
        btnExportarEstatisticas.setPreferredSize(new Dimension(130, 40));
        btnExportarEstatisticas.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 10));
        btnExportarEstatisticas.setEnabled(false); // Inicialmente desabilitado
        btnExportarEstatisticas.addActionListener(e -> exportarEstatisticas());

        painelEstatisticas.add(btnExportarEstatisticas);

        // Organizar painéis horizontalmente
        painelPrincipal.add(painelAcoesPrincipais, BorderLayout.WEST);
        painelPrincipal.add(painelExportacao, BorderLayout.CENTER);
        painelPrincipal.add(painelEstatisticas, BorderLayout.EAST);

        // === PAINEL DE STATUS ===
        JPanel painelStatus = new JPanel(new BorderLayout());
        painelStatus.setBackground(new Color(248, 249, 250));
        painelStatus.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(220, 220, 220)),
                new EmptyBorder(8, 15, 8, 15)));

        labelStatus = new JLabel("✅ Pronto para gerar relatório");
        labelStatus.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        labelStatus.setForeground(new Color(60, 60, 60));

        progressBar = new JProgressBar();
        progressBar.setStringPainted(true);
        progressBar.setString("Aguardando...");
        progressBar.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        progressBar.setForeground(new Color(0, 120, 215));
        progressBar.setBackground(Color.WHITE);
        progressBar.setBorder(BorderFactory.createLineBorder(new Color(200, 200, 200), 1));
        progressBar.setVisible(false);

        JPanel statusContainer = new JPanel(new BorderLayout(10, 0));
        statusContainer.setBackground(new Color(248, 249, 250));
        statusContainer.add(labelStatus, BorderLayout.WEST);
        statusContainer.add(progressBar, BorderLayout.CENTER);

        painelStatus.add(statusContainer, BorderLayout.CENTER);

        // Montagem final
        painel.add(painelPrincipal, BorderLayout.CENTER);
        painel.add(painelStatus, BorderLayout.SOUTH);

        return painel;
    }

    private void configurarEventos() {
        // === MVVM: Delegar ações para ViewModel ===
        btnGerar.addActionListener(e -> gerarRelatorio());
        btnExportar.addActionListener(e -> exportarPDF());
        btnImprimir.addActionListener(e -> imprimirRelatorio());
        btnLimpar.addActionListener(e -> limparRelatorio());

        comboTipoRelatorio.addActionListener(e -> atualizarFiltros());

        // Atualizar status quando inventário for alterado
        comboInventario.addActionListener(e -> atualizarFiltros());

        // Atualizar responsáveis quando o setor for alterado
        comboSetor.addActionListener(e -> {
            String setorSelecionado = (String) comboSetor.getSelectedItem();
            if (setorSelecionado != null && !"Todos".equals(setorSelecionado)) {
                atualizarResponsaveisPorSetor(setorSelecionado);
            } else {
                viewModel.carregarResponsaveis();
            }
        });

        // === LISTENERS DOS FILTROS AVANÇADOS - FASE 2 ===

        // Listener para habilitar/desabilitar filtros avançados
        checkFiltrosAvancados.addActionListener(e -> {
            boolean habilitado = checkFiltrosAvancados.isSelected();
            spinnerValorMinimo.setEnabled(habilitado);
            spinnerValorMaximo.setEnabled(habilitado);
            comboSala.setEnabled(habilitado);
            comboEstadoConservacao.setEnabled(habilitado);
            comboOperadorLogico.setEnabled(habilitado);
            checkExcluirSemValor.setEnabled(habilitado);

            if (habilitado) {
                labelStatus.setText("Filtros avançados habilitados");
            } else {
                labelStatus.setText("Filtros avançados desabilitados");
            }
        });

        // Listener para validar valores mínimo e máximo
        spinnerValorMinimo.addChangeListener(e -> {
            Double valorMin = (Double) spinnerValorMinimo.getValue();
            Double valorMax = (Double) spinnerValorMaximo.getValue();
            if (valorMin != null && valorMax != null && valorMin > valorMax) {
                spinnerValorMaximo.setValue(valorMin);
                labelStatus.setText("Valor máximo ajustado automaticamente");
            }
        });

        spinnerValorMaximo.addChangeListener(e -> {
            Double valorMin = (Double) spinnerValorMinimo.getValue();
            Double valorMax = (Double) spinnerValorMaximo.getValue();
            if (valorMin != null && valorMax != null && valorMax < valorMin) {
                spinnerValorMinimo.setValue(valorMax);
                labelStatus.setText("Valor mínimo ajustado automaticamente");
            }
        });

        // Listener para atualizar status quando filtros são alterados
        comboSala.addActionListener(e -> {
            if (checkFiltrosAvancados.isSelected()) {
                String sala = (String) comboSala.getSelectedItem();
                if (sala != null && !"Todas as Salas".equals(sala)) {
                    labelStatus.setText("Filtro de sala aplicado: " + sala);
                }
            }
        });

        comboEstadoConservacao.addActionListener(e -> {
            if (checkFiltrosAvancados.isSelected()) {
                String estado = (String) comboEstadoConservacao.getSelectedItem();
                if (estado != null && !"Todos".equals(estado)) {
                    labelStatus.setText("Filtro de conservação aplicado: " + estado);
                }
            }
        });

        // === LISTENERS PARA BUSCA EM TEMPO REAL - FASE 2 ===
        campoBusca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                filtrarTabelaEmTempoReal();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                filtrarTabelaEmTempoReal();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                filtrarTabelaEmTempoReal();
            }
        });

        btnLimparBusca.addActionListener(e -> {
            campoBusca.setText("");
            filtrarTabelaEmTempoReal();
        });
    }

    /**
     * === MVVM: Método refatorado ===
     * View apenas coleta dados e delega para ViewModel
     * Reduzido de ~300 linhas para ~20 linhas!
     */
    private void gerarRelatorio() {
        // Coletar dados da UI
        String tipoRelatorio = (String) comboTipoRelatorio.getSelectedItem();
        Date dataInicio = (Date) spinnerDataInicio.getValue();
        Date dataFim = (Date) spinnerDataFim.getValue();
        String setor = (String) comboSetor.getSelectedItem();
        String responsavel = (String) comboResponsavel.getSelectedItem();
        String status = (String) comboStatus.getSelectedItem();
        
        // Coletar filtro de sala (usado em relatórios por sala e filtros avançados)
        String sala = (String) comboSala.getSelectedItem();

        // Validar filtros obrigatórios (validação de UI apenas)
        if (!validarFiltrosRelatoriosAvancados(tipoRelatorio, setor, responsavel, dataInicio, dataFim)) {
            return;
        }

        // Obter ID do inventário
        int idInventario = obterIdInventarioSelecionado();

        // === MVVM: Delegar para ViewModel em background ===
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                // === MVVM: ViewModel faz todo o trabalho (agora com filtro de sala) ===
                viewModel.gerarRelatorio(tipoRelatorio, idInventario, setor, responsavel, dataInicio, dataFim, status, sala);
                return null;
            }

            @Override
            protected void done() {
                // Nada a fazer aqui - atualizarUI() será chamado automaticamente
                // via PropertyChangeListener quando o ViewModel mudar o estado
            }
        };
        worker.execute();
    }

    /**
     * === MÉTODO DOS FILTROS AVANÇADOS - FASE 2 ===
     * Aplica filtros avançados aos dados do relatório
     * Filtros disponíveis: sala, valor mínimo/máximo, estado de conservação
     * 
     * CORREÇÃO 11/12/2025: Método agora é chamado automaticamente após receber dados do ViewModel
     */
    private List<Map<String, Object>> aplicarFiltrosAvancados(List<Map<String, Object>> dados) {
        var criteria = new com.inventario.sihcp.service.RelatorioFiltroEngine.FiltroCriteria(
                (String) comboStatus.getSelectedItem(),
                checkFiltrosAvancados.isSelected(),
                (Double) spinnerValorMinimo.getValue(),
                (Double) spinnerValorMaximo.getValue(),
                (String) comboSala.getSelectedItem(),
                (String) comboEstadoConservacao.getSelectedItem(),
                checkExcluirSemValor.isSelected());
        return com.inventario.sihcp.service.RelatorioFiltroEngine.aplicarFiltros(dados, criteria);
    }

    // === MÉTODO PARA BUSCA EM TEMPO REAL - FASE 2 ===
    private void filtrarTabelaEmTempoReal() {
        String textoBusca = campoBusca.getText().toLowerCase().trim();

        try {
            // Garantir que a tabela tenha um TableRowSorter
            javax.swing.table.TableRowSorter<DefaultTableModel> sorter;
            javax.swing.RowSorter<? extends javax.swing.table.TableModel> existingSorter = tabelaPreview.getRowSorter();

            if (existingSorter instanceof javax.swing.table.TableRowSorter<?> existingTableSorter) {
                // Verificar se o modelo é compatível antes de fazer o cast
                @SuppressWarnings("unchecked")
                javax.swing.table.TableRowSorter<DefaultTableModel> typedSorter = (javax.swing.table.TableRowSorter<DefaultTableModel>) existingTableSorter;
                sorter = typedSorter;
            } else {
                sorter = new javax.swing.table.TableRowSorter<>(modeloTabela);
                tabelaPreview.setRowSorter(sorter);
            }

            if (textoBusca.isEmpty()) {
                // Se não há texto de busca, remove o filtro
                sorter.setRowFilter(null);
                labelResultadosBusca.setText(modeloTabela.getRowCount() + " resultados");
                return;
            }

            // Criar um filtro personalizado
            javax.swing.RowFilter<DefaultTableModel, Object> filtro = new javax.swing.RowFilter<DefaultTableModel, Object>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Object> entry) {
                    // Verifica se alguma coluna contém o texto de busca
                    for (int i = 0; i < entry.getValueCount(); i++) {
                        Object valor = entry.getValue(i);
                        if (valor != null && valor.toString().toLowerCase().contains(textoBusca)) {
                            return true;
                        }
                    }
                    return false;
                }
            };

            // Aplicar o filtro
            sorter.setRowFilter(filtro);

            // Atualizar contador de resultados
            int resultados = tabelaPreview.getRowCount();
            labelResultadosBusca.setText(resultados + " resultado" + (resultados != 1 ? "s" : ""));

        } catch (Exception e) {
            logger.error("Erro ao filtrar tabela: {}", e.getMessage(), e);
            labelResultadosBusca.setText("Erro na busca");
        }
    }

    private void atualizarGraficos() {
        if (chartsPanel != null) {
            chartsPanel.atualizarGraficos();
        }
    }

    private void preencherTabelaComDados(List<Map<String, Object>> dados) {
        // Limpar dados anteriores
        modeloTabela.setRowCount(0);

        if (dados == null || dados.isEmpty()) {
            preencherDadosExemplo();
            return;
        }

        // Preencher com dados reais
        for (Map<String, Object> linha : dados) {
            Object[] row = new Object[7];

            // Mapear campos com base nos aliases retornados pelas consultas SQL
            row[0] = linha.get("Número Patrimônio") != null ? linha.get("Número Patrimônio")
                    : linha.get("numero") != null ? linha.get("numero") : linha.get("patrimonio");
            row[1] = linha.get("Descrição") != null ? linha.get("Descrição") : linha.get("descricao");
            
            // Local Cadastrado (Sala)
            row[2] = linha.get("Sala") != null ? linha.get("Sala")
                    : linha.get("sala") != null ? linha.get("sala")
                    : linha.get("Localização Cadastrada") != null ? linha.get("Localização Cadastrada") : "N/A";

            // Local Encontrado (Localização Encontrada)
            row[3] = linha.get("Localização Encontrada") != null ? linha.get("Localização Encontrada")
                    : linha.get("localizacao") != null ? linha.get("localizacao") : "N/A";

            // Responsável
            row[4] = linha.get("Responsável") != null ? linha.get("Responsável") : linha.get("responsavel");

            // Estado de Conservação
            row[5] = linha.get("Estado") != null ? linha.get("Estado")
                    : linha.get("Estado Encontrado") != null ? linha.get("Estado Encontrado")
                    : linha.get("estado_conservacao") != null ? linha.get("estado_conservacao") : "Bom";

            // Data da Coleta
            Object dataColeta = linha.get("Data Coleta") != null ? linha.get("Data Coleta")
                    : linha.get("data_coleta") != null ? linha.get("data_coleta") : "";
            row[6] = dataColeta != null ? dataColeta.toString() : "";

            modeloTabela.addRow(row);
        }
    }

    private void preencherDadosExemplo() {
        // Limpar dados anteriores
        modeloTabela.setRowCount(0);

        try {
            // Buscar dados reais do banco de dados
            List<Patrimonio> patrimonios = patrimonioDAO.findAll();

            // === MVVM: Obter dados do ViewModel ao invés de DAOs ===
            List<Responsavel> todosResponsaveis = new ArrayList<>();
            List<Setor> todosSetores = new ArrayList<>();

            RelatorioState state = viewModel.getState();
            if (state instanceof RelatorioState.ResponsaveisCarregados responsaveisState) {
                todosResponsaveis = responsaveisState.getResponsaveis();
            }
            if (state instanceof RelatorioState.SetoresCarregados setoresState) {
                todosSetores = setoresState.getSetores();
            }

            // Se não estiverem carregados, carregar agora
            if (todosResponsaveis.isEmpty()) {
                viewModel.carregarResponsaveis();
                // Aguardar um pouco para carregar
                Thread.sleep(100);
                state = viewModel.getState();
                if (state instanceof RelatorioState.ResponsaveisCarregados responsaveisState) {
                    todosResponsaveis = responsaveisState.getResponsaveis();
                }
            }
            if (todosSetores.isEmpty()) {
                viewModel.carregarSetores();
                Thread.sleep(100);
                state = viewModel.getState();
                if (state instanceof RelatorioState.SetoresCarregados setoresState) {
                    todosSetores = setoresState.getSetores();
                }
            }

            // Criar mapas para busca rápida
            Map<String, Responsavel> mapaResponsaveis = new HashMap<>();
            Map<Integer, Setor> mapaSetores = new HashMap<>();

            // Verificar se todosResponsaveis não é null antes de iterar
            if (todosResponsaveis != null) {
                for (Responsavel resp : todosResponsaveis) {
                    if (resp != null && resp.getNome() != null) {
                        mapaResponsaveis.put(resp.getNome(), resp);
                    }
                }
            }

            for (Setor setor : todosSetores) {
                mapaSetores.put(setor.getId(), setor);
            }

            // Formatador de moeda
            NumberFormat formatoMoeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

            System.out.println("Iniciando processamento de " + patrimonios.size() + " patrimônios...");
            int contador = 0;

            for (Patrimonio patrimonio : patrimonios) {
                contador++;
                if (contador % 100 == 0) {
                    System.out.println("Processados " + contador + " de " + patrimonios.size() + " patrimônios...");
                }
                Object[] linha = new Object[8];

                linha[0] = patrimonio.getNumero() != null ? patrimonio.getNumero() : "N/A";
                linha[1] = patrimonio.getDescricao() != null ? patrimonio.getDescricao() : "Sem descrição";

                // Usar informação da sala onde o patrimônio está localizado
                String sala;
                if (patrimonio.getNomeSala() != null && !patrimonio.getNomeSala().trim().isEmpty()) {
                    sala = patrimonio.getNomeSala();
                } else {
                    sala = "N/A";
                }
                linha[2] = sala;

                // A coluna "Quantidade" deve mostrar o estado de conservação do item
                String estadoConservacao = "Bom"; // Valor padrão
                if (patrimonio.getEstadoConservacao() != null && !patrimonio.getEstadoConservacao().trim().isEmpty()) {
                    estadoConservacao = patrimonio.getEstadoConservacao();
                }
                linha[3] = estadoConservacao;

                // Buscar setor através do responsável usando os mapas
                String nomeSetor = "N/A";
                if (patrimonio.getNomeResponsavel() != null) {
                    try {
                        Responsavel responsavel = mapaResponsaveis.get(patrimonio.getNomeResponsavel());
                        if (responsavel != null && responsavel.getIdSetor() > 0) {
                            Setor setor = mapaSetores.get(responsavel.getIdSetor());
                            if (setor != null) {
                                nomeSetor = setor.getNome();
                            }
                        }
                    } catch (Exception e) {
                        // Se houver erro, manter "N/A"
                    }
                }
                linha[4] = nomeSetor;

                linha[5] = patrimonio.getNomeResponsavel() != null ? patrimonio.getNomeResponsavel()
                        : "Sem responsável";

                // Situação baseada no campo situacao do patrimônio
                String situacao;
                if (patrimonio.getSituacao() != null && !patrimonio.getSituacao().trim().isEmpty()) {
                    situacao = patrimonio.getSituacao();
                } else {
                    // Fallback para status se situacao não estiver definida
                    situacao = patrimonio.getStatus() != null ? patrimonio.getStatus() : "ATIVO";
                }
                linha[6] = situacao;

                // Valor formatado
                String valorFormatado = "R$ 0,00";
                if (patrimonio.getValorAquisicao() != null) {
                    valorFormatado = formatoMoeda.format(patrimonio.getValorAquisicao());
                }
                linha[7] = valorFormatado;

                modeloTabela.addRow(linha);
            }

            // Atualizar status
            labelStatus.setText("Dados carregados: " + patrimonios.size() + " itens encontrados");

        } catch (InterruptedException | SQLException e) {
            // Em caso de erro, mostrar mensagem e usar dados de exemplo como fallback
            labelStatus.setText("Erro ao carregar dados: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "Erro ao carregar dados do banco: " + e.getMessage() + "\nUsando dados de exemplo.",
                    "Erro", JOptionPane.WARNING_MESSAGE);

            // Dados de exemplo como fallback
            Object[][] dadosExemplo = {
                    { "001", "Computador Desktop", "Dell OptiPlex 3070", "1", "TI", "João Silva", "Ativo",
                            "R$ 2.500,00" },
                    { "002", "Monitor LCD", "Samsung 24' LED", "1", "TI", "João Silva", "Ativo", "R$ 800,00" },
                    { "003", "Mesa de Escritório", "Móveis ABC Executive", "1", "Administração", "Maria Santos",
                            "Ativo", "R$ 450,00" }
            };

            for (Object[] linha : dadosExemplo) {
                modeloTabela.addRow(linha);
            }
        }
    }

    private void gerarResumoEstatistico(List<Map<String, Object>> dados) {
        if (dados == null || dados.isEmpty()) {
            gerarResumoEstatistico(); // Usar método original para dados de exemplo
            atualizarGraficos();
            return;
        }

        areaResumo.setText(com.inventario.sihcp.util.RelatorioResumoFormatter.formatarResumo(
                dados,
                comboTipoRelatorio.getSelectedItem(),
                comboSetor.getSelectedItem(),
                comboResponsavel.getSelectedItem(),
                comboStatus.getSelectedItem()));
        atualizarGraficos();
    }

    private void gerarResumoEstatistico() {
        StringBuilder resumo = new StringBuilder();
        resumo.append("RELATÓRIO DE PATRIMÔNIO\n");
        resumo.append("========================\n\n");
        resumo.append("Data de Geração: ").append(DateFormatUtils.formatDateTimeFull(DateFormatUtils.nowAsDate()))
                .append("\n");
        resumo.append("Tipo: ").append(comboTipoRelatorio.getSelectedItem()).append("\n\n");

        resumo.append("RESUMO ESTATÍSTICO\n");
        resumo.append("------------------\n");
        resumo.append("Total de Itens: ").append(modeloTabela.getRowCount()).append("\n");

        // Contar por situação
        int ativos = 0, inativos = 0, manutencao = 0;
        for (int i = 0; i < modeloTabela.getRowCount(); i++) {
            String situacao = (String) modeloTabela.getValueAt(i, 6);
            switch (situacao) {
                case "ATIVO", "Ativo", "COLETADO" -> ativos++;
                case "INATIVO", "Inativo", "NAO_ENCONTRADO" -> inativos++;
                case "PENDENTE", "Em Manutenção", "DANIFICADO" -> manutencao++;
                default -> { /* Situação não contabilizada */ }
            }
        }

        resumo.append("\nPOR SITUAÇÃO:\n");
        resumo.append("- Ativos/Coletados: ").append(ativos).append("\n");
        resumo.append("- Inativos/Não Encontrados: ").append(inativos).append("\n");
        resumo.append("- Em Manutenção/Danificados: ").append(manutencao).append("\n");

        // Valor total estimado
        resumo.append("\nVALOR TOTAL ESTIMADO: R$ 12.800,00\n");

        resumo.append("\nFILTROS APLICADOS:\n");
        resumo.append("- Setor: ").append(comboSetor.getSelectedItem()).append("\n");
        resumo.append("- Responsável: ").append(comboResponsavel.getSelectedItem()).append("\n");
        resumo.append("- Situação: ").append(comboStatus.getSelectedItem()).append("\n");

        areaResumo.setText(resumo.toString());
    }

    private void exportarPDF() {
        // Verificar se há dados na tabela antes de abrir o dialog
        if (modeloTabela.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this,
                    "Não há dados para exportar. Gere um relatório primeiro.",
                    "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Gerar nome do arquivo com data
        String tipoRelatorio = (String) comboTipoRelatorio.getSelectedItem();
        String nomeArquivo = gerarNomeArquivoPDF(tipoRelatorio);

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Arquivos PDF", "pdf"));
        fileChooser.setSelectedFile(new java.io.File(nomeArquivo + ".pdf"));

        int resultado = fileChooser.showSaveDialog(this);
        if (resultado == JFileChooser.APPROVE_OPTION) {
            String arquivo = fileChooser.getSelectedFile().getAbsolutePath();

            // Garantir que o arquivo tenha extensão .pdf
            if (!arquivo.toLowerCase().endsWith(".pdf")) {
                arquivo += ".pdf";
            }

            // Criar variável final para uso na classe interna
            final String arquivoFinal = arquivo;

            labelStatus.setText("Exportando PDF para: " + arquivoFinal);

            SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
                private String mensagemErro = null;

                @Override
                protected Void doInBackground() throws Exception {
                    try {
                        // Obter título do relatório
                        String tituloRelatorio = "RELATÓRIO: " + tipoRelatorio.toUpperCase();

                        // Gerar relatório PDF usando a classe utilitária com iText7
                        com.inventario.sihcp.util.RelatorioPDFGenerator.gerarRelatorioPDF(
                                arquivoFinal, tituloRelatorio, modeloTabela, tipoRelatorio);

                    } catch (Exception e) {
                        mensagemErro = "Erro ao gerar PDF: " + e.getMessage();
                        logger.error("Erro ao gerar PDF: {}", e.getMessage(), e);
                    }
                    return null;
                }

                @Override
                protected void done() {
                    if (mensagemErro != null) {
                        labelStatus.setText("Erro na exportação PDF");
                        JOptionPane.showMessageDialog(RelatorioFrame.this,
                                mensagemErro,
                                "Erro na Exportação PDF", JOptionPane.ERROR_MESSAGE);
                    } else {
                        labelStatus.setText("Relatório PDF exportado com sucesso!");
                        JOptionPane.showMessageDialog(RelatorioFrame.this,
                                "Relatório PDF exportado com sucesso para:\n" + arquivoFinal,
                                "Exportação Concluída", JOptionPane.INFORMATION_MESSAGE);
                    }
                }
            };
            worker.execute();
        }
    }

    private void imprimirRelatorio() {
        try {
            // Verificar se há dados para imprimir
            if (modeloTabela.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this,
                        "Não há dados para imprimir. Gere um relatório primeiro.",
                        "Aviso", JOptionPane.WARNING_MESSAGE);
                return;
            }

            labelStatus.setText("Preparando impressão...");

            // Configurar cabeçalho e rodapé da impressão
            String tipoRelatorio = (String) comboTipoRelatorio.getSelectedItem();
            String cabecalho = "RELATÓRIO: " + tipoRelatorio.toUpperCase();
            String rodape = "Gerado em: " + DateFormatUtils.formatDateTimeFull(new Date()) + 
                           " | Página {0}";

            // Criar MessageFormat para cabeçalho e rodapé
            java.text.MessageFormat headerFormat = new java.text.MessageFormat(cabecalho);
            java.text.MessageFormat footerFormat = new java.text.MessageFormat(rodape);

            // Configurar modo de impressão
            // JTable.PrintMode.FIT_WIDTH - ajusta a largura da tabela à página
            // JTable.PrintMode.NORMAL - mantém tamanho original (pode cortar)
            javax.swing.JTable.PrintMode printMode = javax.swing.JTable.PrintMode.FIT_WIDTH;

            // Mostrar dialog de confirmação antes de imprimir
            int opcao = JOptionPane.showConfirmDialog(this,
                    """
                    Deseja imprimir o relat\u00f3rio?
                    
                    Tipo: """ + tipoRelatorio + "\n" +
                            "Registros: " + modeloTabela.getRowCount() + "\n\n" +
                            "O relatório será ajustado automaticamente à largura da página.",
                    "Confirmar Impressão",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE);

            if (opcao != JOptionPane.YES_OPTION) {
                labelStatus.setText("Impressão cancelada");
                return;
            }

            labelStatus.setText("Enviando para impressora...");

            // Executar impressão em background para não travar a UI
            SwingWorker<Boolean, Void> worker = new SwingWorker<Boolean, Void>() {
                private String mensagemErro = null;

                @Override
                protected Boolean doInBackground() throws Exception {
                    try {
                        // Imprimir a tabela com cabeçalho e rodapé
                        boolean sucesso = tabelaPreview.print(
                            printMode,           // Modo de impressão
                            headerFormat,        // Cabeçalho
                            footerFormat,        // Rodapé
                            true,                // Mostrar dialog de impressão
                            null,                // PrintRequestAttributeSet (null = padrão)
                            true,                // Interativo (permite cancelar)
                            null                 // PrintService (null = impressora padrão)
                        );
                        
                        return sucesso;
                    } catch (java.awt.print.PrinterException pe) {
                        mensagemErro = "Erro na impressora: " + pe.getMessage();
                        return false;
                    } catch (HeadlessException e) {
                        mensagemErro = "Erro ao imprimir: " + e.getMessage();
                        return false;
                    }
                }

                @Override
                protected void done() {
                    try {
                        Boolean sucesso = get();
                        
                        if (sucesso != null && sucesso) {
                            labelStatus.setText("✅ Relatório enviado para impressão com sucesso!");
                            SoundNotification.playSound(SoundNotification.SoundType.SUCCESS);
                            
                            JOptionPane.showMessageDialog(RelatorioFrame.this, """
                                                                               Relat\u00f3rio enviado para impress\u00e3o com sucesso!
                                                                               
                                                                               Verifique a fila de impress\u00e3o do seu sistema.""",
                                    "Impressão Concluída",
                                    JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            labelStatus.setText("❌ Impressão cancelada ou falhou");
                            
                            if (mensagemErro != null) {
                                JOptionPane.showMessageDialog(RelatorioFrame.this,
                                        mensagemErro,
                                        "Erro de Impressão",
                                        JOptionPane.ERROR_MESSAGE);
                            }
                        }
                    } catch (HeadlessException | InterruptedException | ExecutionException e) {
                        labelStatus.setText("❌ Erro na impressão");
                        JOptionPane.showMessageDialog(RelatorioFrame.this,
                                "Erro ao processar impressão: " + e.getMessage(),
                                "Erro",
                                JOptionPane.ERROR_MESSAGE);
                    }
                }
            };
            
            worker.execute();

        } catch (HeadlessException e) {
            logger.error("❌ Erro ao preparar impressão: {}", e.getMessage(), e);
            labelStatus.setText("❌ Erro ao preparar impressão");
            JOptionPane.showMessageDialog(this,
                    "Erro ao preparar impressão:\n\n" + e.getMessage() +
                    "\n\nVerifique se há uma impressora configurada no sistema.",
                    "Erro de Impressão",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void limparRelatorio() {
        modeloTabela.setRowCount(0);
        areaResumo.setText(
                "Nenhum relatório gerado ainda.\n\nSelecione os filtros e clique em 'Gerar Relatório' para visualizar o resumo.");
        btnExportar.setEnabled(false);
        btnImprimir.setEnabled(false);
        btnExportarAtual.setEnabled(false);
        btnExportarGeral.setEnabled(false);
        btnExportarEstatisticas.setEnabled(false);
        labelStatus.setText("Relatório limpo");

        // === MVVM: Limpar estado do ViewModel ===
        viewModel.limpar();
    }

    // ========== MÉTODOS AUXILIARES MVVM ==========

    /**
     * === MVVM: Preenche combo de inventários ===
     * Chamado quando ViewModel notifica InventariosCarregados
     */
    private void preencherComboInventarios(List<Inventario> inventarios) {
        comboInventario.removeAllItems();
        inventariosCarregados.clear();

        if (inventarios.isEmpty()) {
            comboInventario.addItem("Nenhum inventário disponível");
            return;
        }

        if (inventarios.size() == 1) {
            Inventario inv = inventarios.get(0);
            comboInventario.addItem(String.format("%s (%s) - %s",
                    inv.getNome(),
                    inv.getAno() != null ? inv.getAno().toString() : "S/A",
                    inv.getStatusInventario()));
            inventariosCarregados.add(inv);
        } else {
            comboInventario.addItem("Selecione um inventário...");
            for (Inventario inv : inventarios) {
                comboInventario.addItem(String.format("%s (%s) - %s",
                        inv.getNome(),
                        inv.getAno() != null ? inv.getAno().toString() : "S/A",
                        inv.getStatusInventario()));
                inventariosCarregados.add(inv);
            }
            if (comboInventario.getItemCount() > 1) {
                comboInventario.setSelectedIndex(1);
            }
        }
    }

    /**
     * === MVVM: Preenche combo de setores ===
     * Chamado quando ViewModel notifica SetoresCarregados
     */
    private void preencherComboSetores(List<Setor> setores) {
        comboSetor.removeAllItems();
        comboSetor.addItem("Todos");
        for (Setor setor : setores) {
            comboSetor.addItem(setor.getNome());
        }
    }

    /**
     * === MVVM: Preenche combo de responsáveis ===
     * Chamado quando ViewModel notifica ResponsaveisCarregados
     */
    private void preencherComboResponsaveis(List<Responsavel> responsaveis) {
        comboResponsavel.removeAllItems();
        comboResponsavel.addItem("Todos");
        for (Responsavel resp : responsaveis) {
            comboResponsavel.addItem(resp.getNome());
        }
    }

    /**
     * === MVVM: Preenche combo de salas ===
     * Chamado quando ViewModel notifica SalasCarregadas
     * 
     * MELHORIA 11/12/2025: Exibe contagem de patrimônios por sala
     * Formato: "NUMERO_SALA (X itens)" ou "NUMERO_SALA - DESCRICAO (X itens)"
     * Ordenado por quantidade de patrimônios (decrescente)
     */
    private void preencherComboSalas(List<Sala> salas) {
        comboSala.removeAllItems();
        comboSala.addItem("Todas as Salas");
        for (Sala sala : salas) {
            StringBuilder displayText = new StringBuilder();
            displayText.append(sala.getNumeroSala());
            
            // Adicionar descrição se diferente do número
            if (sala.getDescricao() != null && !sala.getDescricao().trim().isEmpty() 
                && !sala.getDescricao().equals(sala.getNumeroSala())) {
                displayText.append(" - ").append(sala.getDescricao());
            }
            
            // Adicionar contagem de patrimônios se disponível
            if (sala.getQuantidadePatrimonios() != null && sala.getQuantidadePatrimonios() > 0) {
                displayText.append(" (").append(sala.getQuantidadePatrimonios()).append(" itens)");
            } else if (sala.getQuantidadePatrimonios() != null) {
                displayText.append(" (0 itens)");
            }
            
            comboSala.addItem(displayText.toString());
        }
    }

    private void atualizarFiltros() {
        String tipoSelecionado = (String) comboTipoRelatorio.getSelectedItem();

        // Determinar se é um relatório básico ou avançado
        boolean isRelatorioBasico = tipoSelecionado.equals("Itens Encontrados") ||
                tipoSelecionado.equals("Itens Não Encontrados") ||
                tipoSelecionado.equals("Itens Não Coletados") ||
                tipoSelecionado.equals("Itens Sem Plaqueta de Patrimônio");

        // Habilitar/desabilitar filtros baseado no tipo de relatório
        boolean habilitarSetor = !tipoSelecionado.contains("Geral") && !tipoSelecionado.contains("Estatísticas")
                || tipoSelecionado.contains("Avançado por Setor") || tipoSelecionado.contains("Consolidado");
        comboSetor.setEnabled(habilitarSetor && !isRelatorioBasico);

        boolean habilitarResponsavel = tipoSelecionado.contains("Responsável") || tipoSelecionado.contains("Geral")
                || tipoSelecionado.contains("Avançado por Responsável") || tipoSelecionado.contains("Consolidado");
        comboResponsavel.setEnabled(habilitarResponsavel && !isRelatorioBasico);

        // Filtros de data SEMPRE habilitados (solicitação do usuário)
        // Permite filtrar por período em qualquer tipo de relatório
        boolean habilitarDatas = tipoSelecionado.contains("Avançado") || tipoSelecionado.contains("Consolidado");
        spinnerDataInicio.setEnabled(true);
        spinnerDataFim.setEnabled(true);

        // CORREÇÃO 11/12/2025: Habilitar filtros avançados para TODOS os relatórios
        // Isso permite filtrar por sala mesmo em relatórios básicos como "Itens Não Encontrados"
        // O usuário pode querer ver apenas os itens não encontrados de uma sala específica
        checkFiltrosAvancados.setEnabled(true);
        
        // Se filtros avançados estão marcados, habilitar os controles
        if (checkFiltrosAvancados.isSelected()) {
            spinnerValorMinimo.setEnabled(true);
            spinnerValorMaximo.setEnabled(true);
            comboSala.setEnabled(true);
            comboEstadoConservacao.setEnabled(true);
            comboOperadorLogico.setEnabled(true);
            checkExcluirSemValor.setEnabled(true);
        }

        // Destacar campos obrigatórios para relatórios avançados
        if (habilitarDatas) {
            spinnerDataInicio.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(40, 167, 69), 2),
                    BorderFactory.createEmptyBorder(2, 5, 2, 5)));
            spinnerDataFim.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(40, 167, 69), 2),
                    BorderFactory.createEmptyBorder(2, 5, 2, 5)));
        } else {
            estilizarSpinner(spinnerDataInicio);
            estilizarSpinner(spinnerDataFim);
        }

        // Destacar campo de inventário se necessário
        boolean precisaInventario = !tipoSelecionado.equals("Relatório Geral de Patrimônio") &&
                !tipoSelecionado.equals("Relatório por Responsável");

        if (precisaInventario) {
            comboInventario.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(220, 53, 69), 2),
                    BorderFactory.createEmptyBorder(2, 5, 2, 5)));
        } else {
            comboInventario.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(206, 212, 218), 1),
                    BorderFactory.createEmptyBorder(2, 5, 2, 5)));
        }

        // Atualizar label de status baseado no tipo selecionado
        // Verificar se há inventário selecionado para relatórios que precisam
        int idInventarioSelecionado = obterIdInventarioSelecionado();
        boolean temInventarioSelecionado = idInventarioSelecionado != -1;

        switch (tipoSelecionado) {
            case "Itens Encontrados" -> {
                if (temInventarioSelecionado) {
                    labelStatus.setText("📋 Relatório de itens encontrados - Inventário selecionado");
                } else {
                    labelStatus.setText("📋 Relatório de itens encontrados - REQUER INVENTÁRIO SELECIONADO");
                }
            }
            case "Itens Não Encontrados" -> {
                if (temInventarioSelecionado) {
                    labelStatus.setText("📋 Relatório de itens não encontrados - Inventário selecionado");
                } else {
                    labelStatus.setText("📋 Relatório de itens não encontrados - REQUER INVENTÁRIO SELECIONADO");
                }
            }
            case "Itens Não Coletados" -> {
                if (temInventarioSelecionado) {
                    labelStatus.setText("📋 Relatório de itens não coletados - Inventário selecionado");
                } else {
                    labelStatus.setText("📋 Relatório de itens não coletados - REQUER INVENTÁRIO SELECIONADO");
                }
            }
            case "Itens Sem Plaqueta de Patrimônio" -> {
                if (temInventarioSelecionado) {
                    labelStatus.setText("📋 Relatório de itens sem plaqueta - Inventário selecionado");
                } else {
                    labelStatus.setText("📋 Relatório de itens sem plaqueta - REQUER INVENTÁRIO SELECIONADO");
                }
            }
            case "Relatório por Responsável" -> labelStatus.setText("👤 Relatório geral por responsável - Inventário opcional");
            case "Relatório Avançado por Setor" -> labelStatus.setText("Relatório detalhado por setor específico com filtro de período");
            case "Relatório Avançado por Responsável" -> labelStatus.setText("Relatório detalhado por responsável específico com filtro de período");
            case "Relatório Avançado por Período" -> labelStatus.setText("Relatório de todas as coletas realizadas no período selecionado");
            case "Estatísticas Avançadas por Setor" -> labelStatus.setText("Estatísticas detalhadas com percentuais e valores por setor");
            case "Relatório Consolidado Executivo" -> labelStatus.setText("Resumo executivo com indicadores de performance por setor");
            case "--- RELATÓRIOS AVANÇADOS ---", "--- RELATÓRIOS POR SALA ---" -> labelStatus.setText("Selecione um tipo de relatório válido");
            case "Relatório de Coletas por Sala" -> {
                // Habilitar filtro de sala para este tipo de relatório
                comboSala.setEnabled(true);
                if (temInventarioSelecionado) {
                    labelStatus.setText("📋 Relatório de coletas agrupadas por sala - Selecione uma sala ou deixe 'Todas'");
                } else {
                    labelStatus.setText("📋 Relatório de coletas por sala - REQUER INVENTÁRIO SELECIONADO");
                }
            }
            case "Estatísticas de Coletas por Sala" -> {
                // Habilitar filtro de sala para este tipo de relatório
                comboSala.setEnabled(true);
                if (temInventarioSelecionado) {
                    labelStatus.setText("📊 Estatísticas de coletas por sala - Selecione uma sala ou deixe 'Todas'");
                } else {
                    labelStatus.setText("📊 Estatísticas por sala - REQUER INVENTÁRIO SELECIONADO");
                }
            }
            default -> labelStatus.setText("Pronto para gerar relatório");
        }
        // ========== RELATÓRIOS AVANÇADOS ==========

        // Verificar se há inventários disponíveis para relatórios que precisam
        if (precisaInventario) {
            boolean temInventarios = comboInventario.getItemCount() > 0 &&
                    !comboInventario.getItemAt(0).contains("Nenhum inventário disponível");

            if (!temInventarios) {
                labelStatus.setText("⚠️ ATENÇÃO: Não há inventários disponíveis. Crie um inventário primeiro.");
                btnGerar.setEnabled(false);
            } else {
                btnGerar.setEnabled(true);
            }
        } else {
            btnGerar.setEnabled(true);
        }
    }

    /**
     * Exporta o relatório atualmente exibido para Excel - VERSÃO SIMPLIFICADA SEM
     * THREADS
     * Prioridade máxima: gerar arquivo .xlsx com sucesso
     */
    private void exportarRelatorioAtual() {
        try {
            System.out.println("\n=== EXPORTAÇÃO EXCEL SIMPLIFICADA (SEM THREADS) ===");

            // Verificar dados na tabela
            int linhasTabela = tabelaPreview.getRowCount();

            if (linhasTabela == 0) {
                JOptionPane.showMessageDialog(this, """
                                                    Gere um relat\u00f3rio primeiro antes de exportar.
                                                    
                                                    Clique em 'Gerar Relat\u00f3rio' para carregar os dados na tabela.""",
                        "Tabela Vazia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            String tipoRelatorio = (String) comboTipoRelatorio.getSelectedItem();
            System.out.println("Tipo de relatório: " + tipoRelatorio);
            System.out.println("Linhas na tabela: " + linhasTabela);

            labelStatus.setText("Preparando exportação...");

            // Exportar diretamente (sem threads)
            boolean sucesso = exportarDadosTabelaOtimizado(tipoRelatorio);

            if (sucesso) {
                labelStatus.setText("Relatório Excel exportado com sucesso!");
                System.out.println("✅ EXPORTAÇÃO CONCLUÍDA");
            } else {
                labelStatus.setText("Falha na exportação");
                System.out.println("❌ EXPORTAÇÃO FALHOU");
            }

        } catch (HeadlessException e) {
            logger.error("❌ ERRO na exportação: {}", e.getMessage(), e);
            labelStatus.setText("Erro na exportação");
            JOptionPane.showMessageDialog(this,
                    "Erro durante a exportação:\n\n" + e.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Valida os filtros obrigatórios para relatórios avançados
     */
    private boolean validarFiltrosRelatoriosAvancados(String tipoRelatorio, String setor, String responsavel,
            Date dataInicio, Date dataFim) {
        // Verificar se é um relatório avançado
        if (!tipoRelatorio.contains("Avançado") && !tipoRelatorio.contains("Consolidado")) {
            return true; // Não é relatório avançado, não precisa validar
        }

        // Verificar se é o separador
        if ("--- RELATÓRIOS AVANÇADOS ---".equals(tipoRelatorio) || 
            "--- RELATÓRIOS POR SALA ---".equals(tipoRelatorio)) {
            JOptionPane.showMessageDialog(this,
                    "Por favor, selecione um tipo de relatório válido.",
                    "Seleção Inválida", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        // Validar período (obrigatório para todos os relatórios avançados)
        if (dataInicio == null || dataFim == null) {
            JOptionPane.showMessageDialog(this,
                    "Para relatórios avançados, é obrigatório definir o período (Data Início e Data Fim).",
                    "Filtros Obrigatórios", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        // Verificar se data início é anterior à data fim
        if (dataInicio.after(dataFim)) {
            JOptionPane.showMessageDialog(this,
                    "A Data de Início deve ser anterior à Data de Fim.",
                    "Período Inválido", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        // Validações específicas por tipo de relatório
        switch (tipoRelatorio) {
            case "Relatório Avançado por Setor" -> {
                // Setor pode ser "Todos" para relatório geral por setores
                if (setor == null) {
                    JOptionPane.showMessageDialog(this,
                            "Para o Relatório Avançado por Setor, é obrigatório selecionar um setor.",
                            "Setor Obrigatório", JOptionPane.WARNING_MESSAGE);
                    return false;
                }
            }

            case "Relatório Avançado por Responsável" -> {
                // Responsável pode ser "Todos" para relatório geral por responsáveis
                if (responsavel == null) {
                    JOptionPane.showMessageDialog(this,
                            "Para o Relatório Avançado por Responsável, é obrigatório selecionar um responsável.",
                            "Responsável Obrigatório", JOptionPane.WARNING_MESSAGE);
                    return false;
                }
            }

            case "Relatório Avançado por Período", "Estatísticas Avançadas por Setor", "Relatório Consolidado Executivo" -> {
            }
        }
        // Para estes relatórios, apenas o período é obrigatório (já validado acima)

        return true;
    }

    /**
     * Exporta dados da tabela - VERSÃO SIMPLIFICADA COM DETECÇÃO DE
     * ExceptionInInitializerError
     * Prioridade máxima: gerar arquivo .xlsx OU CSV se Apache POI falhar
     */
    private boolean exportarDadosTabelaOtimizado(String tipoRelatorio) {
        try {
            labelStatus.setText("Preparando dados...");

            // Preparar dados
            List<Map<String, Object>> dadosPreparados = prepararDadosTabela();

            if (dadosPreparados.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Não há dados para exportar.", "Aviso",
                        JOptionPane.WARNING_MESSAGE);
                return false;
            }

            String[] colunas = { "Número Patrimônio", "Descrição", "Sala", "Estado", "Setor/Local",
                    "Responsável", "Situação", "Valor" };
            String[] chaves = { "numero", "descricao", "sala", "estado", "setor", "responsavel", "situacao",
                    "valor" };

            String nomeArquivo = gerarNomeArquivo(tipoRelatorio);
            String tituloRelatorio = "RELATÓRIO: " + tipoRelatorio.toUpperCase();

            // Escolher onde salvar
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setFileFilter(
                    new javax.swing.filechooser.FileNameExtensionFilter("Arquivos Excel (*.xlsx)", "xlsx"));
            fileChooser.setSelectedFile(new java.io.File(nomeArquivo + ".xlsx"));

            if (fileChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                labelStatus.setText("Cancelado");
                return false;
            }

            String caminhoArquivo = fileChooser.getSelectedFile().getAbsolutePath();
            if (!caminhoArquivo.toLowerCase().endsWith(".xlsx")) {
                caminhoArquivo += ".xlsx";
            }

            System.out.println("📁 Salvando em: " + caminhoArquivo);

            // Tentar exportar com Apache POI
            try {
                return exportarComApachePOI(dadosPreparados, colunas, chaves, tituloRelatorio, caminhoArquivo);

            } catch (ExceptionInInitializerError initError) {
                // CAPTURA ESPECÍFICA DO ExceptionInInitializerError
                logger.error("❌ ExceptionInInitializerError detectado! Causa: Problema na inicialização do Apache POI", initError);

                // Fallback automático para CSV
                logger.info("🔄 Usando fallback CSV...");
                return exportarComCSVFallback(dadosPreparados, colunas, chaves, tituloRelatorio, caminhoArquivo,
                        initError);

            } catch (NoClassDefFoundError classError) {
                // Classe não encontrada
                logger.error("❌ NoClassDefFoundError: {}", classError.getMessage(), classError);
                return exportarComCSVFallback(dadosPreparados, colunas, chaves, tituloRelatorio, caminhoArquivo,
                        classError);

            } catch (Exception poiError) {
                // Outros erros do Apache POI
                logger.error("❌ Apache POI falhou: {}", poiError.getMessage(), poiError);
                return exportarComCSVFallback(dadosPreparados, colunas, chaves, tituloRelatorio, caminhoArquivo,
                        poiError);
            }

        } catch (HeadlessException e) {
            logger.error("❌ Erro na exportação: {}", e.getMessage(), e);
            labelStatus.setText("Erro na exportação");
            JOptionPane.showMessageDialog(this, "Erro:\n\n" + e.getMessage(), "Erro", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /**
     * Exporta usando Apache POI via {@link com.inventario.sihcp.util.RelatorioTableExporter}.
     */
    private boolean exportarComApachePOI(List<Map<String, Object>> dados, String[] colunas, String[] chaves,
            String titulo, String caminhoArquivo) throws Exception {

        com.inventario.sihcp.util.RelatorioTableExporter.exportarComApachePOI(
                dados, colunas, chaves, titulo, caminhoArquivo, labelStatus::setText);

        labelStatus.setText("Concluído!");
        JOptionPane.showMessageDialog(this,
                """
                \u2705 Relat\u00f3rio Excel Profissional criado!
                
                \ud83d\udcc1 Local: """ + caminhoArquivo + "\n" +
                        "📊 Registros: " + dados.size() + "\n" +
                        "🎨 Design profissional com cores e formatação",
                "Sucesso", JOptionPane.INFORMATION_MESSAGE);
        return true;
    }

    /**
     * Fallback para CSV quando Apache POI falha, delegando escrita para
     * {@link com.inventario.sihcp.util.RelatorioTableExporter}.
     */
    private boolean exportarComCSVFallback(List<Map<String, Object>> dados, String[] colunas, String[] chaves,
            String titulo, String caminhoOriginal, Throwable erroOriginal) {
        try {
            labelStatus.setText("Usando formato CSV alternativo...");
            String caminhoCSV = com.inventario.sihcp.util.RelatorioTableExporter.exportarParaCSV(
                    dados, colunas, chaves, caminhoOriginal);

            String tipoErro = erroOriginal.getClass().getSimpleName();
            String causaRaiz = "";
            if (erroOriginal instanceof ExceptionInInitializerError initError && initError.getCause() != null) {
                Throwable causa = initError.getCause();
                causaRaiz = "\nCausa raiz: " + causa.getClass().getSimpleName() + " - " + causa.getMessage();
            }

            labelStatus.setText("Arquivo CSV criado com sucesso!");
            String mensagemFinal = causaRaiz;
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                    """
                    \u26a0\ufe0f Apache POI n\u00e3o dispon\u00edvel!
                    
                    Erro detectado: """ + tipoErro + mensagemFinal + "\n\n" +
                            "✅ SOLUÇÃO AUTOMÁTICA APLICADA:\n" +
                            "• Arquivo exportado em formato CSV\n" +
                            "• 100% compatível com Excel\n" +
                            "• Salvo em: " + caminhoCSV + "\n\n" +
                            "💡 COMO USAR:\n" +
                            "1. Abra o arquivo no Excel\n" +
                            "2. Excel reconhecerá automaticamente o formato\n" +
                            "3. Todos os dados estarão disponíveis\n\n" +
                            "📌 NOTA: Este é um problema de dependências do Apache POI,\n" +
                            "não um erro do sistema. O CSV funciona perfeitamente!",
                    "Exportação CSV - Alternativa Funcional",
                    JOptionPane.INFORMATION_MESSAGE));
            return true;

        } catch (IOException e) {
            logger.error("❌ Fallback CSV também falhou: {}", e.getMessage(), e);
            labelStatus.setText("Erro no fallback CSV");
            JOptionPane.showMessageDialog(this,
                    "Erro ao exportar CSV alternativo:\n\n" + e.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /**
     * Prepara dados da tabela para exportação Excel
     */
    private List<Map<String, Object>> prepararDadosTabela() {
        List<Map<String, Object>> dados = new ArrayList<>();

        try {
            System.out.println("\n=== PREPARANDO DADOS DA TABELA ===");
            int totalLinhas = tabelaPreview.getRowCount();
            int totalColunas = tabelaPreview.getColumnCount();

            System.out.println("Linhas na tabela: " + totalLinhas);
            System.out.println("Colunas na tabela: " + totalColunas);

            if (totalLinhas == 0) {
                System.out.println("❌ ERRO: Tabela vazia - nenhuma linha para processar");
                return dados;
            }

            if (totalColunas < 8) {
                System.out.println("⚠️ AVISO: Tabela tem apenas " + totalColunas + " colunas (esperado: 8)");
            }

            // Mostrar nomes das colunas
            System.out.println("Nomes das colunas:");
            for (int j = 0; j < totalColunas; j++) {
                String nomeColuna = tabelaPreview.getColumnName(j);
                System.out.println("  [" + j + "] " + nomeColuna);
            }

            int linhasProcessadas = 0;
            int linhasComErro = 0;

            for (int i = 0; i < totalLinhas; i++) {
                try {
                    Map<String, Object> linha = new HashMap<>();

                    // Extrair dados de cada coluna com sanitização e validação
                    Object numero = (totalColunas > 0) ? tabelaPreview.getValueAt(i, 0) : null;
                    linha.put("numero", sanitizarTexto(numero));

                    Object descricao = (totalColunas > 1) ? tabelaPreview.getValueAt(i, 1) : null;
                    linha.put("descricao", sanitizarTexto(descricao));

                    Object sala = (totalColunas > 2) ? tabelaPreview.getValueAt(i, 2) : null;
                    linha.put("sala", sanitizarTexto(sala));

                    Object estado = (totalColunas > 3) ? tabelaPreview.getValueAt(i, 3) : null;
                    linha.put("estado", sanitizarTexto(estado));

                    Object setor = (totalColunas > 4) ? tabelaPreview.getValueAt(i, 4) : null;
                    linha.put("setor", sanitizarTexto(setor));

                    Object responsavel = (totalColunas > 5) ? tabelaPreview.getValueAt(i, 5) : null;
                    linha.put("responsavel", sanitizarTexto(responsavel));

                    Object situacao = (totalColunas > 6) ? tabelaPreview.getValueAt(i, 6) : null;
                    linha.put("situacao", sanitizarTexto(situacao));

                    Object valor = (totalColunas > 7) ? tabelaPreview.getValueAt(i, 7) : null;
                    linha.put("valor", sanitizarTexto(valor));

                    dados.add(linha);
                    linhasProcessadas++;

                    // Log detalhado das primeiras 3 linhas
                    if (i < 3) {
                        System.out.println("Linha " + (i + 1) + " processada:");
                        System.out.println("  Número: " + linha.get("numero"));
                        System.out.println("  Descrição: " + linha.get("descricao"));
                        System.out.println("  Marca/Modelo: " + linha.get("marca_modelo"));
                        System.out.println("  Estado: " + linha.get("estado"));
                    }

                    if ((i + 1) % 100 == 0) {
                        System.out.println("Preparadas " + (i + 1) + " linhas...");
                    }

                } catch (Exception rowError) {
                    System.err.println("❌ Erro ao processar linha " + (i + 1) + ": " + rowError.getMessage());
                    linhasComErro++;

                    // Adicionar linha com dados de erro para não perder a sequência
                    Map<String, Object> linhaErro = new HashMap<>();
                    linhaErro.put("numero", "ERRO_LINHA_" + (i + 1));
                    linhaErro.put("descricao", "Erro ao processar dados");
                    linhaErro.put("marca_modelo", "");
                    linhaErro.put("estado", "");
                    linhaErro.put("setor", "");
                    linhaErro.put("responsavel", "");
                    linhaErro.put("situacao", "ERRO");
                    linhaErro.put("valor", "R$ 0,00");
                    dados.add(linhaErro);
                }
            }

            System.out.println("\n=== RESULTADO DA PREPARAÇÃO ===");
            System.out.println("✅ Linhas processadas com sucesso: " + linhasProcessadas);
            System.out.println("❌ Linhas com erro: " + linhasComErro);
            System.out.println("📊 Total de dados preparados: " + dados.size());
            System.out.println("===============================\n");

            return dados;

        } catch (Exception e) {
            logger.error("❌ ERRO CRÍTICO ao preparar dados da tabela: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Sanitiza texto para Excel removendo caracteres problemáticos
     */
    private String sanitizarTexto(Object valor) {
        if (valor == null) {
            return "";
        }

        String texto = valor.toString().trim();

        // Remover caracteres de controle
        texto = texto.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]", "");

        // Remover caracteres Unicode problemáticos
        texto = texto.replaceAll("[\\uFFFE\\uFFFF]", "");

        // Normalizar quebras de linha
        texto = texto.replace("\r\n", " ").replace("\n", " ").replace("\r", " ");

        // Remover múltiplos espaços
        texto = texto.replaceAll("\\s+", " ").trim();

        // Truncar se muito longo (Excel suporta máximo 32.767 caracteres por célula)
        if (texto.length() > 32767) {
            texto = texto.substring(0, 32764) + "...";
        }

        return texto;
    }

    /**
     * Gera nome de arquivo baseado no tipo de relatório
     */
    private String gerarNomeArquivo(String tipoRelatorio) {
        String nome = tipoRelatorio.replaceAll("[^a-zA-Z0-9\\s]", "")
                .replaceAll("\\s+", "_")
                .toLowerCase();

        // Adicionar timestamp para evitar conflitos
        String timestamp = DateFormatUtils.formatDate(new Date()).replace("/", "");

        return "relatorio_" + nome + "_" + timestamp;
    }

    /**
     * Gera nome de arquivo PDF baseado no tipo de relatório com data de exportação
     */
    private String gerarNomeArquivoPDF(String tipoRelatorio) {
        String nome = tipoRelatorio.replaceAll("[^a-zA-Z0-9\\s]", "")
                .replaceAll("\\s+", "_")
                .toLowerCase();

        // Usar formatação de data para nome de arquivo (yyyyMMdd_HHmmss)
        String timestamp = DateFormatUtils.formatForFilename(new Date());

        return "relatorio_" + nome + "_" + timestamp;
    }

    /**
     * Exporta relatório geral consolidado com tratamento de erro
     */
    private void exportarRelatorioGeral() {
        try {
            int idInventario = obterIdInventarioSelecionado();
            if (idInventario == -1) {
                JOptionPane.showMessageDialog(this,
                        "Selecione um inventário primeiro.",
                        "Aviso", JOptionPane.WARNING_MESSAGE);
                return;
            }

            labelStatus.setText("Gerando relatório geral...");
            System.out.println("=== EXPORTANDO RELATÓRIO GERAL ===");
            System.out.println("ID do inventário: " + idInventario);

            boolean sucesso = false;
            try {
                sucesso = excelGenerator.gerarRelatorioGeral(idInventario, (JComponent) this.getContentPane());
            } catch (Exception e) {
                logger.error("❌ Erro no RelatorioExcelGenerator.gerarRelatorioGeral: {}", e.getMessage(), e);

                // Tentar método alternativo usando dados da tabela se houver
                if (tabelaPreview.getRowCount() > 0) {
                    logger.info("🔄 Tentando método alternativo com dados da tabela...");
                    labelStatus.setText("Tentando método alternativo...");

                    try {
                        sucesso = exportarDadosTabelaOtimizado("Relatorio_Geral_Alternativo");
                        if (sucesso) {
                            JOptionPane.showMessageDialog(this, """
                                                                Relat\u00f3rio geral exportado usando m\u00e9todo alternativo.
                                                                
                                                                Os dados da tabela atual foram exportados com sucesso.""",
                                    "Exportação Alternativa", JOptionPane.INFORMATION_MESSAGE);
                        }
                    } catch (HeadlessException altError) {
                        System.err.println("❌ Método alternativo também falhou: " + altError.getMessage());
                    }
                }

                if (!sucesso) {
                    JOptionPane.showMessageDialog(this,
                            "Erro ao gerar relatório geral:\n\n" + e.getMessage() +
                                    "\n\nTente usar 'Exportar Relatório Atual' ou formatos alternativos (CSV/HTML/TXT).",
                            "Erro na Exportação", JOptionPane.ERROR_MESSAGE);
                }
            }

            if (sucesso) {
                labelStatus.setText("Relatório geral exportado com sucesso!");
                System.out.println("✅ Relatório geral exportado com sucesso");
            } else {
                labelStatus.setText("Falha na exportação do relatório geral");
                System.out.println("❌ Falha na exportação do relatório geral");
            }

        } catch (HeadlessException e) {
            logger.error("❌ Erro geral em exportarRelatorioGeral: {}", e.getMessage(), e);
            labelStatus.setText("Erro geral na exportação");
            JOptionPane.showMessageDialog(this,
                    "Erro inesperado: " + e.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Exporta relatório de estatísticas com tratamento de erro
     */
    private void exportarEstatisticas() {
        try {
            int idInventario = obterIdInventarioSelecionado();
            if (idInventario == -1) {
                JOptionPane.showMessageDialog(this,
                        "Selecione um inventário primeiro.",
                        "Aviso", JOptionPane.WARNING_MESSAGE);
                return;
            }

            labelStatus.setText("Gerando relatório de estatísticas...");
            System.out.println("=== EXPORTANDO RELATÓRIO DE ESTATÍSTICAS ===");
            System.out.println("ID do inventário: " + idInventario);

            boolean sucesso = false;
            try {
                sucesso = excelGenerator.gerarRelatorioEstatisticas(idInventario, (JComponent) this.getContentPane());
            } catch (IllegalStateException | IllegalArgumentException e) {
                logger.error("❌ Erro de validação no RelatorioExcelGenerator.gerarRelatorioEstatisticas: {}", e.getMessage(), e);
                tentarMetodoAlternativoEstatisticas(e);
            } catch (RuntimeException e) {
                logger.error("❌ Erro no RelatorioExcelGenerator.gerarRelatorioEstatisticas: {}", e.getMessage(), e);
                tentarMetodoAlternativoEstatisticas(e);
            }

            if (sucesso) {
                labelStatus.setText("Relatório de estatísticas exportado com sucesso!");
                System.out.println("✅ Relatório de estatísticas exportado com sucesso");
            } else {
                labelStatus.setText("Falha na exportação das estatísticas");
                System.out.println("❌ Falha na exportação das estatísticas");
            }

        } catch (IllegalStateException | IllegalArgumentException e) {
            logger.error("❌ Erro de validação em exportarEstatisticas: {}", e.getMessage(), e);
            labelStatus.setText("Erro de validação na exportação");
            JOptionPane.showMessageDialog(this,
                    "Erro de validação: " + e.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        } catch (RuntimeException e) {
            logger.error("❌ Erro geral em exportarEstatisticas: {}", e.getMessage(), e);
            labelStatus.setText("Erro geral na exportação");
            JOptionPane.showMessageDialog(this,
                    "Erro inesperado: " + e.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Tenta método alternativo para exportar estatísticas quando o método principal falha
     */
    private void tentarMetodoAlternativoEstatisticas(Exception e) {
        // Tentar método alternativo usando dados da tabela se houver
        if (tabelaPreview.getRowCount() > 0) {
            logger.info("🔄 Tentando método alternativo com dados da tabela...");
            labelStatus.setText("Tentando método alternativo...");

            try {
                boolean sucesso = exportarDadosTabelaOtimizado("Estatisticas_Alternativo");
                if (sucesso) {
                    JOptionPane.showMessageDialog(this, """
                                                        Estat\u00edsticas exportadas usando m\u00e9todo alternativo.
                                                        
                                                        Os dados da tabela atual foram exportados com sucesso.""",
                            "Exportação Alternativa", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
            } catch (RuntimeException altError) {
                logger.warn("❌ Método alternativo também falhou: {}", altError.getMessage());
            }
        }

        JOptionPane.showMessageDialog(this,
                "Erro ao gerar relatório de estatísticas:\n\n" + e.getMessage() +
                        "\n\nTente usar 'Exportar Relatório Atual' ou formatos alternativos (CSV/HTML/TXT).",
                "Erro na Exportação", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Aplica estilo moderno ao frame
     */
    private void aplicarEstiloModerno() {
        // Configurar cores do frame
        getContentPane().setBackground(new Color(245, 245, 245));

        // Estilizar componentes de filtro
        estilizarComboBox(comboTipoRelatorio);
        estilizarComboBox(comboSetor);
        estilizarComboBox(comboResponsavel);
        estilizarComboBox(comboStatus);
        estilizarComboBox(comboInventario);

        estilizarSpinner(spinnerDataInicio);
        estilizarSpinner(spinnerDataFim);

        estilizarCheckBox(checkIncluirImagens);
        estilizarCheckBox(checkAgruparPorSetor);

        // Estilizar tabela
        estilizarTabela();

        // Estilizar abas
        estilizarAbas();
    }

    private void estilizarComboBox(JComboBox<?> combo) {
        combo.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        combo.setBackground(Color.WHITE);
        combo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(200, 200, 200), 1),
                BorderFactory.createEmptyBorder(2, 5, 2, 5)));
    }

    private void estilizarSpinner(JSpinner spinner) {
        spinner.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        spinner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(200, 200, 200), 1),
                BorderFactory.createEmptyBorder(2, 5, 2, 5)));

        // Estilizar o editor do spinner
        JComponent editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor defaultEditor) {
            defaultEditor.getTextField().setBackground(Color.WHITE);
            defaultEditor.getTextField().setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        }
    }

    private void estilizarCheckBox(JCheckBox checkBox) {
        checkBox.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        checkBox.setForeground(new Color(60, 60, 60));
        checkBox.setBackground(Color.WHITE);
        checkBox.setFocusPainted(false);
    }

    private void estilizarTabela() {
        if (tabelaPreview != null) {
            // Estilizar fonte e cores
            tabelaPreview.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            tabelaPreview.setSelectionBackground(new Color(184, 207, 229));
            tabelaPreview.setSelectionForeground(Color.BLACK);
            tabelaPreview.setGridColor(new Color(230, 230, 230));
            tabelaPreview.setBackground(Color.WHITE);

            // Estilizar cabeçalho
            if (tabelaPreview.getTableHeader() != null) {
                tabelaPreview.getTableHeader().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                tabelaPreview.getTableHeader().setBackground(new Color(248, 249, 250));
                tabelaPreview.getTableHeader().setForeground(new Color(60, 60, 60));
                tabelaPreview.getTableHeader()
                        .setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(200, 200, 200)));
            }

            // Renderizador para linhas alternadas e cores por status
            tabelaPreview.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                @Override
                public Component getTableCellRendererComponent(JTable table, Object value,
                        boolean isSelected, boolean hasFocus, int row, int column) {
                    Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

                    if (!isSelected) {
                        // Obter o status da coluna "Status da Coleta" (assumindo que é a coluna 3)
                        String status = "";
                        try {
                            if (table.getColumnCount() > 3) {
                                Object statusObj = table.getValueAt(row, 3);
                                status = statusObj != null ? statusObj.toString().trim().toUpperCase() : "";
                            }
                        } catch (Exception e) {
                            // Se houver erro, usar cor padrão
                        }

                        // Aplicar cores baseadas no status
                        Color corFundo;
                        Color corTexto;

                        switch (status) {
                            case "ENCONTRADO", "FOUND" -> {
                                corFundo = new Color(212, 237, 218); // Verde claro
                                corTexto = new Color(21, 87, 36); // Verde escuro
                            }
                            case "NÃO ENCONTRADO", "NOT FOUND" -> {
                                corFundo = new Color(248, 215, 218); // Vermelho claro
                                corTexto = new Color(114, 28, 36); // Vermelho escuro
                            }
                            case "DANIFICADO", "DAMAGED" -> {
                                corFundo = new Color(255, 243, 205); // Amarelo claro
                                corTexto = new Color(133, 100, 4); // Amarelo escuro
                            }
                            case "NÃO COLETADO", "NOT COLLECTED" -> {
                                corFundo = new Color(230, 230, 230); // Cinza claro
                                corTexto = new Color(73, 80, 87); // Cinza escuro
                            }
                            default -> {
                                // Linhas alternadas para outros casos
                                if (row % 2 == 0) {
                                    corFundo = Color.WHITE;
                                } else {
                                    corFundo = new Color(248, 249, 250);
                                }
                                corTexto = Color.BLACK;
                            }
                        }

                        c.setBackground(corFundo);
                        c.setForeground(corTexto);
                    }

                    return c;
                }
            });
        }
    }

    private void estilizarAbas() {
        // Buscar o JTabbedPane no layout
        Component[] components = getContentPane().getComponents();
        for (Component comp : components) {
            if (comp instanceof JTabbedPane abas) {
                abas.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                abas.setBackground(new Color(245, 245, 245));
                abas.setForeground(new Color(60, 60, 60));
                break;
            }
        }
    }
}
