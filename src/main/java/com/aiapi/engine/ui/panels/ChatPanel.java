package com.aiapi.engine.ui.panels;

import com.aiapi.engine.service.LLMService;
import com.aiapi.engine.service.StorageService;
import com.aiapi.engine.service.TokenBudgetService;
import com.aiapi.engine.ui.MainFrame;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/**
 * LLM chat panel. Maintains conversation history and streams tool-use feedback.
 * All HTTP calls are made on a SwingWorker background thread.
 */
public class ChatPanel extends JPanel {

    private final LLMService         llmService;
    private final StorageService     storageService;
    private final MainFrame          mainFrame;
    private final TokenBudgetService tokenBudget;

    private JTextPane chatPane;
    private StyledDocument doc;
    private JTextField inputField;
    private JButton sendBtn;
    private JButton clearBtn;
    private JLabel  statusLabel;
    private JLabel  tokenLabel;

    /** Mutable conversation history sent to the Anthropic API */
    private final List<Map<String, Object>> history = new ArrayList<>();

    // Styles
    private Style userStyle;
    private Style assistantStyle;
    private Style toolStyle;
    private Style errorStyle;

    public ChatPanel(LLMService llmService, StorageService storageService,
                     MainFrame mainFrame, TokenBudgetService tokenBudget) {
        this.llmService    = llmService;
        this.storageService = storageService;
        this.mainFrame     = mainFrame;
        this.tokenBudget   = tokenBudget;
        initUI();
    }

    private void initUI() {
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        // ── Header ────────────────────────────────────────────────────────────
        JPanel header = new JPanel(new BorderLayout());
        JLabel title = new JLabel("AI Chat  —  ask the assistant to trigger, inspect, or compare APIs");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
        clearBtn = new JButton("Clear");
        clearBtn.addActionListener(e -> clearChat());
        header.add(title, BorderLayout.CENTER);
        header.add(clearBtn, BorderLayout.EAST);

        // ── Token budget bar ──────────────────────────────────────────────────
        JPanel tokenBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
        tokenLabel = new JLabel(buildTokenText());
        tokenLabel.setFont(tokenLabel.getFont().deriveFont(11f));
        tokenBar.add(tokenLabel);

        // Refresh token display every 2 seconds.
        new javax.swing.Timer(2000, e -> refreshTokenBar()).start();

        JPanel northPanel = new JPanel(new BorderLayout(0, 2));
        northPanel.add(header,   BorderLayout.NORTH);
        northPanel.add(tokenBar, BorderLayout.SOUTH);
        add(northPanel, BorderLayout.NORTH);

        // ── Chat pane ─────────────────────────────────────────────────────────
        chatPane = new JTextPane();
        chatPane.setEditable(false);
        doc = chatPane.getStyledDocument();
        initStyles();

        JScrollPane scroll = new JScrollPane(chatPane);
        scroll.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Separator.foreground")));
        add(scroll, BorderLayout.CENTER);

        // ── Input area ────────────────────────────────────────────────────────
        JPanel bottom = new JPanel(new BorderLayout(6, 4));

        statusLabel = new JLabel(" ");
        statusLabel.setFont(statusLabel.getFont().deriveFont(11f));
        statusLabel.setForeground(UIManager.getColor("Label.disabledForeground"));

        inputField = new JTextField();
        inputField.putClientProperty("JTextField.placeholderText",
                "Ask me to run an API, e.g. \"Run Get All Objects\"…");
        inputField.addActionListener(e -> submitMessage());

        sendBtn = new JButton("Send");
        sendBtn.setBackground(new Color(33, 150, 243));
        sendBtn.setForeground(Color.WHITE);
        sendBtn.setFocusPainted(false);
        sendBtn.setFont(sendBtn.getFont().deriveFont(Font.BOLD));
        sendBtn.addActionListener(e -> submitMessage());

        bottom.add(statusLabel,  BorderLayout.NORTH);
        bottom.add(inputField,   BorderLayout.CENTER);
        bottom.add(sendBtn,      BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        // Welcome message
        appendAssistant("Hello! I can help you interact with your saved APIs. "
                + "Try asking me to run an API, modify a parameter, or list all available APIs.\n\n");
    }

    // ── Submit user message ────────────────────────────────────────────────────

    private void submitMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        inputField.setText("");
        appendUser(text + "\n\n");

        // Add to OpenAI conversation history
        Map<String, Object> userMsg = new LinkedHashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", text);
        history.add(userMsg);

        setInputEnabled(false);
        setStatus("Thinking…");

        new SwingWorker<String, String>() {
            @Override
            protected String doInBackground() {
                return llmService.chat(history, toolMsg -> publish(toolMsg));
            }

            @Override
            protected void process(List<String> chunks) {
                for (String chunk : chunks) setStatus(chunk);
            }

            @Override
            protected void done() {
                setStatus(" ");
                setInputEnabled(true);
                try {
                    String reply = get();
                    // Add assistant reply to history
                    Map<String, Object> assistantMsg = new LinkedHashMap<>();
                    assistantMsg.put("role", "assistant");
                    assistantMsg.put("content", reply);
                    history.add(assistantMsg);
                    appendAssistant(reply + "\n\n");
                } catch (Exception ex) {
                    appendError("Error: " + ex.getMessage() + "\n\n");
                }
                scrollToBottom();
            }
        }.execute();
    }

