import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;

/**
 * A Java Swing level editor that demonstrates a build capacity bar
 * inspired by Fallout 4's settlement building system.
 *
 * <p>University of St. Thomas
 * <br>SEIS 606 — Vibe Coding, Fall 2026
 * <br>Assignment: Reverse Engineer Activity
 * <br>Project: BuildStatusBar
 * <br>Date: December 2, 2026
 *
 * @author Scott Zastrow
 */
public final class LevelCapacityEditor extends JPanel {
    private static final int LIMIT = 20;
    private static final int RADIUS = 20;
    private static final int WORLD_WIDTH = 900;
    private static final int WORLD_HEIGHT = 450;
    private static final int FILL_SPACING = 48;
    private static final Color LIGHT = new Color(0xf2f5fa);
    private static final Color DARK = new Color(0x131b29);

    private enum Kind {
        TRIANGLE("Triangle", 0xf0aa55),
        CIRCLE("Circle", 0x5ac5bd),
        SQUARE("Square", 0x76a4fa),
        STAR("Star", 0xe69bd5);

        final String label;
        final Color color;

        Kind(String label, int color) {
            this.label = label;
            this.color = new Color(color);
        }

        Shape outline() {
            return switch (this) {
                case TRIANGLE -> polygon(3, false);
                case CIRCLE -> new Ellipse2D.Double(-RADIUS, -RADIUS, RADIUS * 2, RADIUS * 2);
                case SQUARE -> new Rectangle2D.Double(-18, -18, 36, 36);
                case STAR -> polygon(10, true);
            };
        }

        private Shape polygon(int vertices, boolean star) {
            Path2D path = new Path2D.Double();
            for (int i = 0; i < vertices; i++) {
                double angle = 2 * Math.PI * i / vertices - Math.PI / 2;
                double radius = star && i % 2 == 1 ? 9 : RADIUS;
                double x = radius * Math.cos(angle);
                double y = radius * Math.sin(angle);
                if (i == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }
            path.closePath();
            return path;
        }
    }

    private static final class Placed {
        final Kind kind;
        final double x;
        final double y;

        Placed(Kind kind, double x, double y) {
            this.kind = kind;
            this.x = x;
            this.y = y;
        }
    }

    private final List<Placed> shapes = new ArrayList<>();
    private final JProgressBar capacity = new JProgressBar(0, LIMIT);
    private final JLabel status = new JLabel();
    private final JButton remove = new JButton("Delete selected");
    private final JToggleButton theme = new JToggleButton("Dark mode");
    private final JComboBox<String> placementMode = new JComboBox<>(new String[]{"Single", "Fill Area"});
    private final JPanel header = new JPanel(new BorderLayout(18, 0));
    private final Workspace workspace = new Workspace();
    private Placed selected;
    private boolean dark;

