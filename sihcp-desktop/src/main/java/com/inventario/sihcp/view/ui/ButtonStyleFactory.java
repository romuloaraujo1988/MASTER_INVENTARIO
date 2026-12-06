package com.inventario.sihcp.view.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JButton;

/**
 * Fábrica unificada de botões do SIHCP Desktop.
 * Centraliza todos os estilos de botões sobre os tokens definidos em {@link UiTheme}.
 */
public final class ButtonStyleFactory {

    // Constantes mantidas por compatibilidade — delegam para UiTheme
    public static final Color PRIMARY_COLOR = UiTheme.PRIMARY;
    public static final Color SECONDARY_COLOR = UiTheme.SUCCESS;
    public static final Color DANGER_COLOR = UiTheme.DANGER;
    public static final Color WARNING_COLOR = UiTheme.WARNING;
    public static final Color INFO_COLOR = UiTheme.INFO;
    public static final Color MUTED_COLOR = UiTheme.MUTED;
    public static final Color LIGHT_COLOR = UiTheme.LIGHT;
    public static final Color DARK_COLOR = UiTheme.DARK;

    private ButtonStyleFactory() {}

    public static JButton createPrimaryButton(String text) {
        return createStyledButton(text, UiTheme.PRIMARY, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createSuccessButton(String text) {
        return createStyledButton(text, UiTheme.SUCCESS, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createDangerButton(String text) {
        return createStyledButton(text, UiTheme.DANGER, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createWarningButton(String text) {
        return createStyledButton(text, UiTheme.WARNING, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createInfoButton(String text) {
        return createStyledButton(text, UiTheme.INFO, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createMutedButton(String text) {
        return createStyledButton(text, UiTheme.MUTED, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createSecondaryButton(String text) {
        return createStyledButton(text, UiTheme.LIGHT, UiTheme.DARK);
    }

    public static JButton createSmallPrimaryButton(String text) {
        return createSmallButton(text, UiTheme.PRIMARY, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createSmallDangerButton(String text) {
        return createSmallButton(text, UiTheme.DANGER, UiTheme.TEXT_ON_DARK);
    }

    public static JButton createSmallSuccessButton(String text) {
        return createSmallButton(text, UiTheme.SUCCESS, UiTheme.TEXT_ON_DARK);
    }

    private static JButton createSmallButton(String text, Color bgColor, Color textColor) {
        JButton button = createStyledButton(text, bgColor, textColor);
        button.setPreferredSize(UiTheme.BUTTON_SMALL);
        button.setFont(UiTheme.FONT_BUTTON_SMALL);
        return button;
    }

    /**
     * Cria um botão sólido com cantos arredondados e estados hover/pressed.
     */
    public static JButton createStyledButton(String text, Color bgColor, Color textColor) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                if (!isEnabled()) {
                    g2d.setColor(UiTheme.DISABLED_TOP);
                } else if (getModel().isPressed()) {
                    g2d.setColor(bgColor.darker());
                } else if (getModel().isRollover()) {
                    g2d.setColor(bgColor.brighter());
                } else {
                    g2d.setColor(bgColor);
                }

                g2d.fillRoundRect(0, 0, getWidth(), getHeight(), UiTheme.RADIUS_MD, UiTheme.RADIUS_MD);
                g2d.dispose();

                super.paintComponent(g);
            }
        };

        button.setFont(UiTheme.FONT_BUTTON);
        button.setForeground(textColor);
        button.setPreferredSize(UiTheme.BUTTON_DEFAULT);
        applyBaseButtonConfig(button);
        return button;
    }

    /**
     * Cria um botão com ícone (prefixo) e texto.
     */
    public static JButton createIconButton(String text, String icon, Color bgColor, Color textColor) {
        JButton button = createStyledButton(text, bgColor, textColor);
        if (icon != null && !icon.isEmpty()) {
            button.setText(icon + " " + text);
        }
        return button;
    }

    /**
     * Cria um botão com gradiente, cantos arredondados e renderização dedicada para emoji
     * (padrão visual das telas de coleta).
     */
    public static JButton createGradientButton(String text, Color baseColor) {
        final boolean[] isHovered = {false};

        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

                Color hoverColor = baseColor.brighter();
                Color topColor = isHovered[0] ? hoverColor : baseColor;
                Color bottomColor = isHovered[0] ? hoverColor.darker() : baseColor.darker();

                if (!isEnabled()) {
                    topColor = UiTheme.DISABLED_TOP;
                    bottomColor = UiTheme.DISABLED_BOTTOM;
                }

                GradientPaint gradient = new GradientPaint(0, 0, topColor, 0, getHeight(), bottomColor);
                g2d.setPaint(gradient);
                g2d.fillRoundRect(0, 0, getWidth(), getHeight(), UiTheme.RADIUS_MD, UiTheme.RADIUS_MD);

                g2d.setColor(UiTheme.SUBTLE_BORDER);
                g2d.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, UiTheme.RADIUS_MD, UiTheme.RADIUS_MD);
                g2d.dispose();

                g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

                String emoji = "";
                String textOnly = text;

                if (text != null && !text.isEmpty()) {
                    int codePoint = text.codePointAt(0);
                    boolean isEmoji = (codePoint >= 0x1F300 && codePoint <= 0x1F9FF)
                            || (codePoint >= 0x2600 && codePoint <= 0x26FF)
                            || (codePoint >= 0x2700 && codePoint <= 0x27BF)
                            || (codePoint >= 0x231A && codePoint <= 0x23FF)
                            || (codePoint >= 0x2B50 && codePoint <= 0x2BFF);

                    if (isEmoji) {
                        int emojiEnd = Character.charCount(codePoint);
                        emoji = text.substring(0, emojiEnd).trim();
                        textOnly = emojiEnd < text.length() ? text.substring(emojiEnd).trim() : "";
                    }
                }

                int centerX = getWidth() / 2;
                int centerY = getHeight() / 2;
                Color fgColor = isEnabled() ? UiTheme.TEXT_ON_DARK : UiTheme.DISABLED_TEXT;

                if (!emoji.isEmpty()) {
                    g2d.setFont(UiTheme.FONT_EMOJI_MD);
                    FontMetrics fmEmoji = g2d.getFontMetrics();
                    int emojiWidth = fmEmoji.stringWidth(emoji);

                    g2d.setFont(UiTheme.FONT_BUTTON_COMPACT);
                    FontMetrics fmText = g2d.getFontMetrics();
                    int textWidth = fmText.stringWidth(textOnly);

                    int totalWidth = emojiWidth + (textOnly.isEmpty() ? 0 : 4 + textWidth);
                    int startX = centerX - (totalWidth / 2);

                    g2d.setFont(UiTheme.FONT_EMOJI_MD);
                    g2d.setColor(fgColor);
                    g2d.drawString(emoji, startX, centerY + fmEmoji.getAscent() / 2);

                    if (!textOnly.isEmpty()) {
                        g2d.setFont(UiTheme.FONT_BUTTON_COMPACT);
                        int textX = startX + emojiWidth + 4;
                        int textY = centerY + fmText.getAscent() / 2;
                        drawShadowedText(g2d, textOnly, textX, textY, fgColor, isEnabled());
                    }
                } else {
                    g2d.setFont(UiTheme.FONT_BUTTON_COMPACT);
                    FontMetrics fm = g2d.getFontMetrics();
                    String safeText = text != null ? text : "";
                    int textX = centerX - (fm.stringWidth(safeText) / 2);
                    int textY = centerY + fm.getAscent() / 2;
                    drawShadowedText(g2d, safeText, textX, textY, fgColor, isEnabled());
                }

                g2d.dispose();
            }

            @Override
            public void setEnabled(boolean enabled) {
                super.setEnabled(enabled);
                repaint();
            }
        };

        button.setFont(UiTheme.FONT_BUTTON_COMPACT);
        button.setForeground(UiTheme.TEXT_ON_DARK);
        button.setPreferredSize(UiTheme.BUTTON_COMPACT);
        button.setMinimumSize(UiTheme.BUTTON_COMPACT_MIN);
        button.setOpaque(false);
        applyBaseButtonConfig(button);

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent evt) {
                if (button.isEnabled()) {
                    isHovered[0] = true;
                    button.repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent evt) {
                isHovered[0] = false;
                button.repaint();
            }
        });

        return button;
    }

    /**
     * Cria um botão de menu principal (tile com gradiente).
     */
    public static JButton createMenuButton(String text, String icon) {
        JButton button = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                boolean isHovered = Boolean.TRUE.equals(getClientProperty("isHovered"));
                Color baseColor = UiTheme.PRIMARY;
                Color hoverColor = UiTheme.PRIMARY.brighter();
                Color topColor = isHovered ? hoverColor : baseColor;
                Color bottomColor = isHovered ? hoverColor.darker() : baseColor.darker();

                GradientPaint gradient = new GradientPaint(0, 0, topColor, 0, getHeight(), bottomColor);
                g2d.setPaint(gradient);
                g2d.fillRoundRect(0, 0, getWidth(), getHeight(), UiTheme.RADIUS_LG, UiTheme.RADIUS_LG);

                g2d.setColor(UiTheme.SUBTLE_BORDER);
                g2d.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, UiTheme.RADIUS_LG, UiTheme.RADIUS_LG);
                g2d.dispose();

                g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

                int centerX = getWidth() / 2;
                int startY = 25;

                if (icon != null && !icon.isEmpty()) {
                    g2d.setFont(UiTheme.FONT_EMOJI_LG);
                    g2d.setColor(UiTheme.TEXT_ON_DARK);
                    FontMetrics fmIcon = g2d.getFontMetrics();
                    g2d.drawString(icon, centerX - (fmIcon.stringWidth(icon) / 2), startY);
                    startY += 24;
                }

                g2d.setFont(UiTheme.FONT_BUTTON);
                FontMetrics fmText = g2d.getFontMetrics();
                int textX = centerX - (fmText.stringWidth(text) / 2);
                drawShadowedText(g2d, text, textX, startY, UiTheme.TEXT_ON_DARK, true);
                g2d.dispose();
            }
        };

        button.setPreferredSize(UiTheme.BUTTON_TILE);
        button.setMinimumSize(UiTheme.BUTTON_TILE);
        button.setMaximumSize(UiTheme.BUTTON_TILE);
        applyBaseButtonConfig(button);

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent evt) {
                button.putClientProperty("isHovered", true);
                button.repaint();
            }

            @Override
            public void mouseExited(MouseEvent evt) {
                button.putClientProperty("isHovered", false);
                button.repaint();
            }
        });

        return button;
    }

    private static void applyBaseButtonConfig(JButton button) {
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
    }

    private static void drawShadowedText(Graphics2D g2d, String text, int x, int y, Color fg, boolean withShadow) {
        if (withShadow) {
            g2d.setColor(UiTheme.TEXT_SHADOW);
            g2d.drawString(text, x + 1, y + 1);
        }
        g2d.setColor(fg);
        g2d.drawString(text, x, y);
    }
}
