package com.vaultvision;

import com.vaultvision.config.AppConfig;
import com.vaultvision.db.AccountRepository;
import com.vaultvision.db.Database;
import com.vaultvision.security.Crypto;
import com.vaultvision.service.BankService;
import com.vaultvision.ui.MainWindow;
import com.vaultvision.ui.SplashScreen;

import javax.imageio.ImageIO;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;

/** Entry point: splash screen, then load configuration, connect to MySQL and open the main window. */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // fall back to the default look and feel
            }
            new SplashScreen(loadImage("logo.png"), 3000).showThen(App::start);
        });
    }

    private static void start() {
        AppConfig config;
        try {
            config = AppConfig.load();
            if (!config.hasMasterKey()) {
                config.saveMasterKey(Crypto.generateMasterKey());
                JOptionPane.showMessageDialog(null,
                        "A new encryption key was generated and saved in config/app.properties.\n\n"
                                + "Keep a backup of that file. Without the key, saved customer details cannot be read.",
                        "Vault Vision", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (AppConfig.ConfigException e) {
            fatal(e.getMessage());
            return;
        }

        Crypto crypto;
        try {
            crypto = new Crypto(config.get(AppConfig.MASTER_KEY));
        } catch (IllegalArgumentException e) {
            fatal("Invalid encryption key in config/app.properties:\n" + e.getMessage());
            return;
        }

        Database db = new Database(config.get("db.url"), config.get("db.user"), config.get("db.password"));
        Runtime.getRuntime().addShutdownHook(new Thread(db::close));
        BankService bank = new BankService(new AccountRepository(db, crypto),
                config.getInt("security.max_pin_attempts", 3),
                config.getInt("security.lockout_minutes", 5));

        MainWindow window = new MainWindow(bank, loadImage("background.jpg"));
        window.setVisible(true);

        // Check the database straight away so problems show up before the first button click
        try {
            db.get();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(window,
                    BankService.databaseError(e).getMessage()
                            + "\n\nFix this and simply try again; there is no need to restart the app.",
                    "Database Connection", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static void fatal(String message) {
        JOptionPane.showMessageDialog(null, message, "Vault Vision - Cannot Start", JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }

    /** Loads an image bundled in resources/images (works from IntelliJ and from a JAR). */
    public static BufferedImage loadImage(String name) {
        URL url = App.class.getResource("/images/" + name);
        if (url == null) {
            System.err.println("Image not found on classpath: /images/" + name
                    + " (is the 'resources' folder marked as a Resources Root?)");
            return null;
        }
        try {
            return ImageIO.read(url);
        } catch (IOException e) {
            System.err.println("Could not read image " + name + ": " + e.getMessage());
            return null;
        }
    }
}
