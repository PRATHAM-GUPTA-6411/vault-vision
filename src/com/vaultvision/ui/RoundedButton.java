package com.vaultvision.ui;

import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** Orange pill-shaped button that darkens slightly on hover and press. */
public final class RoundedButton extends JButton {

    private static final long serialVersionUID = 1L;
    private static final Color BASE = new Color(0xFFBC59);
    private static final Color HOVER = new Color(0xF5A93A);
    private static final Color PRESSED = new Color(0xE0952A);

    public RoundedButton(String text) {
        super(text);
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setForeground(Color.BLACK);
        setFont(new Font("Arial", Font.BOLD, 16));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setRolloverEnabled(true);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color fill = getModel().isPressed() ? PRESSED : getModel().isRollover() ? HOVER : BASE;
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 30, 30);
        g2.dispose();
        super.paintComponent(g);
    }
}
