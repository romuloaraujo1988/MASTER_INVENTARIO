package com.inventario.sihcp.view.coleta;

import com.inventario.sihcp.view.ui.UiTheme;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;

/**
 * Controlador de animações e feedback visual (sucesso, erro, aviso e pulse de botão)
 * da tela de coleta. Extraído de {@code ColetaFrame_v2} para eliminar duplicação
 * e centralizar o ciclo de vida dos {@link Timer}s Swing.
 */
public final class ColetaFeedbackAnimator {

    private static final Color NEUTRAL_TEXT = new Color(100, 100, 100);
    private static final Font FONT_NORMAL = new Font(UiTheme.FONT_FAMILY_UI, Font.PLAIN, 12);
    private static final Font FONT_EMPHASIS = new Font(UiTheme.FONT_FAMILY_UI, Font.BOLD, 13);

    private static final Color SUCCESS_FLASH = new Color(46, 204, 113, 100);
    private static final Color ERROR_FLASH = new Color(231, 76, 60, 100);
    private static final Color WARNING_FLASH = new Color(241, 196, 15, 100);
    private static final Color WARNING_TEXT = new Color(241, 196, 15);
    private static final Color SUCCESS_PULSE_TEXT = new Color(0, 150, 0);

    private final JPanel panelInfoItem;
    private final JLabel lblResumoSala;
    private final Supplier<String> defaultResumoSupplier;

    private Timer timerAnimacaoAtual;
    private Timer timerTextoAtual;

    public ColetaFeedbackAnimator(JPanel panelInfoItem, JLabel lblResumoSala, Supplier<String> defaultResumoSupplier) {
        this.panelInfoItem = panelInfoItem;
        this.lblResumoSala = lblResumoSala;
        this.defaultResumoSupplier = defaultResumoSupplier;
    }

    /**
     * Cancela animações visuais em andamento e restaura o estado padrão dos componentes.
     */
    public void cancelarAnimacoes() {
        if (timerAnimacaoAtual != null && timerAnimacaoAtual.isRunning()) {
            timerAnimacaoAtual.stop();
        }
        if (timerTextoAtual != null && timerTextoAtual.isRunning()) {
            timerTextoAtual.stop();
        }
        if (panelInfoItem != null) {
            panelInfoItem.setBackground(Color.WHITE);
        }
        if (lblResumoSala != null) {
            lblResumoSala.setForeground(NEUTRAL_TEXT);
            lblResumoSala.setFont(FONT_NORMAL);
        }
    }

    public void mostrarSucesso() {
        mostrarFeedback(SUCCESS_FLASH, UiTheme.SUCCESS, "✅ Item registrado com sucesso!", 2000, true);
    }

    public void mostrarErro(String mensagem) {
        mostrarFeedback(ERROR_FLASH, UiTheme.DANGER, "❌ " + mensagem, 3000, false);
    }

    public void mostrarAviso(String mensagem) {
        mostrarFeedback(WARNING_FLASH, WARNING_TEXT, "⚠️ " + mensagem, 3000, false);
    }

    private void mostrarFeedback(Color corFlash, Color corTexto, String mensagem, int duracaoMs, boolean piscarLabel) {
        cancelarAnimacoes();

        timerAnimacaoAtual = new Timer(100, null);
        final int[] contador = {0};

        timerAnimacaoAtual.addActionListener(e -> {
            boolean par = contador[0] % 2 == 0;
            panelInfoItem.setBackground(par ? corFlash : Color.WHITE);
            if (piscarLabel) {
                lblResumoSala.setForeground(par ? SUCCESS_PULSE_TEXT : NEUTRAL_TEXT);
                lblResumoSala.setFont(par ? FONT_EMPHASIS : FONT_NORMAL);
            }
            contador[0]++;

            if (contador[0] >= 6) {
                timerAnimacaoAtual.stop();
                panelInfoItem.setBackground(Color.WHITE);
                if (piscarLabel) {
                    lblResumoSala.setForeground(NEUTRAL_TEXT);
                    lblResumoSala.setFont(FONT_NORMAL);
                }
            }
        });
        timerAnimacaoAtual.start();

        String textoOriginal = defaultResumoSupplier.get();
        lblResumoSala.setText(mensagem);
        lblResumoSala.setForeground(corTexto);
        if (!piscarLabel) {
            lblResumoSala.setFont(FONT_EMPHASIS);
        }

        timerTextoAtual = new Timer(duracaoMs, e -> {
            lblResumoSala.setText(textoOriginal);
            lblResumoSala.setForeground(NEUTRAL_TEXT);
            lblResumoSala.setFont(FONT_NORMAL);
        });
        timerTextoAtual.setRepeats(false);
        timerTextoAtual.start();
    }

    /**
     * Adiciona efeito visual de clique (encolher/escurecer) ao botão informado.
     */
    public static void adicionarAnimacaoClique(JButton botao, Color corBase) {
        Color corPressionado = corBase.darker();
        botao.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (botao.isEnabled()) {
                    Dimension tamanhoOriginal = botao.getPreferredSize();
                    botao.setPreferredSize(new Dimension(tamanhoOriginal.width - 4, tamanhoOriginal.height - 2));
                    botao.setBackground(corPressionado);
                    botao.revalidate();
                    botao.repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (botao.isEnabled()) {
                    botao.setPreferredSize(new Dimension(200, 45));
                    botao.setBackground(corBase);
                    botao.revalidate();
                    botao.repaint();
                }
            }
        });
    }

    /**
     * Anima o botão de registro com efeito de pulse.
     */
    public static void animarBotaoRegistrar(JButton btnColetar) {
        if (btnColetar == null || !btnColetar.isEnabled()) {
            return;
        }
        final Color corOriginal = UiTheme.SUCCESS;
        final Color corPressionado = new Color(39, 174, 96);
        final Color corDestaque = new Color(88, 214, 141);
        final Dimension tamanhoOriginal = new Dimension(200, 45);

        Timer timerPulse = new Timer(60, null);
        final int[] fase = {0};

        timerPulse.addActionListener(e -> {
            switch (fase[0]) {
                case 0 -> {
                    btnColetar.setPreferredSize(new Dimension(192, 41));
                    btnColetar.setBackground(corPressionado);
                }
                case 1 -> {
                    btnColetar.setPreferredSize(new Dimension(208, 49));
                    btnColetar.setBackground(corDestaque);
                }
                case 2 -> {
                    btnColetar.setPreferredSize(tamanhoOriginal);
                    btnColetar.setBackground(corOriginal);
                    timerPulse.stop();
                }
                default -> timerPulse.stop();
            }
            btnColetar.revalidate();
            btnColetar.repaint();
            fase[0]++;
        });
        timerPulse.start();
    }
}
