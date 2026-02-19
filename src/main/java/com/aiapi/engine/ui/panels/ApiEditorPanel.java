package com.aiapi.engine.ui.panels;

import com.aiapi.engine.model.*;
import com.aiapi.engine.service.*;
import com.aiapi.engine.ui.MainFrame;
import com.aiapi.engine.ui.dialogs.DependencyDialog;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;

public class ApiEditorPanel extends JPanel {

    private final StorageService     storageService;
    private final ApiExecutorService executorService;
    private final ReportService      reportService;
    private final MainFrame          mainFrame;

    private ApiRequest currentApi;

    // Request line
    private JTextField   nameField;
    private JComboBox<String> methodCombo;
    private JTextField   urlField;
    private JButton      sendBtn;
    private JButton      saveBtn;

    // Sub-tabs
    private DefaultTableModel headersModel;
    private DefaultTableModel paramsModel;
    private RSyntaxTextArea   bodyEditor;
    private DefaultListModel<ApiDependency> depListModel;
    private JTextArea    descArea;

    public ApiEditorPanel(StorageService storageService, ApiExecutorService executorService,
                          ReportService reportService, MainFrame mainFrame) {
        this.storageService  = storageService;
        this.executorService = executorService;
        this.reportService   = reportService;
        this.mainFrame       = mainFrame;
        initUI();
    }

    private void initUI() {
        setLayout(new BorderLayout(0, 4));
        setBorder(BorderFactory.createEmptyBorder(6, 6, 4, 6));

        // ── Name row ──────────────────────────────────────────────────────────
        JPanel nameRow = new JPanel(new BorderLayout(6, 0));
        nameField = new JTextField("Select or create an API");
        nameField.setFont(nameField.getFont().deriveFont(Font.BOLD, 15f));
        nameField.putClientProperty("JTextField.placeholderText", "API Name");
        saveBtn = new JButton("Save");
        saveBtn.addActionListener(e -> saveCurrentApi());
        nameRow.add(nameField, BorderLayout.CENTER);
        nameRow.add(saveBtn,   BorderLayout.EAST);

        // ── URL row ────────────────────────────────────────────────────────────
        JPanel urlRow = new JPanel(new BorderLayout(6, 0));
        methodCombo = new JComboBox<>(new String[]{"GET","POST","PUT","DELETE","PATCH","HEAD","OPTIONS"});
        methodCombo.setPreferredSize(new Dimension(95, 34));
        methodCombo.setFont(methodCombo.getFont().deriveFont(Font.BOLD));

        urlField = new JTextField();
        urlField.putClientProperty("JTextField.placeholderText", "https://api.example.com/endpoint");
        urlField.setFont(urlField.getFont().deriveFont(13f));

        sendBtn = new JButton("  Send  ");
        sendBtn.setBackground(new Color(33, 150, 243));
        sendBtn.setForeground(Color.WHITE);
        sendBtn.setFocusPainted(false);
        sendBtn.setFont(sendBtn.getFont().deriveFont(Font.BOLD));
        sendBtn.addActionListener(e -> sendRequest());

        urlRow.add(methodCombo, BorderLayout.WEST);
        urlRow.add(urlField,    BorderLayout.CENTER);
        urlRow.add(sendBtn,     BorderLayout.EAST);

        JPanel top = new JPanel(new GridLayout(2, 1, 0, 5));
        top.add(nameRow);
        top.add(urlRow);
        add(top, BorderLayout.NORTH);

        // ── Sub-tabs ──────────────────────────────────────────────────────────
        JTabbedPane tabs = new JTabbedPane();

        headersModel = kvModel();
        tabs.addTab("Headers", kvPanel(headersModel));

        paramsModel = kvModel();
        tabs.addTab("Params", kvPanel(paramsModel));

        bodyEditor = new RSyntaxTextArea(8, 60);
        bodyEditor.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JSON);
        bodyEditor.setCodeFoldingEnabled(true);
        bodyEditor.setAutoIndentEnabled(true);
        bodyEditor.setAntiAliasingEnabled(true);
        applyEditorTheme(bodyEditor);
        tabs.addTab("Body", new RTextScrollPane(bodyEditor));

        tabs.addTab("Dependencies", buildDependencyPanel());

        descArea = new JTextArea(4, 40);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        tabs.addTab("Description", new JScrollPane(descArea));

