package com.inventario.sihcp.view.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

/**
 * Tokens visuais centralizados do SIHCP Desktop (paleta, tipografia e dimensões).
 * Fonte única de verdade para manter consistência entre telas e componentes Swing.
 */
public final class UiTheme {

    private UiTheme() {}

    // ==================== PALETA DE CORES ====================
    public static final Color PRIMARY = new Color(52, 152, 219);
    public static final Color PRIMARY_HOVER = new Color(41, 128, 185);
    public static final Color SUCCESS = new Color(46, 204, 113);
    public static final Color DANGER = new Color(231, 76, 60);
    public static final Color WARNING = new Color(243, 156, 18);
    public static final Color INFO = new Color(52, 152, 219);
    public static final Color INFO_TEAL = new Color(23, 162, 184);
    public static final Color MUTED = new Color(108, 117, 125);
    public static final Color LIGHT = new Color(236, 240, 241);
    public static final Color DARK = new Color(52, 73, 94);

    public static final Color TEXT_ON_DARK = Color.WHITE;
    public static final Color DISABLED_TOP = new Color(180, 180, 180);
    public static final Color DISABLED_BOTTOM = new Color(150, 150, 150);
    public static final Color DISABLED_TEXT = new Color(200, 200, 200);
    public static final Color SUBTLE_BORDER = new Color(255, 255, 255, 50);
    public static final Color TEXT_SHADOW = new Color(0, 0, 0, 80);

    // ==================== TIPOGRAFIA ====================
    public static final String FONT_FAMILY_UI = "Segoe UI";
    public static final String FONT_FAMILY_EMOJI = "Segoe UI Emoji";

    public static final Font FONT_TITLE = new Font(FONT_FAMILY_UI, Font.BOLD, 18);
    public static final Font FONT_SUBTITLE = new Font(FONT_FAMILY_UI, Font.BOLD, 14);
    public static final Font FONT_BODY = new Font(FONT_FAMILY_UI, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(FONT_FAMILY_UI, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(FONT_FAMILY_UI, Font.PLAIN, 11);

    public static final Font FONT_BUTTON = new Font(FONT_FAMILY_EMOJI, Font.BOLD, 14);
    public static final Font FONT_BUTTON_COMPACT = new Font(FONT_FAMILY_UI, Font.BOLD, 12);
    public static final Font FONT_BUTTON_SMALL = new Font(FONT_FAMILY_EMOJI, Font.BOLD, 11);
    public static final Font FONT_EMOJI_MD = new Font(FONT_FAMILY_EMOJI, Font.PLAIN, 16);
    public static final Font FONT_EMOJI_LG = new Font(FONT_FAMILY_EMOJI, Font.PLAIN, 24);

    // ==================== DIMENSÕES E RAIOS ====================
    public static final int RADIUS_SM = 6;
    public static final int RADIUS_MD = 8;
    public static final int RADIUS_LG = 12;

    public static final Dimension BUTTON_DEFAULT = new Dimension(100, 40);
    public static final Dimension BUTTON_WIDE = new Dimension(120, 40);
    public static final Dimension BUTTON_COMPACT = new Dimension(120, 38);
    public static final Dimension BUTTON_COMPACT_MIN = new Dimension(100, 38);
    public static final Dimension BUTTON_SMALL = new Dimension(80, 30);
    public static final Dimension BUTTON_TILE = new Dimension(180, 170);
}
