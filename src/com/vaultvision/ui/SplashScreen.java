package com.vaultvision.ui;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;

/** Logo window shown at startup; runs the given action once it closes. */
public final class SplashScreen extends JWindow {

    private static final long serialVersionUID = 1L;
    private final int durationMillis;

    public SplashScreen(BufferedImage logo, int durationMillis) {
        this.durationMillis = durationMillis;
        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Color.WHITE);
        content.setBorder(BorderFactory.createLineBorder(new Color(156, 20, 20), 10));

        JLabel logoLabel = logo != null ? new JLabel(new ImageIcon(logo)) : new JLabel("Vault Vision", SwingConstants.CENTER);
        logoLabel.setFont(new Font("Arial", Font.BOLD, 36));
        JLabel tagline = new JLabel("Secure. Simple. Smart.", SwingConstants.CENTER);
        tagline.setFont(new Font("Times New Roman", Font.BOLD, 24));
        tagline.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));

        content.add(logoLabel, BorderLayout.CENTER);
        content.add(tagline, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(500, 300);
        setLocationRelativeTo(null);
    }

    public void showThen(Runnable next) {
        setVisible(true);
        Timer timer = new Timer(durationMillis, e -> {
            dispose();
            next.run();
        });
        timer.setRepeats(false);
        timer.start();
    }
}
