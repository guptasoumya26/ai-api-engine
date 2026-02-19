package com.aiapi.engine.ui.panels;

import com.aiapi.engine.model.ApiResponse;
import com.aiapi.engine.model.ExecutionReport;
import com.aiapi.engine.service.ReportService;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.util.List;

public class ReportPanel extends JPanel {

    private final ReportService reportService;
    private DefaultTableModel reportModel;
    private DefaultTableModel detailModel;
    private JTable reportTable;
    private List<ExecutionReport> reports;

    public ReportPanel(ReportService reportService) {
        this.reportService = reportService;
        initUI();
    }

    private void initUI() {
        setLayout(new BorderLayout(5, 5));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JLabel title = new JLabel("Execution Reports");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        add(title, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        split.setDividerLocation(220);
        split.setDividerSize(5);

        // ── Report list ─────────────────────────────────────────────────────
        reportModel = new DefaultTableModel(
                new String[]{"Timestamp", "Type", "Total", "Success", "Failures", "Duration (ms)"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        reportTable = new JTable(reportModel);
        reportTable.setRowHeight(26);
        reportTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        reportTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showDetail(reportTable.getSelectedRow());
        });

        JPanel topPanel = new JPanel(new BorderLayout(5, 5));
        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> refresh());
        topPanel.add(new JScrollPane(reportTable), BorderLayout.CENTER);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        btnRow.add(refreshBtn);
        JButton exportBtn = new JButton("Export CSV");
        exportBtn.setToolTipText("Export selected report detail (or all summaries if none selected) to CSV");
        exportBtn.addActionListener(e -> exportCsv());
        btnRow.add(exportBtn);
        topPanel.add(btnRow, BorderLayout.SOUTH);
        split.setTopComponent(topPanel);

        // ── Detail table ────────────────────────────────────────────────────
        detailModel = new DefaultTableModel(
                new String[]{"API Name", "Method", "URL", "Status", "Time (ms)", "Success"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable detailTable = new JTable(detailModel);
        detailTable.setRowHeight(24);
        split.setBottomComponent(new JScrollPane(detailTable));

        add(split, BorderLayout.CENTER);
        refresh();
    }

    public void refresh() {
        reports = reportService.getReports();
        reportModel.setRowCount(0);
        for (ExecutionReport r : reports) {
            reportModel.addRow(new Object[]{
                r.getTimestamp(), r.getType(), r.getTotalApis(),
                r.getSuccessCount(), r.getFailureCount(), r.getTotalDurationMs()
            });
        }
    }

    private void exportCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files (*.csv)", "csv"));
        chooser.setSelectedFile(new File("api_report.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = chooser.getSelectedFile();
        if (!file.getName().endsWith(".csv")) file = new File(file.getAbsolutePath() + ".csv");

        int selectedRow = reportTable.getSelectedRow();
        try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
            if (selectedRow >= 0 && reports != null && selectedRow < reports.size()) {
                // Export detail rows for the selected report
                ExecutionReport report = reports.get(selectedRow);
                pw.println("API Name,Method,URL,Status Code,Time (ms),Success");
                if (report.getExecutions() != null) {
                    for (ApiResponse resp : report.getExecutions()) {
                        pw.printf("\"%s\",%s,\"%s\",%d,%d,%s%n",
                                esc(resp.getApiName()),
                                resp.getRequestMethod() != null ? resp.getRequestMethod() : "",
                                esc(resp.getRequestUrl()),
                                resp.getStatusCode(),
                                resp.getResponseTimeMs(),
                                resp.isSuccess() ? "Yes" : "No");
                    }
                }
            } else {
                // Export summary for all reports
                pw.println("Timestamp,Type,Total,Success,Failures,Duration (ms)");
                if (reports != null) {
                    for (ExecutionReport r : reports) {
                        pw.printf("\"%s\",%s,%d,%d,%d,%d%n",
                                esc(r.getTimestamp()),
                                r.getType(),
                                r.getTotalApis(),
                                r.getSuccessCount(),
                                r.getFailureCount(),
                                r.getTotalDurationMs());
                    }
                }
            }
            JOptionPane.showMessageDialog(this, "Exported to:\n" + file.getAbsolutePath(),
                    "Export Complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(),
                    "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("\"", "\"\"");
    }

    private void showDetail(int selectedRow) {
        detailModel.setRowCount(0);
        if (selectedRow < 0 || reports == null || selectedRow >= reports.size()) return;
        ExecutionReport report = reports.get(selectedRow);
        if (report.getExecutions() == null) return;
        for (ApiResponse resp : report.getExecutions()) {
            detailModel.addRow(new Object[]{
                resp.getApiName(),
                resp.getRequestMethod(),
                resp.getRequestUrl(),
                resp.getStatusCode(),
                resp.getResponseTimeMs(),
                resp.isSuccess() ? "✓" : "✗"
            });
        }
    }
}
