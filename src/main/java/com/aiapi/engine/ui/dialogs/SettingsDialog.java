package com.aiapi.engine.ui.dialogs;

import com.aiapi.engine.model.AppSettings;
import com.aiapi.engine.service.StorageService;
import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

public class SettingsDialog extends JDialog {

    private final StorageService storageService;
    private JPasswordField apiKeyField;
    private JTextField     modelField;
    private JComboBox<String> themeCombo;
    private JSpinner       timeoutSpinner;
    private JCheckBox      relaxedSslCheck;

    public SettingsDialog(Frame owner, StorageService storageService) {
        super(owner, "Preferences", true);
        this.storageService = storageService;
        initUI();
        loadValues();
        pack();
        setMinimumSize(new Dimension(500, 360));
        setLocationRelativeTo(owner);
    }

    private void initUI() {
        setLayout(new BorderLayout(10, 10));
        getRootPane().setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JTabbedPane tabs = new JTabbedPane();

        // ── LLM / OpenAI ─────────────────────────────────────────────────────
        JPanel llm = new JPanel(new GridBagLayout());
        llm.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        addRow(llm, 0, "OpenAI API Key:",
                apiKeyField = new JPasswordField(40));
        addRow(llm, 1, "Model:",
                modelField = new JTextField());

        GridBagConstraints hint = labelConstraints();
        hint.gridy = 2; hint.gridwidth = 2;
        JLabel hintLabel = new JLabel("<html><i>Recommended: gpt-4o, gpt-4-turbo</i></html>");
        hintLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
        llm.add(hintLabel, hint);

        tabs.addTab("OpenAI / LLM", llm);

        // ── HTTP ──────────────────────────────────────────────────────────────
        JPanel http = new JPanel(new GridBagLayout());
        http.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        addRow(http, 0, "Request timeout (ms):",
                timeoutSpinner = new JSpinner(new SpinnerNumberModel(30000, 1000, 300000, 1000)));
        addRow(http, 1, "Relaxed SSL validation:",
                relaxedSslCheck = new JCheckBox());
        tabs.addTab("HTTP", http);

        // ── Appearance ────────────────────────────────────────────────────────
        JPanel ui = new JPanel(new GridBagLayout());
        ui.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        addRow(ui, 0, "Theme:", themeCombo = new JComboBox<>(new String[]{"dark", "light"}));
        tabs.addTab("Appearance", ui);

        add(tabs, BorderLayout.CENTER);

        // ── Buttons ───────────────────────────────────────────────────────────
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton save   = new JButton("Save");   save.addActionListener(e -> saveValues());
        JButton cancel = new JButton("Cancel"); cancel.addActionListener(e -> dispose());
        btns.add(cancel);
        btns.add(save);
        add(btns, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(save);
    }

    private void addRow(JPanel panel, int row, String label, JComponent field) {
        GridBagConstraints lc = labelConstraints(); lc.gridy = row;
        GridBagConstraints fc = fieldConstraints(); fc.gridy = row;
        panel.add(new JLabel(label), lc);
        panel.add(field, fc);
    }

    private void loadValues() {
        AppSettings s = storageService.getSettings();
        apiKeyField.setText(s.getOpenAiApiKey());
        modelField.setText(s.getOpenAiModel());
        themeCombo.setSelectedItem(s.getTheme());
        timeoutSpinner.setValue(s.getRequestTimeout());
        relaxedSslCheck.setSelected(s.isRelaxedSslValidation());
    }

    private void saveValues() {
        AppSettings s = storageService.getSettings();
        s.setOpenAiApiKey(new String(apiKeyField.getPassword()));
        s.setOpenAiModel(modelField.getText().trim());
        s.setTheme((String) themeCombo.getSelectedItem());
        s.setRequestTimeout((Integer) timeoutSpinner.getValue());
        s.setRelaxedSslValidation(relaxedSslCheck.isSelected());
        storageService.saveSettings();

        // Apply theme immediately — no restart needed
        try {
            if ("light".equalsIgnoreCase(s.getTheme())) FlatLightLaf.setup();
            else FlatDarculaLaf.setup();
            for (Window w : Window.getWindows()) SwingUtilities.updateComponentTreeUI(w);
        } catch (Exception ignored) {}

        JOptionPane.showMessageDialog(this, "Settings saved.", "Saved", JOptionPane.INFORMATION_MESSAGE);
        dispose();
    }

    private GridBagConstraints labelConstraints() {
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(6, 4, 6, 10);
        return c;
    }

    private GridBagConstraints fieldConstraints() {
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(6, 0, 6, 4);
        c.gridwidth = GridBagConstraints.REMAINDER;
        return c;
    }
}
