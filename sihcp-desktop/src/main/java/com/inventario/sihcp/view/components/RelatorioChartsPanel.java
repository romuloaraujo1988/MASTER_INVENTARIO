package com.inventario.sihcp.view.components;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.TableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Painel autônomo de gráficos JFreeChart da tela de relatórios.
 * Extraído de {@code RelatorioFrame} para isolar a visualização gráfica da janela principal.
 */
public final class RelatorioChartsPanel extends JPanel {

    private static final Logger logger = LoggerFactory.getLogger(RelatorioChartsPanel.class);
    private static final Color BG_LIGHT = new Color(245, 245, 245);

    private final JComboBox<String> comboTipoGrafico;
    private final ChartPanel painelGraficoPizza;
    private final ChartPanel painelGraficoBarras;
    private final Supplier<TableModel> tableModelSupplier;

    public RelatorioChartsPanel(Supplier<TableModel> tableModelSupplier) {
        super(new BorderLayout());
        this.tableModelSupplier = tableModelSupplier;

        setBackground(BG_LIGHT);
        setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel painelControles = new JPanel(new FlowLayout(FlowLayout.LEFT));
        painelControles.setBackground(BG_LIGHT);

        JLabel labelTipoGrafico = new JLabel("Tipo de Gráfico:");
        labelTipoGrafico.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        painelControles.add(labelTipoGrafico);

        comboTipoGrafico = new JComboBox<>(new String[]{
                "Pizza - Status de Coleta",
                "Barras - Itens por Setor",
                "Barras - Itens por Responsável",
                "Pizza - Estado de Conservação"
        });
        comboTipoGrafico.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        comboTipoGrafico.setPreferredSize(new Dimension(250, 25));
        comboTipoGrafico.addActionListener(e -> atualizarGraficos());
        painelControles.add(comboTipoGrafico);

        add(painelControles, BorderLayout.NORTH);

        JPanel painelGraficos = new JPanel(new GridLayout(1, 2, 10, 10));
        painelGraficos.setBackground(BG_LIGHT);

        painelGraficoPizza = criarGraficoPizzaVazio();
        painelGraficoBarras = criarGraficoBarrasVazio();

        painelGraficos.add(painelGraficoPizza);
        painelGraficos.add(painelGraficoBarras);

        add(painelGraficos, BorderLayout.CENTER);
    }

    public JComboBox<String> getComboTipoGrafico() {
        return comboTipoGrafico;
    }

    public void atualizarGraficos() {
        TableModel modeloTabela = tableModelSupplier != null ? tableModelSupplier.get() : null;
        if (modeloTabela == null || modeloTabela.getRowCount() == 0) {
            return;
        }

        String tipoGrafico = (String) comboTipoGrafico.getSelectedItem();
        if (tipoGrafico == null) {
            return;
        }

        try {
            switch (tipoGrafico) {
                case "Pizza - Status de Coleta" -> atualizarGraficoPizzaStatus(modeloTabela);
                case "Barras - Itens por Setor" -> atualizarGraficoBarrasColuna(modeloTabela, 4, "Itens por Setor", "Setor");
                case "Barras - Itens por Responsável" -> atualizarGraficoBarrasColuna(modeloTabela, 5, "Itens por Responsável", "Responsável");
                case "Pizza - Estado de Conservação" -> atualizarGraficoPizzaConservacao(modeloTabela);
                default -> { /* Tipo não reconhecido */ }
            }
        } catch (Exception e) {
            logger.error("Erro ao atualizar gráficos: {}", e.getMessage(), e);
        }
    }

    private ChartPanel criarGraficoPizzaVazio() {
        DefaultPieDataset<String> dataset = new DefaultPieDataset<>();
        dataset.setValue("Aguardando dados...", 1);
        JFreeChart chart = ChartFactory.createPieChart("Status de Coleta", dataset, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);

        ChartPanel chartPanel = new ChartPanel(chart);
        chartPanel.setPreferredSize(new Dimension(400, 300));
        chartPanel.setBorder(BorderFactory.createTitledBorder("Gráfico de Pizza"));
        return chartPanel;
    }

    private ChartPanel criarGraficoBarrasVazio() {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        dataset.addValue(1, "Aguardando", "dados...");
        JFreeChart chart = ChartFactory.createBarChart(
                "Itens por Categoria", "Categoria", "Quantidade",
                dataset, PlotOrientation.VERTICAL, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);

        ChartPanel chartPanel = new ChartPanel(chart);
        chartPanel.setPreferredSize(new Dimension(400, 300));
        chartPanel.setBorder(BorderFactory.createTitledBorder("Gráfico de Barras"));
        return chartPanel;
    }

    private void atualizarGraficoPizzaStatus(TableModel modeloTabela) {
        DefaultPieDataset<String> dataset = new DefaultPieDataset<>();
        Map<String, Integer> contadores = contarColuna(modeloTabela, 6);
        contadores.forEach(dataset::setValue);

        JFreeChart chart = ChartFactory.createPieChart("Status de Coleta", dataset, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        painelGraficoPizza.setChart(chart);
    }

    private void atualizarGraficoBarrasColuna(TableModel modeloTabela, int colIdx, String titulo, String eixoX) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        Map<String, Integer> contadores = contarColuna(modeloTabela, colIdx);
        contadores.forEach((k, v) -> dataset.addValue(v, "Itens", k));

        JFreeChart chart = ChartFactory.createBarChart(
                titulo, eixoX, "Quantidade", dataset, PlotOrientation.VERTICAL, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        painelGraficoBarras.setChart(chart);
    }

    private void atualizarGraficoPizzaConservacao(TableModel modeloTabela) {
        DefaultPieDataset<String> dataset = new DefaultPieDataset<>();
        Map<String, Integer> contadores = new HashMap<>();

        for (int i = 0; i < modeloTabela.getRowCount(); i++) {
            String estado = null;
            for (int j = 0; j < modeloTabela.getColumnCount(); j++) {
                String nomeColuna = modeloTabela.getColumnName(j).toLowerCase();
                if (nomeColuna.contains("estado") || nomeColuna.contains("conservacao")
                        || nomeColuna.contains("situacao")) {
                    Object val = modeloTabela.getValueAt(i, j);
                    estado = val != null ? val.toString() : null;
                    break;
                }
            }
            if (estado == null) {
                estado = "Não informado";
            }
            contadores.put(estado, contadores.getOrDefault(estado, 0) + 1);
        }

        contadores.forEach(dataset::setValue);
        JFreeChart chart = ChartFactory.createPieChart("Estado de Conservação", dataset, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        painelGraficoPizza.setChart(chart);
    }

    private Map<String, Integer> contarColuna(TableModel modeloTabela, int colIdx) {
        Map<String, Integer> contadores = new HashMap<>();
        if (colIdx >= modeloTabela.getColumnCount()) {
            return contadores;
        }
        for (int i = 0; i < modeloTabela.getRowCount(); i++) {
            Object val = modeloTabela.getValueAt(i, colIdx);
            if (val != null) {
                String chave = val.toString();
                contadores.put(chave, contadores.getOrDefault(chave, 0) + 1);
            }
        }
        return contadores;
    }
}
