package com.aiapi.engine.ui.dialogs;

import com.aiapi.engine.model.ApiRequest;
import com.aiapi.engine.service.PostmanImportService;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.util.List;

public class ImportDialog extends JDialog {

    private final PostmanImportService importService;
    private boolean imported = false;

    public ImportDialog(Frame owner, PostmanImportService importService) {
        super(owner, "Import Postman Collection", true);
        this.importService = importService;
        initUI();
        pack();
        setMinimumSize(new Dimension(500, 200));
        setLocationRelativeTo(owner);
    }

    private void initUI() {
        setLayout(new BorderLayout(10, 10));
        getRootPane().setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JLabel info = new JLabel("<html><b>Import a Postman Collection (v2.0 / v2.1)</b><br>"
                + "Select a <code>.json</code> collection file exported from Postman.</html>");
        add(info, BorderLayout.NORTH);

        JPanel fileRow = new JPanel(new BorderLayout(8, 0));
        JTextField pathField = new JTextField();
        pathField.setEditable(false);
        JButton browseBtn = new JButton("Browse…");
        browseBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new FileNameExtensionFilter("JSON files", "json"));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                pathField.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        fileRow.add(pathField, BorderLayout.CENTER);
        fileRow.add(browseBtn, BorderLayout.EAST);
        add(fileRow, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton importBtn = new JButton("Import");
        importBtn.addActionListener(e -> {
            String path = pathField.getText();
            if (path.isBlank()) {
                JOptionPane.showMessageDialog(this, "Please select a file.", "No File", JOptionPane.WARNING_MESSAGE);
                return;
            }
            try {
                List<ApiRequest> result = importService.importCollection(new File(path).toPath());
                JOptionPane.showMessageDialog(this,
                        "Imported " + result.size() + " API(s) successfully.",
                        "Import Complete", JOptionPane.INFORMATION_MESSAGE);
                imported = true;
                dispose();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Import failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> dispose());
        btnPanel.add(cancelBtn);
        btnPanel.add(importBtn);
        add(btnPanel, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(importBtn);
    }

    public boolean isImported() { return imported; }
}
