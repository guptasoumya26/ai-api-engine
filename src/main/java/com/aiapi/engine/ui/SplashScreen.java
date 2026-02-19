package com.aiapi.engine.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;

/**
 * Splash screen whose text is driven entirely by splash.properties so that
 * branding / labels can be updated without recompiling.
 */
public class SplashScreen extends JWindow {

    private static final int W = 620;
    private static final int H = 420;

    // ── Palette ───────────────────────────────────────────────────────────────
    private static final Color BG_TOP     = new Color(11,  14,  28);
    private static final Color BG_BOTTOM  = new Color(20,  24,  50);
    private static final Color ACCENT     = new Color(100, 181, 246);
    private static final Color PURPLE     = new Color(130,  90, 200);
    private static final Color GOLD       = new Color(255, 200,  60);
    private static final Color BORDER_CLR = new Color( 45,  55, 100);

    // ── Runtime fields ────────────────────────────────────────────────────────
    private JProgressBar progressBar;
    private JLabel       statusLabel;
    private JButton      startBtn;
    private String       statusReadyText;

    private final CountDownLatch latch = new CountDownLatch(1);

    // ── Constructor ───────────────────────────────────────────────────────────

    public SplashScreen() {
        Properties p = loadSplashProperties();
        statusReadyText = p.getProperty("status.ready", "Ready \u2014 click the button to launch");

        setSize(W, H);
        setLocationRelativeTo(null);
        try { setShape(new RoundRectangle2D.Double(0, 0, W, H, 28, 28)); }
        catch (Exception ignored) {}

        // JLayeredPane: content on default layer, close button floats above
        JLayeredPane layered = new JLayeredPane();
        setContentPane(layered);

        JPanel content = buildContent(p);
        content.setBounds(0, 0, W, H);
        layered.add(content, JLayeredPane.DEFAULT_LAYER);

        JButton closeBtn = buildCloseButton();
        closeBtn.setBounds(W - 42, 10, 30, 30);
        layered.add(closeBtn, JLayeredPane.PALETTE_LAYER);
    }

    // ── Properties loader ─────────────────────────────────────────────────────

    private static Properties loadSplashProperties() {
        Properties p = new Properties();
        try (InputStream in = SplashScreen.class.getClassLoader()
                .getResourceAsStream("splash.properties")) {
            if (in != null) p.load(in);
        } catch (IOException ignored) {}
        return p;
    }

    // ── Main content ──────────────────────────────────────────────────────────

