package com.aiapi.engine.ui.panels;

import com.aiapi.engine.model.ApiRequest;
import com.aiapi.engine.service.StorageService;
import com.aiapi.engine.ui.MainFrame;

import javax.swing.*;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

public class ApiListPanel extends JPanel {

    private final StorageService storageService;
    private final MainFrame mainFrame;

    private JTree apiTree;
    private DefaultTreeModel treeModel;
    private DefaultMutableTreeNode root;
    private JTextField searchField;

    public ApiListPanel(StorageService storageService, MainFrame mainFrame) {
        this.storageService = storageService;
        this.mainFrame = mainFrame;
        initUI();
        refresh();
    }

    private void initUI() {
        setLayout(new BorderLayout(0, 4));
        setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        setPreferredSize(new Dimension(270, 0));

        // ── Header ──────────────────────────────────────────────────────────
        JLabel header = new JLabel("Collections");
        header.setFont(header.getFont().deriveFont(Font.BOLD, 14f));
        header.setBorder(BorderFactory.createEmptyBorder(2, 2, 4, 2));

        // ── Search ───────────────────────────────────────────────────────────
        searchField = new JTextField();
        searchField.putClientProperty("JTextField.placeholderText", "Search APIs…");
        searchField.addKeyListener(new KeyAdapter() {
            @Override public void keyReleased(KeyEvent e) { refresh(); }
        });

        // ── Toolbar ───────────────────────────────────────────────────────────
        JButton addBtn    = smallBtn("+", "New API",        e -> newApi());
        JButton delBtn    = smallBtn("−", "Delete selected", e -> deleteSelected());
        JButton runAllBtn = smallBtn("▶▶", "Run selected APIs (or all if none selected)",  e -> runAll());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 2));
        toolbar.add(addBtn);
        toolbar.add(delBtn);
        toolbar.add(runAllBtn);

        JPanel top = new JPanel(new BorderLayout(0, 3));
        top.add(header,      BorderLayout.NORTH);
        top.add(searchField, BorderLayout.CENTER);
        top.add(toolbar,     BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // ── Tree ──────────────────────────────────────────────────────────────
        root      = new DefaultMutableTreeNode("root");
        treeModel = new DefaultTreeModel(root);
        apiTree   = new JTree(treeModel);
        apiTree.setRootVisible(false);
        apiTree.setShowsRootHandles(true);
        apiTree.setCellRenderer(new ApiTreeCellRenderer());
        apiTree.setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 2));

        apiTree.getSelectionModel().setSelectionMode(TreeSelectionModel.DISCONTIGUOUS_TREE_SELECTION);

        apiTree.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                TreePath path = apiTree.getPathForLocation(e.getX(), e.getY());
                if (path == null) return;
                Object obj = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
                if (obj instanceof ApiRequest api) mainFrame.onApiSelected(api);
            }
        });

        JScrollPane scroll = new JScrollPane(apiTree);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);
    }

    public void refresh() {
        String filter = searchField != null ? searchField.getText().trim().toLowerCase() : "";
        root.removeAllChildren();

        List<ApiRequest> apis = storageService.getAllApis();
        Map<String, List<ApiRequest>> byCollection = new LinkedHashMap<>();

        for (ApiRequest api : apis) {
            boolean matches = filter.isEmpty()
                    || (api.getName() != null && api.getName().toLowerCase().contains(filter))
                    || (api.getUrl()  != null && api.getUrl().toLowerCase().contains(filter));
            if (!matches) continue;
            String col = api.getCollectionName() != null ? api.getCollectionName() : "Default";
            byCollection.computeIfAbsent(col, k -> new ArrayList<>()).add(api);
        }

        for (Map.Entry<String, List<ApiRequest>> entry : byCollection.entrySet()) {
            DefaultMutableTreeNode collNode = new DefaultMutableTreeNode(entry.getKey());
            for (ApiRequest api : entry.getValue())
                collNode.add(new DefaultMutableTreeNode(api));
            root.add(collNode);
        }

        treeModel.reload();
        for (int i = 0; i < apiTree.getRowCount(); i++) apiTree.expandRow(i);
    }

    private void newApi() {
        ApiRequest api = new ApiRequest();
        api.setName("New API");
        api.setUrl("https://");
        storageService.saveOrUpdateApi(api);
        refresh();
        mainFrame.onApiSelected(api);
    }

    private void deleteSelected() {
        TreePath path = apiTree.getSelectionPath();
        if (path == null) return;
        Object obj = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        if (!(obj instanceof ApiRequest api)) {
            JOptionPane.showMessageDialog(this, "Select an API to delete.", "Delete", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete \"" + api.getName() + "\"?", "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            storageService.deleteApi(api.getId());
            refresh();
        }
    }

    private void runAll() {
        List<ApiRequest> toRun = getSelectedApis();
        if (toRun.isEmpty()) toRun = storageService.getAllApis();
        if (toRun.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No APIs saved.", "Run", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        mainFrame.runAllApis(toRun);
    }

    private List<ApiRequest> getSelectedApis() {
        List<ApiRequest> selected = new ArrayList<>();
        TreePath[] paths = apiTree.getSelectionPaths();
        if (paths == null) return selected;
        for (TreePath path : paths) {
            Object obj = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
            if (obj instanceof ApiRequest api) selected.add(api);
        }
        return selected;
    }

    private JButton smallBtn(String label, String tooltip, ActionListener action) {
        JButton btn = new JButton(label);
        btn.setToolTipText(tooltip);
        btn.setMargin(new Insets(2, 8, 2, 8));
        btn.addActionListener(action);
        return btn;
    }

    // ── Custom tree cell renderer ──────────────────────────────────────────────

    private static class ApiTreeCellRenderer extends DefaultTreeCellRenderer {

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value,
                boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {
            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);

            Object obj = ((DefaultMutableTreeNode) value).getUserObject();
            if (obj instanceof ApiRequest api) {
                String method = api.getMethod() != null ? api.getMethod() : "GET";
                setText("<html><b>" + coloredMethod(method) + "</b>&nbsp;&nbsp;" +
                        escapeHtml(api.getName()) + "</html>");
                setIcon(null);
            } else {
                setIcon(UIManager.getIcon(expanded ? "Tree.openIcon" : "Tree.closedIcon"));
            }
            return this;
        }

        private String coloredMethod(String method) {
            String color = switch (method) {
                case "POST"   -> "#42A5F5";
                case "PUT"    -> "#FFA726";
                case "DELETE" -> "#EF5350";
                case "PATCH"  -> "#AB47BC";
                default       -> "#66BB6A";   // GET
            };
            return "<font color='" + color + "'>" + method + "</font>";
        }

        private String escapeHtml(String s) {
            if (s == null) return "";
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }
}
