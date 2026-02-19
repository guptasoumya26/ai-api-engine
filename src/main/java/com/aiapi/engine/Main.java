package com.aiapi.engine;

import com.aiapi.engine.service.StorageService;
import com.aiapi.engine.ui.MainFrame;
import com.aiapi.engine.ui.SplashScreen;
import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.plaf.InsetsUIResource;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class Main {

    public static void main(String[] args) throws Exception {
        // 1. Show splash screen
        final SplashScreen[] ref = {null};
        SwingUtilities.invokeAndWait(() -> {
            ref[0] = new SplashScreen();
            ref[0].setVisible(true);
        });
        SplashScreen splash = ref[0];

        // 2. Seed settings from application.properties
        splash.setProgress(25, "Loading settings…");
        seedSettingsFromProperties();
        Thread.sleep(220);

        // 3. Apply FlatLaf theme
        splash.setProgress(55, "Applying theme…");
        SwingUtilities.invokeAndWait(() -> applyTheme());
        Thread.sleep(220);

        // 4. Build main UI (pre-warm on EDT)
        splash.setProgress(85, "Building interface…");
        Thread.sleep(280);

        splash.setProgress(100, "Ready!");

        // 5. Show start button and wait for user click
        splash.showStartButton();
        splash.awaitStart();

        // 6. Launch main window, close splash
        SwingUtilities.invokeLater(() -> {
            splash.dispose();
            new MainFrame().setVisible(true);
        });
    }

    /**
     * Reads application.properties from the classpath and populates StorageService
     * settings if the OpenAI key is not already persisted.
     */
    private static void seedSettingsFromProperties() {
        try (InputStream in = Main.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (in == null) return;

            Properties props = new Properties();
            props.load(in);

            StorageService storage = new StorageService();
            com.aiapi.engine.model.AppSettings settings = storage.getSettings();

            // Only overwrite if blank (respect user edits via Settings dialog)
            String key = props.getProperty("OPENAI_API_KEY", "").trim();
            if (!key.isEmpty() && (settings.getOpenAiApiKey() == null || settings.getOpenAiApiKey().isBlank())) {
                settings.setOpenAiApiKey(key);
                storage.saveSettings();
            }

            String model = props.getProperty("openai.model", "").trim();
            if (!model.isEmpty()) {
                settings.setOpenAiModel(model);
                storage.saveSettings();
            }

            String theme = props.getProperty("app.theme", "").trim();
            if (!theme.isEmpty()) {
                settings.setTheme(theme);
                storage.saveSettings();
            }

        } catch (IOException ignored) {}
    }

    private static void applyTheme() {
        try {
            StorageService storage = new StorageService();
            String theme = storage.getSettings().getTheme();

            if ("light".equalsIgnoreCase(theme)) FlatLightLaf.setup();
            else                                  FlatDarculaLaf.setup();

            // FlatLaf fine-tuning
            UIManager.put("Button.arc",              6);
            UIManager.put("Component.arc",           6);
            UIManager.put("TextComponent.arc",       6);
            UIManager.put("ScrollBar.thumbArc",      999);
            UIManager.put("ScrollBar.thumbInsets",   new InsetsUIResource(2, 2, 2, 2));
            UIManager.put("TabbedPane.tabSeparatorsFullHeight", true);

        } catch (Exception e) {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) {}
        }
    }
}
