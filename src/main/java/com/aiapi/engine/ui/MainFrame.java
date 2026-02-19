package com.aiapi.engine.ui;

import com.aiapi.engine.model.ApiRequest;
import com.aiapi.engine.model.ApiResponse;
import com.aiapi.engine.service.*;
import com.aiapi.engine.ui.dialogs.ImportDialog;
import com.aiapi.engine.ui.dialogs.SettingsDialog;
import com.aiapi.engine.ui.panels.*;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class MainFrame extends JFrame {

    // Services (shared singletons)
    private final StorageService      storageService;
    private final ReportService       reportService;
    private final ApiExecutorService  executorService;
    private final PostmanImportService importService;
    private final TokenBudgetService  tokenBudgetService;
    private final LLMService          llmService;

    // Panels
    private ApiListPanel   apiListPanel;
    private ApiEditorPanel apiEditorPanel;
    private ResponsePanel  responsePanel;
    private ChatPanel      chatPanel;
    private ReportPanel    reportPanel;

    private JTabbedPane mainTabs;

    public MainFrame() {
        storageService     = new StorageService();
        reportService      = new ReportService(storageService);
        executorService    = new ApiExecutorService(storageService, reportService);
        importService      = new PostmanImportService(storageService);
        tokenBudgetService = new TokenBudgetService();
        llmService         = new LLMService(storageService, executorService, reportService, tokenBudgetService);

        initUI();
    }

    private void initUI() {
        setTitle("AI API Engine");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1440, 920);
        setMinimumSize(new Dimension(1024, 700));
        setLocationRelativeTo(null);
        setJMenuBar(buildMenuBar());

        // ── Left: API list (fixed width) ──────────────────────────────────────
        apiListPanel = new ApiListPanel(storageService, this);

        // ── Right: tabbed area ────────────────────────────────────────────────
        mainTabs = new JTabbedPane(JTabbedPane.TOP);
        mainTabs.setFont(mainTabs.getFont().deriveFont(Font.PLAIN, 13f));

        // Tab 0 — API Studio (editor + response)
        apiEditorPanel = new ApiEditorPanel(storageService, executorService, reportService, this);
        responsePanel  = new ResponsePanel();
        JSplitPane studioSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, apiEditorPanel, responsePanel);
        studioSplit.setDividerLocation(440);
        studioSplit.setDividerSize(5);
        studioSplit.setResizeWeight(0.55);
        mainTabs.addTab("  API Studio  ", studioSplit);

        // Tab 1 — AI Chat
        chatPanel = new ChatPanel(llmService, storageService, this, tokenBudgetService);
        mainTabs.addTab("  AI Chat  ", chatPanel);

        // Tab 2 — Reports
        reportPanel = new ReportPanel(reportService);
        mainTabs.addTab("  Reports  ", reportPanel);

        // ── Main horizontal split ─────────────────────────────────────────────
        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, apiListPanel, mainTabs);
        mainSplit.setDividerLocation(275);
        mainSplit.setDividerSize(5);

        add(mainSplit, BorderLayout.CENTER);

        // ── Status bar ────────────────────────────────────────────────────────
        JLabel statusBar = new JLabel("  Ready — AI API Engine v1.0");
        statusBar.setFont(statusBar.getFont().deriveFont(11f));
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(3, 6, 3, 6)));
        add(statusBar, BorderLayout.SOUTH);
    }

    // ── Menu bar ──────────────────────────────────────────────────────────────

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        // File
        JMenu file = new JMenu("File");
        JMenuItem impItem = new JMenuItem("Import Postman Collection…");
        impItem.addActionListener(e -> openImportDialog());
        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(e -> System.exit(0));
        file.add(impItem);
        file.addSeparator();
        file.add(exitItem);
        bar.add(file);

        // Settings
        JMenu settings = new JMenu("Settings");
        JMenuItem prefs = new JMenuItem("Preferences…");
        prefs.addActionListener(e -> openSettingsDialog());
        settings.add(prefs);
        bar.add(settings);

        // Help
        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "<html><b>AI API Engine v1.0</b><br>"
                + "Intelligent REST API testing with LLM-powered chat.<br><br>"
                + "Mock APIs: <a href=''>https://restful-api.dev/</a></html>",
                "About", JOptionPane.INFORMATION_MESSAGE));
        help.add(about);
        bar.add(help);

        return bar;
    }

    // ── Public callbacks (called by child panels) ──────────────────────────────

    /** Called when the user selects an API from the list panel */
    public void onApiSelected(ApiRequest api) {
        apiEditorPanel.loadApi(api);
        mainTabs.setSelectedIndex(0);
    }

    /** Called when an API execution finishes */
    public void onResponseReceived(ApiResponse response) {
        responsePanel.showResponse(response);
    }

    /** Refresh the API list sidebar */
    public void refreshApiList() {
        apiListPanel.refresh();
    }

    /** Trigger batch run from the list panel's "Run All" button */
    public void runAllApis(List<ApiRequest> apis) {
        mainTabs.setSelectedIndex(0);
        apiEditorPanel.runAll(apis);
    }

    /** Switch to the Reports tab and refresh it */
    public void switchToReports() {
        reportPanel.refresh();
        mainTabs.setSelectedIndex(2);
    }

    // ── Dialogs ───────────────────────────────────────────────────────────────

    private void openImportDialog() {
        ImportDialog dlg = new ImportDialog(this, importService);
        dlg.setVisible(true);
        if (dlg.isImported()) apiListPanel.refresh();
    }

    private void openSettingsDialog() {
        new SettingsDialog(this, storageService).setVisible(true);
    }
}
