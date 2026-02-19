package com.aiapi.engine.ui.panels;

import com.aiapi.engine.model.ApiResponse;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;

public class ResponsePanel extends JPanel {

    private JLabel statusLabel;
    private JLabel timeLabel;
    private JLabel sizeLabel;
    private RSyntaxTextArea bodyArea;
    private DefaultTableModel headersModel;
    private JLabel placeholderLabel;
    private JTabbedPane tabs;

    public ResponsePanel() {
        initUI();
        showPlaceholder();
    }

    private void initUI() {
        setLayout(new BorderLayout(0, 0));
        setBorder(BorderFactory.createEmptyBorder(4, 5, 4, 5));

        // ── Status bar ──────────────────────────────────────────────────────
        JPanel statusBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        statusBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0,
                UIManager.getColor("Separator.foreground")));

        statusLabel = new JLabel("Status: —");
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD));

        timeLabel = new JLabel("Time: —");
        sizeLabel = new JLabel("Size: —");

        statusBar.add(statusLabel);
        statusBar.add(new JSeparator(JSeparator.VERTICAL));
        statusBar.add(timeLabel);
        statusBar.add(new JSeparator(JSeparator.VERTICAL));
        statusBar.add(sizeLabel);

        add(statusBar, BorderLayout.NORTH);

        // ── Placeholder ─────────────────────────────────────────────────────
        placeholderLabel = new JLabel("Send a request to see the response here.", SwingConstants.CENTER);
        placeholderLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
        placeholderLabel.setFont(placeholderLabel.getFont().deriveFont(14f));

        // ── Tabs ────────────────────────────────────────────────────────────
        tabs = new JTabbedPane();

        bodyArea = new RSyntaxTextArea();
        bodyArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JSON);
        bodyArea.setCodeFoldingEnabled(true);
        bodyArea.setEditable(false);
        bodyArea.setAntiAliasingEnabled(true);
        applyEditorTheme(bodyArea);

        tabs.addTab("Body", new RTextScrollPane(bodyArea));

        headersModel = new DefaultTableModel(new String[]{"Header", "Value"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable headersTable = new JTable(headersModel);
        headersTable.setRowHeight(24);
        tabs.addTab("Headers", new JScrollPane(headersTable));
    }

    public void showResponse(ApiResponse response) {
        remove(placeholderLabel);
        add(tabs, BorderLayout.CENTER);

        // Status label with colour
        int code = response.getStatusCode();
        String statusText = code + (response.isSuccess() ? " OK" : " ERROR");
        if (!response.isSuccess() && response.getErrorMessage() != null) {
            statusText = "ERROR: " + response.getErrorMessage();
        }
        statusLabel.setText("Status: " + statusText);
        statusLabel.setForeground(response.isSuccess()
                ? new Color(76, 175, 80)   // green
                : new Color(244, 67, 54));  // red

        timeLabel.setText("Time: " + response.getResponseTimeMs() + " ms");

        String body = response.getBody() != null ? response.getBody() : "";
        sizeLabel.setText("Size: " + body.length() + " B");
        bodyArea.setText(body);
        bodyArea.setCaretPosition(0);

        headersModel.setRowCount(0);
        if (response.getHeaders() != null)
            response.getHeaders().forEach((k, v) -> headersModel.addRow(new Object[]{k, v}));

        revalidate();
        repaint();
    }

    private void showPlaceholder() {
        add(placeholderLabel, BorderLayout.CENTER);
    }

    private void applyEditorTheme(RSyntaxTextArea area) {
        try {
            InputStream in = getClass().getResourceAsStream("/org/fife/ui/rsyntaxtextarea/themes/dark.xml");
            if (in != null) Theme.load(in).apply(area);
        } catch (IOException ignored) {}
    }
}
