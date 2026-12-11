package com.vaultvision.ui;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Panel that paints a background image scaled to its size. The scaled copy is cached for smooth repaints. */
public final class BackgroundPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private final transient BufferedImage image;
    private transient BufferedImage scaled;

    public BackgroundPanel(BufferedImage image) {
        this.image = image;
        setBackground(new Color(245, 245, 245)); // used if the image failed to load
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (image == null || getWidth() <= 0 || getHeight() <= 0) return;
        if (scaled == null || scaled.getWidth() != getWidth() || scaled.getHeight() != getHeight()) {
            scaled = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = scaled.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.drawImage(image, 0, 0, getWidth(), getHeight(), null);
            g2.dispose();
        }
        g.drawImage(scaled, 0, 0, null);
    }
}
