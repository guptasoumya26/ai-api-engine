package com.aiapi.engine.ui.dialogs;

import com.aiapi.engine.model.ApiDependency;
import com.aiapi.engine.model.ApiRequest;
import com.aiapi.engine.service.StorageService;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Dialog for configuring a dependency: which parent API's response field feeds
 * into which target field (header / query-param / body) of the current API.
 */
public class DependencyDialog extends JDialog {

    private ApiDependency result;

    private JComboBox<ApiRequest> parentApiCombo;
    private JTextField responsePathField;
    private JComboBox<ApiDependency.TargetType> targetTypeCombo;
    private JTextField targetKeyField;

    public DependencyDialog(Frame owner, StorageService storageService, ApiRequest currentApi) {
        super(owner, "Add Dependency", true);
        initUI(storageService, currentApi);
        pack();
        setMinimumSize(new Dimension(480, 300));
        setLocationRelativeTo(owner);
    }

    private void initUI(StorageService storageService, ApiRequest currentApi) {
        setLayout(new BorderLayout(10, 10));
        getRootPane().setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints lc = new GridBagConstraints();
        lc.anchor = GridBagConstraints.WEST;
        lc.insets = new Insets(6, 4, 6, 8);
        GridBagConstraints fc = new GridBagConstraints();
        fc.fill = GridBagConstraints.HORIZONTAL;
        fc.weightx = 1;
        fc.insets = new Insets(6, 0, 6, 4);
        fc.gridwidth = GridBagConstraints.REMAINDER;

        // Parent API
        lc.gridy = 0; fc.gridy = 0;
        form.add(new JLabel("Parent API:"), lc);
        List<ApiRequest> allApis = storageService.getAllApis();
        allApis.removeIf(a -> a.getId().equals(currentApi.getId()));
        parentApiCombo = new JComboBox<>(allApis.toArray(new ApiRequest[0]));
        form.add(parentApiCombo, fc);

        // Response path (JSONPath)
        lc.gridy = 1; fc.gridy = 1;
        form.add(new JLabel("Response JSONPath:"), lc);
        responsePathField = new JTextField("$.fieldName");
        responsePathField.setToolTipText("JSONPath to extract from parent response, e.g. $.token or $.data.jwt");
        form.add(responsePathField, fc);

        // Target type
        lc.gridy = 2; fc.gridy = 2;
        form.add(new JLabel("Inject into:"), lc);
        targetTypeCombo = new JComboBox<>(ApiDependency.TargetType.values());
        form.add(targetTypeCombo, fc);

        // Target key
        lc.gridy = 3; fc.gridy = 3;
        form.add(new JLabel("Field name / key:"), lc);
        targetKeyField = new JTextField();
        targetKeyField.setToolTipText("Header name, query-param name, or dot-notation body path (e.g. user.token)");
        form.add(targetKeyField, fc);

        // Info label
        lc.gridy = 4; fc.gridy = 4; lc.gridwidth = 2;
        JLabel info = new JLabel("<html><i>When this API runs, the parent will be triggered automatically<br>"
                + "if its response is not already cached.</i></html>");
        info.setForeground(UIManager.getColor("Label.disabledForeground"));
        form.add(info, lc);

        add(form, BorderLayout.CENTER);

        // Buttons
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton ok = new JButton("Add");
        ok.addActionListener(e -> {
            if (!validate(storageService)) return;
            ApiRequest parent = (ApiRequest) parentApiCombo.getSelectedItem();
            result = new ApiDependency(
                    parent.getId(), parent.getName(),
                    responsePathField.getText().trim(),
                    (ApiDependency.TargetType) targetTypeCombo.getSelectedItem(),
                    targetKeyField.getText().trim()
            );
            dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(e -> dispose());
        btnPanel.add(cancel);
        btnPanel.add(ok);
        add(btnPanel, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);
    }

    private boolean validate(StorageService storageService) {
        if (parentApiCombo.getSelectedItem() == null) {
            JOptionPane.showMessageDialog(this, "Please select a parent API.", "Validation", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        if (responsePathField.getText().isBlank()) {
            JOptionPane.showMessageDialog(this, "Please enter a response JSONPath.", "Validation", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        if (targetKeyField.getText().isBlank()) {
            JOptionPane.showMessageDialog(this, "Please enter a target field name.", "Validation", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        return true;
    }

    public ApiDependency getResult() { return result; }
}