        add(tabs, BorderLayout.CENTER);
    }

    // ── Dependency panel ──────────────────────────────────────────────────────

    private JPanel buildDependencyPanel() {
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        JLabel lbl = new JLabel("<html><b>Dependencies</b> — parent APIs whose response fields are injected here.</html>");
        p.add(lbl, BorderLayout.NORTH);

        depListModel = new DefaultListModel<>();
        JList<ApiDependency> list = new JList<>(depListModel);
        p.add(new JScrollPane(list), BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        JButton add = new JButton("+ Add");
        add.addActionListener(e -> addDependency());
        JButton rem = new JButton("− Remove");
        rem.addActionListener(e -> {
            int idx = list.getSelectedIndex();
            if (idx >= 0) depListModel.remove(idx);
        });
        btns.add(add);
        btns.add(rem);
        p.add(btns, BorderLayout.SOUTH);
        return p;
    }

    private void addDependency() {
        if (currentApi == null) return;
        DependencyDialog dlg = new DependencyDialog(
                (Frame) SwingUtilities.getWindowAncestor(this), storageService, currentApi);
        dlg.setVisible(true);
        if (dlg.getResult() != null) depListModel.addElement(dlg.getResult());
    }

    // ── Load / Save ───────────────────────────────────────────────────────────

    public void loadApi(ApiRequest api) {
        currentApi = api;
        nameField.setText(nvl(api.getName()));
        urlField.setText(nvl(api.getUrl()));
        methodCombo.setSelectedItem(api.getMethod() != null ? api.getMethod() : "GET");

        headersModel.setRowCount(0);
        if (api.getHeaders() != null) api.getHeaders().forEach((k, v) -> headersModel.addRow(new Object[]{k, v}));

        paramsModel.setRowCount(0);
        if (api.getQueryParams() != null) api.getQueryParams().forEach((k, v) -> paramsModel.addRow(new Object[]{k, v}));

        bodyEditor.setText(nvl(api.getBody()));
        bodyEditor.setCaretPosition(0);

        depListModel.clear();
        if (api.getDependencies() != null) api.getDependencies().forEach(depListModel::addElement);

        descArea.setText(nvl(api.getDescription()));
    }

    private void saveCurrentApi() {
        if (currentApi == null) currentApi = new ApiRequest();

        currentApi.setName(nameField.getText().trim());
        currentApi.setUrl(urlField.getText().trim());
        currentApi.setMethod((String) methodCombo.getSelectedItem());
        currentApi.setDescription(descArea.getText());
        currentApi.setUpdatedAt(LocalDateTime.now().toString());

        currentApi.setHeaders(collectKV(headersModel));
        currentApi.setQueryParams(collectKV(paramsModel));
        currentApi.setBody(bodyEditor.getText());

        List<ApiDependency> deps = new ArrayList<>();
        for (int i = 0; i < depListModel.getSize(); i++) deps.add(depListModel.getElementAt(i));
        currentApi.setDependencies(deps);

        storageService.saveOrUpdateApi(currentApi);
        mainFrame.refreshApiList();
        JOptionPane.showMessageDialog(this, "API saved.", "Saved", JOptionPane.INFORMATION_MESSAGE);
    }

    // ── Send request ──────────────────────────────────────────────────────────

    private void sendRequest() {
        if (currentApi == null) {
            JOptionPane.showMessageDialog(this, "No API loaded.", "Send", JOptionPane.WARNING_MESSAGE);
            return;
        }
        saveCurrentApi();
        sendBtn.setEnabled(false);
        sendBtn.setText("…");

        new SwingWorker<ApiResponse, Void>() {
            @Override protected ApiResponse doInBackground() {
                return executorService.execute(currentApi);
            }
            @Override protected void done() {
                try {
                    ApiResponse resp = get();
                    mainFrame.onResponseReceived(resp);
                    // Persist single-run report
                    ExecutionReport report = new ExecutionReport();
                    report.setId(UUID.randomUUID().toString());
                    report.setTimestamp(LocalDateTime.now().toString());
                    report.setType(ExecutionReport.ReportType.SINGLE);
                    report.addExecution(resp);
                    reportService.saveReport(report);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(ApiEditorPanel.this,
                            "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    sendBtn.setEnabled(true);
                    sendBtn.setText("  Send  ");
                }
            }
        }.execute();
    }

    /** Called by MainFrame when the user clicks "Run All" from the list panel. */
    public void runAll(List<ApiRequest> apis) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Run all " + apis.size() + " APIs?", "Run All", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        sendBtn.setEnabled(false);
        new SwingWorker<ExecutionReport, Void>() {
            @Override protected ExecutionReport doInBackground() {
                return executorService.executeAll(apis);
            }
            @Override protected void done() {
                try {
                    ExecutionReport r = get();
                    JOptionPane.showMessageDialog(ApiEditorPanel.this,
                            String.format("Done  ✓ %d  ✗ %d  (total %d ms)",
                                    r.getSuccessCount(), r.getFailureCount(), r.getTotalDurationMs()),
                            "Run All Complete", JOptionPane.INFORMATION_MESSAGE);
                    mainFrame.switchToReports();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(ApiEditorPanel.this,
                            "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    sendBtn.setEnabled(true);
                }
            }
        }.execute();
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private DefaultTableModel kvModel() {
        return new DefaultTableModel(new String[]{"Key", "Value"}, 0);
    }

    private JPanel kvPanel(DefaultTableModel model) {
        JPanel p = new JPanel(new BorderLayout());
        JTable table = new JTable(model);
        table.setRowHeight(26);
        p.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 3));
        JButton add = new JButton("+ Add");
        add.addActionListener(e -> model.addRow(new Object[]{"", ""}));
        JButton rem = new JButton("− Remove");
        rem.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) model.removeRow(row);
        });
        btns.add(add);
        btns.add(rem);
        p.add(btns, BorderLayout.SOUTH);
        return p;
    }

    private Map<String, String> collectKV(DefaultTableModel model) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < model.getRowCount(); i++) {
            String k = (String) model.getValueAt(i, 0);
            String v = (String) model.getValueAt(i, 1);
            if (k != null && !k.isBlank()) map.put(k.trim(), v != null ? v : "");
        }
        return map;
    }

    private String nvl(String s) { return s != null ? s : ""; }

    private void applyEditorTheme(RSyntaxTextArea area) {
        try {
            InputStream in = getClass().getResourceAsStream(
                    "/org/fife/ui/rsyntaxtextarea/themes/dark.xml");
            if (in != null) Theme.load(in).apply(area);
        } catch (IOException ignored) {}
    }
}