    // ── Chat display helpers ───────────────────────────────────────────────────

    private void appendUser(String text) {
        appendStyled("You:  ", userStyle, true);
        appendStyled(text, userStyle, false);
    }

    private void appendAssistant(String text) {
        appendStyled("AI:  ", assistantStyle, true);
        appendStyled(text, assistantStyle, false);
    }

    private void appendError(String text) {
        appendStyled(text, errorStyle, false);
    }

    private void appendStyled(String text, Style style, boolean bold) {
        try {
            SimpleAttributeSet sas = new SimpleAttributeSet(style);
            StyleConstants.setBold(sas, bold);
            doc.insertString(doc.getLength(), text, sas);
        } catch (BadLocationException ignored) {}
    }

    private void scrollToBottom() {
        SwingUtilities.invokeLater(() -> {
            JScrollBar bar = ((JScrollPane) chatPane.getParent().getParent()).getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
    }

    private void clearChat() {
        try {
            doc.remove(0, doc.getLength());
        } catch (BadLocationException ignored) {}
        history.clear();
        appendAssistant("Chat cleared. How can I help you?\n\n");
    }

    private void setInputEnabled(boolean enabled) {
        inputField.setEnabled(enabled);
        sendBtn.setEnabled(enabled);
        clearBtn.setEnabled(enabled);
    }

    private void setStatus(String msg) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(msg));
    }

    // ── Token bar helpers ─────────────────────────────────────────────────────

    private void refreshTokenBar() {
        tokenLabel.setText(buildTokenText());
        int min = tokenBudget.getMinuteTokens();
        if (min >= TokenBudgetService.MINUTE_LIMIT) {
            tokenLabel.setForeground(new Color(239, 83, 80));  // red — limit reached
        } else if (min >= TokenBudgetService.MINUTE_LIMIT * 0.8) {
            tokenLabel.setForeground(new Color(255, 152, 0));  // orange — 80 % warning
        } else {
            tokenLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
        }
    }

    private String buildTokenText() {
        return String.format(
                "  Tokens — Minute: %,d / %,d  |  Today: %,d / %,d",
                tokenBudget.getMinuteTokens(), TokenBudgetService.MINUTE_LIMIT,
                tokenBudget.getDayTokens(),    TokenBudgetService.DAY_LIMIT);
    }

    // ── Styles ────────────────────────────────────────────────────────────────

    private void initStyles() {
        StyleContext ctx = StyleContext.getDefaultStyleContext();

        userStyle = chatPane.addStyle("user", null);
        StyleConstants.setForeground(userStyle, new Color(100, 181, 246));
        StyleConstants.setFontFamily(userStyle, "Monospaced");
        StyleConstants.setFontSize(userStyle, 13);

        assistantStyle = chatPane.addStyle("assistant", null);
        StyleConstants.setForeground(assistantStyle, UIManager.getColor("Label.foreground") != null
                ? UIManager.getColor("Label.foreground") : Color.WHITE);
        StyleConstants.setFontFamily(assistantStyle, "SansSerif");
        StyleConstants.setFontSize(assistantStyle, 13);

        toolStyle = chatPane.addStyle("tool", null);
        StyleConstants.setForeground(toolStyle, new Color(255, 193, 7));
        StyleConstants.setFontSize(toolStyle, 12);

        errorStyle = chatPane.addStyle("error", null);
        StyleConstants.setForeground(errorStyle, new Color(239, 83, 80));
        StyleConstants.setFontSize(errorStyle, 13);
    }
}
