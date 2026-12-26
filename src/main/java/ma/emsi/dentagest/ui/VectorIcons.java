package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Bibliothèque d'icônes vectorielles géométriques dessinées en Java2D pur (anti-crénelées).
 */
public final class VectorIcons {

    public enum Type {
        DASHBOARD, PATIENTS, AGENDA, CONSULTATION, CAISSE, SHIELD,
        PLUS, CHECK, TRASH, PDF, REFRESH, LOGOUT, BELL, SEARCH, USER,
        EDIT, CLOSE, ARROW_RIGHT, ALERT, CLOCK, PLAY, KEY, EXTERNAL_LINK, BAN, FILTER
    }

    private VectorIcons() {
    }

    public static Icon of(Type type, int size, Color color) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.translate(x, y);
                g2.setColor(color);
                float strokeWidth = Math.max(1.5f, size / 10.5f);
                g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                float s = size;
                float pad = s * 0.14f;
                float w = s - 2 * pad;
                float h = s - 2 * pad;

                switch (type) {
                    case DASHBOARD -> {
                        float box = (w - 3) / 2f;
                        g2.draw(new RoundRectangle2D.Float(pad, pad, box, box, 2.5f, 2.5f));
                        g2.draw(new RoundRectangle2D.Float(pad + box + 3, pad, box, box, 2.5f, 2.5f));
                        g2.draw(new RoundRectangle2D.Float(pad, pad + box + 3, box, box, 2.5f, 2.5f));
                        g2.draw(new RoundRectangle2D.Float(pad + box + 3, pad + box + 3, box, box, 2.5f, 2.5f));
                    }
                    case PATIENTS, USER -> {
                        float r = w * 0.25f;
                        g2.draw(new Ellipse2D.Float(s / 2f - r, pad, r * 2, r * 2));
                        g2.draw(new Arc2D.Float(pad + 1, pad + h * 0.54f, w - 2, h * 0.68f, 0, 180, Arc2D.OPEN));
                    }
                    case AGENDA -> {
                        g2.draw(new RoundRectangle2D.Float(pad, pad + 2, w, h - 2, 3f, 3f));
                        g2.draw(new Line2D.Float(pad, pad + h * 0.38f, pad + w, pad + h * 0.38f));
                        g2.draw(new Line2D.Float(pad + w * 0.28f, pad, pad + w * 0.28f, pad + 3.5f));
                        g2.draw(new Line2D.Float(pad + w * 0.72f, pad, pad + w * 0.72f, pad + 3.5f));
                    }
                    case CONSULTATION -> {
                        g2.draw(new RoundRectangle2D.Float(pad, pad + 1, w, h - 1, 3f, 3f));
                        float cx = s / 2f;
                        float cy = s / 2f + 0.5f;
                        float arm = w * 0.22f;
                        g2.draw(new Line2D.Float(cx - arm, cy, cx + arm, cy));
                        g2.draw(new Line2D.Float(cx, cy - arm, cx, cy + arm));
                    }
                    case CAISSE -> {
                        g2.draw(new RoundRectangle2D.Float(pad, pad + 2, w, h - 4, 3f, 3f));
                        g2.draw(new Line2D.Float(pad, pad + h * 0.42f, pad + w, pad + h * 0.42f));
                        g2.draw(new Line2D.Float(pad + 3, pad + h * 0.66f, pad + w * 0.42f, pad + h * 0.66f));
                    }
                    case SHIELD -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(s / 2f, pad);
                        p.lineTo(pad + w, pad + h * 0.22f);
                        p.curveTo(pad + w, pad + h * 0.65f, s / 2f + 2, pad + h * 0.9f, s / 2f, pad + h);
                        p.curveTo(s / 2f - 2, pad + h * 0.9f, pad, pad + h * 0.65f, pad, pad + h * 0.22f);
                        p.closePath();
                        g2.draw(p);
                    }
                    case PLUS -> {
                        float cx = s / 2f;
                        float cy = s / 2f;
                        float arm = w * 0.36f;
                        g2.draw(new Line2D.Float(cx - arm, cy, cx + arm, cy));
                        g2.draw(new Line2D.Float(cx, cy - arm, cx, cy + arm));
                    }
                    case CHECK -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(pad + w * 0.14f, pad + h * 0.52f);
                        p.lineTo(pad + w * 0.42f, pad + h * 0.78f);
                        p.lineTo(pad + w * 0.86f, pad + h * 0.24f);
                        g2.draw(p);
                    }
                    case TRASH -> {
                        g2.draw(new Line2D.Float(pad + 1, pad + 3, pad + w - 1, pad + 3));
                        g2.draw(new RoundRectangle2D.Float(pad + 2.5f, pad + 3, w - 5, h - 3, 2f, 2f));
                        g2.draw(new Line2D.Float(s / 2f - 2, pad + 0.8f, s / 2f + 2, pad + 0.8f));
                    }
                    case PDF -> {
                        Path2D doc = new Path2D.Float();
                        float fold = w * 0.28f;
                        doc.moveTo(pad + 1, pad);
                        doc.lineTo(pad + w - fold, pad);
                        doc.lineTo(pad + w - 1, pad + fold);
                        doc.lineTo(pad + w - 1, pad + h);
                        doc.lineTo(pad + 1, pad + h);
                        doc.closePath();
                        g2.draw(doc);
                        g2.draw(new Line2D.Float(pad + 3.5f, pad + h * 0.56f, pad + w - 3.5f, pad + h * 0.56f));
                        g2.draw(new Line2D.Float(pad + 3.5f, pad + h * 0.76f, pad + w * 0.65f, pad + h * 0.76f));
                    }
                    case REFRESH -> {
                        g2.draw(new Arc2D.Float(pad + 1, pad + 1, w - 2, h - 2, 35, 290, Arc2D.OPEN));
                        g2.draw(new Line2D.Float(pad + w - 2, pad + 1.5f, pad + w - 1, pad + 5.5f));
                        g2.draw(new Line2D.Float(pad + w - 5.5f, pad + 4.5f, pad + w - 1, pad + 5.5f));
                    }
                    case LOGOUT -> {
                        g2.draw(new Arc2D.Float(pad, pad, w * 0.65f, h, 90, 180, Arc2D.OPEN));
                        float cy = s / 2f;
                        g2.draw(new Line2D.Float(pad + w * 0.32f, cy, pad + w, cy));
                        g2.draw(new Line2D.Float(pad + w * 0.74f, cy - 3, pad + w, cy));
                        g2.draw(new Line2D.Float(pad + w * 0.74f, cy + 3, pad + w, cy));
                    }
                    case BELL -> {
                        g2.draw(new Arc2D.Float(pad + 2, pad + 1, w - 4, h * 0.75f, 0, 180, Arc2D.OPEN));
                        g2.draw(new Line2D.Float(pad + 1, pad + h * 0.75f, pad + w - 1, pad + h * 0.75f));
                        g2.draw(new Arc2D.Float(s / 2f - 2, pad + h * 0.75f, 4, 3, 180, 180, Arc2D.OPEN));
                    }
                    case SEARCH -> {
                        float r = w * 0.36f;
                        g2.draw(new Ellipse2D.Float(pad, pad, r * 2, r * 2));
                        g2.draw(new Line2D.Float(pad + r * 1.7f, pad + r * 1.7f, pad + w, pad + h));
                    }
                    case EDIT -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(pad + w * 0.12f, pad + h * 0.88f);
                        p.lineTo(pad + w * 0.22f, pad + h * 0.56f);
                        p.lineTo(pad + w * 0.70f, pad + h * 0.08f);
                        p.lineTo(pad + w * 0.92f, pad + h * 0.30f);
                        p.lineTo(pad + w * 0.44f, pad + h * 0.78f);
                        p.closePath();
                        g2.draw(p);
                    }
                    case CLOSE -> {
                        float inset = w * 0.16f;
                        g2.draw(new Line2D.Float(pad + inset, pad + inset, pad + w - inset, pad + h - inset));
                        g2.draw(new Line2D.Float(pad + w - inset, pad + inset, pad + inset, pad + h - inset));
                    }
                    case ARROW_RIGHT -> {
                        float cy = s / 2f;
                        g2.draw(new Line2D.Float(pad + 1, cy, pad + w - 1, cy));
                        g2.draw(new Line2D.Float(pad + w * 0.62f, pad + h * 0.22f, pad + w - 1, cy));
                        g2.draw(new Line2D.Float(pad + w * 0.62f, pad + h * 0.78f, pad + w - 1, cy));
                    }
                    case ALERT -> {
                        g2.draw(new Ellipse2D.Float(pad, pad, w, h));
                        g2.draw(new Line2D.Float(s / 2f, pad + h * 0.26f, s / 2f, pad + h * 0.56f));
                        g2.fill(new Ellipse2D.Float(s / 2f - 1f, pad + h * 0.70f, 2f, 2f));
                    }
                    case CLOCK -> {
                        g2.draw(new Ellipse2D.Float(pad, pad, w, h));
                        g2.draw(new Line2D.Float(s / 2f, pad + h * 0.24f, s / 2f, s / 2f));
                        g2.draw(new Line2D.Float(s / 2f, s / 2f, pad + w * 0.72f, s / 2f + 1.5f));
                    }
                    case PLAY -> {
                        Path2D tri = new Path2D.Float();
                        tri.moveTo(pad + w * 0.24f, pad + h * 0.14f);
                        tri.lineTo(pad + w * 0.86f, s / 2f);
                        tri.lineTo(pad + w * 0.24f, pad + h * 0.86f);
                        tri.closePath();
                        g2.draw(tri);
                    }
                    case KEY -> {
                        float r = w * 0.25f;
                        g2.draw(new Ellipse2D.Float(pad, s / 2f - r, r * 2, r * 2));
                        g2.draw(new Line2D.Float(pad + r * 2, s / 2f, pad + w, s / 2f));
                        g2.draw(new Line2D.Float(pad + w * 0.78f, s / 2f, pad + w * 0.78f, s / 2f + 3));
                        g2.draw(new Line2D.Float(pad + w, s / 2f, pad + w, s / 2f + 3));
                    }
                    case EXTERNAL_LINK -> {
                        g2.draw(new RoundRectangle2D.Float(pad, pad + h * 0.22f, w * 0.75f, h * 0.78f, 2.5f, 2.5f));
                        g2.draw(new Line2D.Float(pad + w * 0.45f, pad + h * 0.55f, pad + w, pad));
                        g2.draw(new Line2D.Float(pad + w * 0.62f, pad, pad + w, pad));
                        g2.draw(new Line2D.Float(pad + w, pad, pad + w, pad + h * 0.38f));
                    }
                    case BAN -> {
                        g2.draw(new Ellipse2D.Float(pad, pad, w, h));
                        g2.draw(new Line2D.Float(pad + w * 0.2f, pad + h * 0.2f, pad + w * 0.8f, pad + h * 0.8f));
                    }
                    case FILTER -> {
                        Path2D f = new Path2D.Float();
                        f.moveTo(pad, pad + h * 0.15f);
                        f.lineTo(pad + w, pad + h * 0.15f);
                        f.lineTo(pad + w * 0.62f, pad + h * 0.56f);
                        f.lineTo(pad + w * 0.62f, pad + h * 0.90f);
                        f.lineTo(pad + w * 0.38f, pad + h * 0.78f);
                        f.lineTo(pad + w * 0.38f, pad + h * 0.56f);
                        f.closePath();
                        g2.draw(f);
                    }
                }
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }
}