    private LevelCapacityEditor() {
        super(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Level Editor");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 23f));
        header.add(title, BorderLayout.WEST);
        capacity.setStringPainted(true);
        capacity.getAccessibleContext().setAccessibleName("Level capacity");
        header.add(capacity, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controls.setOpaque(false);
        placementMode.getAccessibleContext().setAccessibleName("Placement mode");
        controls.add(placementMode);
        controls.add(theme);
        header.add(controls, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(workspace, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        footer.add(status, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton reset = new JButton("Reset Map");
        actions.add(remove);
        actions.add(reset);
        footer.add(actions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        theme.addActionListener(event -> {
            dark = theme.isSelected();
            theme.setText(dark ? "Light mode" : "Dark mode");
            setBackground(dark ? DARK : LIGHT);
            title.setForeground(ink());
            updateView(defaultStatus());
        });
        remove.addActionListener(event -> deleteSelected());
        placementMode.addActionListener(event -> {
            workspace.cancelDrag();
            workspace.fillKind = null;
            updateView(defaultStatus());
        });
        reset.addActionListener(event -> {
            workspace.cancelDrag();
            workspace.fillKind = null;
            shapes.clear();
            selected = null;
            updateView(defaultStatus());
        });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("DELETE"), "delete");
        getActionMap().put("delete", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                deleteSelected();
            }
        });
        header.setOpaque(false);
        setBackground(LIGHT);
        title.setForeground(ink());
        updateView(defaultStatus());
    }

    private Color ink() {
        return dark ? new Color(0xe6edf7) : new Color(0x202b3d);
    }

    private String defaultStatus() {
        if (shapes.size() == LIMIT) {
            return "Level full. Delete a shape to make room.";
        }
        if (fillMode()) {
            return workspace.fillKind == null
                    ? "Choose a shape in the tray, then drag an area on the level."
                    : "Drag an area on the level to fill it with " + workspace.fillKind.label.toLowerCase() + " shapes.";
        }
        return "Drag a shape into the level. Select a placed shape to delete it.";
    }

    private boolean fillMode() {
        return placementMode.getSelectedIndex() == 1;
    }

    private void updateView(String message) {
        boolean full = shapes.size() == LIMIT;
        capacity.setValue(shapes.size());
        capacity.setString(shapes.size() + " / " + LIMIT + (full ? " — Full" : " shapes"));
        capacity.setForeground(full ? new Color(0xdb5656) : new Color(0x3ea972));
        capacity.setBackground(dark ? new Color(0x324159) : new Color(0xdce5ef));
        status.setForeground(ink());
        status.setText(message);
        remove.setEnabled(selected != null);
        workspace.repaint();
    }

    private void deleteSelected() {
        if (selected == null) {
            return;
        }
        workspace.cancelDrag();
        shapes.remove(selected);
        selected = null;
        updateView(defaultStatus());
    }

    private final class Workspace extends JComponent {
        private static final int TRAY_HEIGHT = 88;
        private Point cursor;
        private Point start;
        private Kind dragged;
        private Kind fillKind;
        private Point2D fillStart;
        private Point2D fillEnd;
        private Placed moving;
        private int movingIndex = -1;

        Workspace() {
            setPreferredSize(new Dimension(900, 535));
            MouseAdapter drag = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) {
                    if (SwingUtilities.isLeftMouseButton(event)) {
                        beginDrag(event.getPoint());
                    }
                }

                @Override public void mouseDragged(MouseEvent event) {
                    if (fillStart != null) {
                        fillEnd = clippedWorld(event.getPoint(), board());
                        repaint();
                    } else if (dragged != null) {
                        cursor = event.getPoint();
                        repaint();
                    }
                }

                @Override public void mouseReleased(MouseEvent event) {
                    if (SwingUtilities.isLeftMouseButton(event) && fillStart != null) {
                        finishFill(event.getPoint());
                    } else if (SwingUtilities.isLeftMouseButton(event) && dragged != null) {
                        finishDrag(event.getPoint());
                    }
                }
            };
            addMouseListener(drag);
            addMouseMotionListener(drag);
        }

        private Rectangle board() {
            return new Rectangle(0, 0, getWidth(), Math.max(1, getHeight() - TRAY_HEIGHT - 12));
        }

        private Rectangle tile(int index) {
            int gap = 8;
            int width = Math.max(1, (getWidth() - 3 * gap) / 4);
            return new Rectangle(index * (width + gap), board().height + 12, width, TRAY_HEIGHT);
        }

        private double scale(Rectangle board) {
            return Math.min(board.width / (double) WORLD_WIDTH, board.height / (double) WORLD_HEIGHT);
        }

        private Point2D world(Point point, Rectangle board) {
            double scale = scale(board);
            double left = (board.width - WORLD_WIDTH * scale) / 2;
            double top = (board.height - WORLD_HEIGHT * scale) / 2;
            return new Point2D.Double((point.x - left) / scale, (point.y - top) / scale);
        }

        private Point2D clippedWorld(Point point, Rectangle board) {
            Point2D location = world(point, board);
            return new Point2D.Double(
                    Math.clamp(location.getX(), 0, WORLD_WIDTH),
                    Math.clamp(location.getY(), 0, WORLD_HEIGHT));
        }

        private void beginDrag(Point point) {
            start = point;
            for (Kind kind : Kind.values()) {
                if (tile(kind.ordinal()).contains(point)) {
                    if (fillMode()) {
                        fillKind = kind;
                        updateView(defaultStatus());
                        return;
                    }
                    if (shapes.size() == LIMIT) {
                        updateView(defaultStatus());
                        return;
                    }
                    dragged = kind;
                    cursor = point;
                    repaint();
                    return;
                }
            }

            selected = null;
            Rectangle board = board();
            if (board.contains(point)) {
                Point2D location = world(point, board);
                if (fillMode()) {
                    if (fillKind != null && shapes.size() < LIMIT
                            && location.getX() >= 0 && location.getX() <= WORLD_WIDTH
                            && location.getY() >= 0 && location.getY() <= WORLD_HEIGHT) {
                        fillStart = location;
                        fillEnd = location;
                    }
                    updateView(defaultStatus());
                    return;
                }
                for (int i = shapes.size() - 1; i >= 0; i--) {
                    Placed shape = shapes.get(i);
                    if (shape.kind.outline().contains(location.getX() - shape.x, location.getY() - shape.y)) {
                        selected = shape;
                        moving = shape;
                        movingIndex = i;
                        dragged = shape.kind;
                        cursor = point;
                        break;
                    }
                }
            }
            updateView(defaultStatus());
        }

        private void finishDrag(Point point) {
            Rectangle board = board();
            if (board.contains(point)) {
                Point2D location = world(point, board);
                double x = Math.clamp(location.getX(), RADIUS, WORLD_WIDTH - RADIUS);
                double y = Math.clamp(location.getY(), RADIUS, WORLD_HEIGHT - RADIUS);
                if (moving != null) {
                    if (!point.equals(start)) {
                        Point2D origin = world(start, board);
                        x = Math.clamp(moving.x + location.getX() - origin.getX(), RADIUS, WORLD_WIDTH - RADIUS);
                        y = Math.clamp(moving.y + location.getY() - origin.getY(), RADIUS, WORLD_HEIGHT - RADIUS);
                        selected = new Placed(dragged, x, y);
                        shapes.set(movingIndex, selected);
                    }
                } else if (shapes.size() < LIMIT) {
                    selected = new Placed(dragged, x, y);
                    shapes.add(selected);
                }
            }
            cancelDrag();
            updateView(defaultStatus());
        }

        private Rectangle2D fillRectangle() {
            double left = Math.min(fillStart.getX(), fillEnd.getX());
            double top = Math.min(fillStart.getY(), fillEnd.getY());
            return new Rectangle2D.Double(left, top,
                    Math.abs(fillStart.getX() - fillEnd.getX()),
                    Math.abs(fillStart.getY() - fillEnd.getY()));
        }

        private void finishFill(Point point) {
            fillEnd = clippedWorld(point, board());
            Rectangle2D area = fillRectangle();
            Rectangle2D bounds = fillKind.outline().getBounds2D();
            double firstX = area.getMinX() - bounds.getMinX();
            double firstY = area.getMinY() - bounds.getMinY();
            double lastX = area.getMaxX() - bounds.getMaxX();
            double lastY = area.getMaxY() - bounds.getMaxY();
            for (double y = firstY; y <= lastY && shapes.size() < LIMIT; y += FILL_SPACING) {
                for (double x = firstX; x <= lastX && shapes.size() < LIMIT; x += FILL_SPACING) {
                    shapes.add(new Placed(fillKind, x, y));
                }
            }
            cancelDrag();
            updateView(defaultStatus());
        }

        private void cancelDrag() {
            dragged = null;
            moving = null;
            movingIndex = -1;
            cursor = null;
            start = null;
            fillStart = null;
            fillEnd = null;
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Rectangle board = board();
            g.setColor(dark ? new Color(0x1b283b) : Color.WHITE);
            g.fillRoundRect(0, 0, board.width, board.height, 16, 16);

            Graphics2D level = (Graphics2D) g.create();
            double scale = scale(board);
            level.translate((board.width - WORLD_WIDTH * scale) / 2, (board.height - WORLD_HEIGHT * scale) / 2);
            level.scale(scale, scale);
            level.clipRect(0, 0, WORLD_WIDTH, WORLD_HEIGHT);
            level.setColor(dark ? new Color(0x30425b) : new Color(0xe3ebf5));
            for (int x = 20; x < WORLD_WIDTH; x += 24) {
                for (int y = 20; y < WORLD_HEIGHT; y += 24) {
                    level.fillOval(x, y, 3, 3);
                }
            }
            for (Placed shape : shapes) {
                if (shape != moving) {
                    drawShape(level, shape.kind, shape.x, shape.y, shape == selected);
                }
            }
            if (fillStart != null) {
                Rectangle2D area = fillRectangle();
                level.setColor(new Color(0x447bc7ff, true));
                level.fill(area);
                level.setColor(new Color(0x2681dd));
                level.setStroke(new BasicStroke(2f));
                level.draw(area);
            }
            level.dispose();

            g.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD));
            for (Kind kind : Kind.values()) {
                Rectangle tile = tile(kind.ordinal());
                int center = tile.x + tile.width / 2;
                g.setColor(dark ? new Color(0x23334b) : new Color(0xe5edf7));
                g.fillRoundRect(tile.x, tile.y, tile.width, tile.height, 14, 14);
                if (fillMode() && kind == fillKind) {
                    g.setColor(ink());
                    g.setStroke(new BasicStroke(2f));
                    g.drawRoundRect(tile.x + 1, tile.y + 1, tile.width - 3, tile.height - 3, 14, 14);
                }
                drawShape(g, kind, center, tile.y + 30, false);
                g.setColor(ink());
                g.drawString(kind.label, center - g.getFontMetrics().stringWidth(kind.label) / 2, tile.y + 71);
            }
            if (dragged != null) {
                Graphics2D preview = (Graphics2D) g.create();
                preview.translate(cursor.x, cursor.y);
                preview.scale(scale, scale);
                preview.setComposite(AlphaComposite.SrcOver.derive(0.75f));
                drawShape(preview, dragged, 0, 0, false);
                preview.dispose();
            }
            g.dispose();
        }

        private void drawShape(Graphics2D g, Kind kind, double x, double y, boolean highlight) {
            Shape outline = AffineTransform.getTranslateInstance(x, y).createTransformedShape(kind.outline());
            g.setColor(kind.color);
            g.fill(outline);
            g.setColor(highlight ? ink() : new Color(0x534e61));
            g.setStroke(new BasicStroke(highlight ? 3.5f : 1f));
            g.draw(outline);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Level Capacity Editor");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new LevelCapacityEditor());
            frame.pack();
            frame.setMinimumSize(new Dimension(570, 405));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