    private JPanel buildContent(Properties p) {
        JPanel root = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 28, 28);
                g2.setColor(BORDER_CLR);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 28, 28);
                // Top gradient accent bar
                g2.setPaint(new GradientPaint(60, 0, ACCENT.darker(), getWidth() - 60, 0, PURPLE));
                g2.setStroke(new BasicStroke(2.5f));
                g2.drawLine(60, 2, getWidth() - 60, 2);
                g2.dispose();
            }
        };
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(28, 56, 26, 56));

        // ── Center stack ──────────────────────────────────────────────────────
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        // Neural-network AI logo
        JPanel logo = buildNeuralNetLogo();
        logo.setAlignmentX(CENTER_ALIGNMENT);
        center.add(logo);
        center.add(Box.createVerticalStrut(10));

        // App name  (from splash.properties)
        String appName = p.getProperty("app.name", "AI API Engine").trim();
        JLabel title = styledLabel(appName, ACCENT, 36, Font.BOLD);
        title.setAlignmentX(CENTER_ALIGNMENT);
        center.add(title);
        center.add(Box.createVerticalStrut(8));

        // Version badge  (from splash.properties)
        String versionText = "  " + p.getProperty("app.version", "V 1.0").trim() + "  ";
        JLabel badge = new JLabel(versionText) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, PURPLE, getWidth(), 0, new Color(100, 60, 180)));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        badge.setForeground(Color.WHITE);
        badge.setFont(new Font("Segoe UI", Font.BOLD, 12));
        badge.setOpaque(false);
        badge.setAlignmentX(CENTER_ALIGNMENT);
        center.add(badge);
        center.add(Box.createVerticalStrut(18));

        // Fading horizontal rule
        center.add(fadingRule());
        center.add(Box.createVerticalStrut(12));

        // Tagline  (from splash.properties)
        String tagline = p.getProperty("app.tagline", "Intelligent REST API Testing Suite").trim();
        JLabel tagLbl = styledLabel(tagline, new Color(200, 210, 240), 14, Font.PLAIN);
        tagLbl.setAlignmentX(CENTER_ALIGNMENT);
        center.add(tagLbl);
        center.add(Box.createVerticalStrut(10));

        // Feature pills  (from splash.properties)
        JPanel pills = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        pills.setOpaque(false);
        pills.setAlignmentX(CENTER_ALIGNMENT);
        pills.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        Color[] pillColors = {
            new Color(33, 150, 243), new Color(0, 150, 136),
            new Color(156, 39, 176), new Color(255, 152, 0)
        };
        for (int i = 1; i <= 4; i++) {
            String txt = p.getProperty("pill." + i + ".text", "").trim();
            if (!txt.isEmpty()) pills.add(pill(txt, pillColors[i - 1]));
        }
        center.add(pills);

        root.add(center, BorderLayout.CENTER);

        // ── Bottom ────────────────────────────────────────────────────────────
        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));

        statusLabel = new JLabel("Initializing\u2026", SwingConstants.LEFT);
        statusLabel.setForeground(new Color(80, 88, 130));
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        statusLabel.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(statusLabel);
        bottom.add(Box.createVerticalStrut(7));

        progressBar = buildProgressBar();
        bottom.add(progressBar);
        bottom.add(Box.createVerticalStrut(14));

        // Start button — label from splash.properties, play icon is drawn
        String btnLabel = "   " + p.getProperty("btn.start", "Start Application").trim() + "   ";
        startBtn = buildStartButton(btnLabel);
        bottom.add(startBtn);

        root.add(bottom, BorderLayout.SOUTH);
        return root;
    }

    // ── Neural-network AI logo ─────────────────────────────────────────────────
    // Hub-and-spoke layout: 1 golden central node + 6 outer nodes (alternating
    // ACCENT/PURPLE) fully connected to center + adjacent outer connections.

    private JPanel buildNeuralNetLogo() {
        JPanel logo = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int cx = getWidth()  / 2;
                int cy = getHeight() / 2;
                int outerR  = Math.min(cx, cy) - 6;   // ring radius for outer nodes
                int nodeR   = 5;
                int centerR = 9;
                int nodeCount = 6;

                double[] nx = new double[nodeCount];
                double[] ny = new double[nodeCount];
                for (int i = 0; i < nodeCount; i++) {
                    double angle = 2 * Math.PI * i / nodeCount - Math.PI / 2;
                    nx[i] = cx + outerR * Math.cos(angle);
                    ny[i] = cy + outerR * Math.sin(angle);
                }

                // Outer guide ring (very subtle)
                g2.setColor(new Color(BORDER_CLR.getRed(), BORDER_CLR.getGreen(), BORDER_CLR.getBlue(), 60));
                g2.setStroke(new BasicStroke(0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawOval(cx - outerR, cy - outerR, outerR * 2, outerR * 2);

                // Skip-1 cross connections (lowest opacity)
                g2.setStroke(new BasicStroke(0.8f));
                for (int i = 0; i < nodeCount; i++) {
                    int skip = (i + 2) % nodeCount;
                    g2.setColor(new Color(PURPLE.getRed(), PURPLE.getGreen(), PURPLE.getBlue(), 30));
                    g2.drawLine((int) nx[i], (int) ny[i], (int) nx[skip], (int) ny[skip]);
                }

                // Adjacent outer-node connections
                g2.setStroke(new BasicStroke(1f));
                for (int i = 0; i < nodeCount; i++) {
                    int next = (i + 1) % nodeCount;
                    g2.setColor(new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 55));
                    g2.drawLine((int) nx[i], (int) ny[i], (int) nx[next], (int) ny[next]);
                }

                // Center → outer connections
                g2.setStroke(new BasicStroke(1.2f));
                for (int i = 0; i < nodeCount; i++) {
                    Color spoke = (i % 2 == 0) ? ACCENT : PURPLE;
                    g2.setColor(new Color(spoke.getRed(), spoke.getGreen(), spoke.getBlue(), 90));
                    g2.drawLine(cx, cy, (int) nx[i], (int) ny[i]);
                }

                // Outer node glows + filled circles
                for (int i = 0; i < nodeCount; i++) {
                    Color nc = (i % 2 == 0) ? ACCENT : PURPLE;
                    int ox = (int) nx[i], oy = (int) ny[i];
                    g2.setColor(new Color(nc.getRed(), nc.getGreen(), nc.getBlue(), 40));
                    g2.fillOval(ox - nodeR * 2, oy - nodeR * 2, nodeR * 4, nodeR * 4);
                    g2.setColor(nc);
                    g2.fillOval(ox - nodeR, oy - nodeR, nodeR * 2, nodeR * 2);
                }

                // Center node glow layers
                for (int glow = 3; glow >= 1; glow--) {
                    int gr = centerR + glow * 4;
                    g2.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), 18 * glow));
                    g2.fillOval(cx - gr, cy - gr, gr * 2, gr * 2);
                }
                // Center node fill (radial-style: bright core, darker edge)
                g2.setColor(GOLD);
                g2.fillOval(cx - centerR, cy - centerR, centerR * 2, centerR * 2);
                g2.setColor(new Color(255, 255, 255, 120));
                g2.fillOval(cx - centerR + 2, cy - centerR + 2, centerR - 2, centerR - 2);

                // "AI" text in the center node
                g2.setColor(new Color(30, 20, 10));
                g2.setFont(new Font("Segoe UI", Font.BOLD, 8));
                FontMetrics fm = g2.getFontMetrics();
                String ai = "AI";
                g2.drawString(ai, cx - fm.stringWidth(ai) / 2, cy + fm.getAscent() / 2 - 1);

                g2.dispose();
            }
            @Override public Dimension getPreferredSize() { return new Dimension(96, 96); }
            @Override public Dimension getMaximumSize()   { return getPreferredSize(); }
        };
        logo.setOpaque(false);
        return logo;
    }

    // ── Component builders ────────────────────────────────────────────────────

    private JProgressBar buildProgressBar() {
        JProgressBar pb = new JProgressBar(0, 100) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(28, 33, 65));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                int filled = (int)(getWidth() * ((double)getValue() / getMaximum()));
                if (filled > 0) {
                    g2.setPaint(new GradientPaint(0, 0, ACCENT, filled, 0, PURPLE));
                    g2.fillRoundRect(0, 0, filled, getHeight(), getHeight(), getHeight());
                }
                g2.dispose();
            }
        };
        pb.setOpaque(false);
        pb.setBorderPainted(false);
        pb.setStringPainted(false);
        pb.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        pb.setPreferredSize(new Dimension(0, 6));
        pb.setAlignmentX(LEFT_ALIGNMENT);
        return pb;
    }

    private JButton buildStartButton(String label) {
        JButton btn = new JButton(label) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color c1 = getModel().isPressed() ? ACCENT.darker()          : ACCENT;
                Color c2 = getModel().isPressed() ? PURPLE.darker()          : PURPLE;
                if (getModel().isRollover()) { c1 = new Color(130, 200, 255); c2 = new Color(170, 120, 230); }
                g2.setPaint(new GradientPaint(0, 0, c1, getWidth(), 0, c2));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(new Color(255, 255, 255, 25));
                g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() / 2, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        // Play triangle — drawn as Icon, no font glyph
        btn.setIcon(new Icon() {
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.WHITE);
                int[] xs = { x + 1, x + getIconWidth() - 1, x + 1 };
                int[] ys = { y,     y + getIconHeight() / 2, y + getIconHeight() };
                g2.fillPolygon(xs, ys, 3);
                g2.dispose();
            }
            @Override public int getIconWidth()  { return 12; }
            @Override public int getIconHeight() { return 14; }
        });
        btn.setIconTextGap(8);
        btn.setHorizontalTextPosition(SwingConstants.RIGHT);
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        btn.setPreferredSize(new Dimension(260, 42));
        btn.setAlignmentX(CENTER_ALIGNMENT);
        btn.setVisible(false);
        btn.addActionListener(e -> latch.countDown());
        return btn;
    }

    private JButton buildCloseButton() {
        JButton btn = new JButton() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isRollover()) {
                    g2.setColor(new Color(210, 50, 50, 190));
                    g2.fillOval(0, 0, getWidth(), getHeight());
                }
                int m = 9;
                g2.setColor(getModel().isRollover() ? Color.WHITE : new Color(140, 140, 175));
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(m, m, getWidth() - m, getHeight() - m);
                g2.drawLine(getWidth() - m, m, m, getHeight() - m);
                g2.dispose();
            }
        };
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setToolTipText("Close");
        btn.addActionListener(e -> System.exit(0));
        return btn;
    }

    // ── Layout helpers ────────────────────────────────────────────────────────

    private static JLabel styledLabel(String text, Color color, int size, int style) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setForeground(color);
        l.setFont(new Font("Segoe UI", style, size));
        return l;
    }

    private static JPanel fadingRule() {
        JPanel rule = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, new Color(0,0,0,0), getWidth()/2, 0, BORDER_CLR));
                g2.fillRect(0, getHeight()/2, getWidth()/2, 1);
                g2.setPaint(new GradientPaint(getWidth()/2, 0, BORDER_CLR, getWidth(), 0, new Color(0,0,0,0)));
                g2.fillRect(getWidth()/2, getHeight()/2, getWidth()/2, 1);
                g2.dispose();
            }
        };
        rule.setOpaque(false);
        rule.setMaximumSize(new Dimension(Integer.MAX_VALUE, 12));
        return rule;
    }

    private static JLabel pill(String text, Color color) {
        JLabel l = new JLabel("  " + text + "  ") {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 45));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 130));
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setForeground(new Color(
                Math.min(255, color.getRed()   + 80),
                Math.min(255, color.getGreen() + 80),
                Math.min(255, color.getBlue()  + 80)));
        l.setFont(new Font("Segoe UI", Font.BOLD, 11));
        l.setOpaque(false);
        return l;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** Update progress bar and status text (thread-safe). */
    public void setProgress(int value, String status) {
        SwingUtilities.invokeLater(() -> {
            progressBar.setValue(value);
            statusLabel.setText(status);
            progressBar.repaint();
        });
    }

    /** Reveal the Start button once all loading is done (thread-safe). */
    public void showStartButton() {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(statusReadyText);
            startBtn.setVisible(true);
            startBtn.requestFocusInWindow();
        });
    }

    /**
     * Blocks the calling (non-EDT) thread until the user clicks Start Application.
     */
    public void awaitStart() throws InterruptedException {
        latch.await();
    }
}
