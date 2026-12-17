package ma.emsi.dentagest.ui;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;

/**
 * Façade de compatibilité déléguant intégralement au système central {@link Theme}
 * et aux composants personnalisés réutilisables ({@link RoundedButton}, {@link StatusBadgeRenderer}).
 */
public final class UITheme {

    public static final Color PRIMARY = Theme.PRIMARY;
    public static final Color PRIMARY_DARK = Theme.PRIMARY_DARK;
    public static final Color ACCENT = Theme.ACCENT;
    public static final Color SUCCESS = Theme.SUCCESS;
    public static final Color WARNING = Theme.WARNING;
    public static final Color DANGER = Theme.DANGER;

    public static final Color BG_LIGHT = Theme.BG_LIGHT;
    public static final Color CARD_BG = Theme.CARD_BG;
    public static final Color SUBTLE_BG = Theme.SUBTLE_BG;
    public static final Color TEXT_DARK = Theme.TEXT_DARK;
    public static final Color TEXT_MUTED = Theme.TEXT_MUTED;
    public static final Color BORDER_COLOR = Theme.BORDER_COLOR;
    public static final Color INPUT_BORDER = Theme.INPUT_BORDER;

    public static final Font FONT_TITLE = Theme.FONT_DISPLAY;
    public static final Font FONT_SUBTITLE = Theme.FONT_CARD_TITLE;
    public static final Font FONT_REGULAR = Theme.FONT_UI_REGULAR;
    public static final Font FONT_BOLD = Theme.FONT_UI_SEMIBOLD;
    public static final Font FONT_SMALL = Theme.FONT_SMALL;

    private UITheme() {
    }

    public static void initialiserLookAndFeel() {
        Theme.initLookAndFeel();
    }

    public static JButton creerBouton(String texte, Color couleurReference) {
        return creerBoutonAvecIcone(texte, null, couleurReference);
    }

    public static JButton creerBoutonAvecIcone(String texte, VectorIcons.Type iconType, Color couleurReference) {
        RoundedButton.Variant variant = RoundedButton.Variant.PRIMARY;
        if (TEXT_MUTED.equals(couleurReference) || ACCENT.equals(couleurReference)) {
            variant = RoundedButton.Variant.SECONDARY;
        } else if (DANGER.equals(couleurReference)) {
            variant = RoundedButton.Variant.DANGER;
        }
        return new RoundedButton(texte, iconType, variant);
    }

    public static JPanel creerCarteSection(String titre, String sousTitre, JComponent contenuCentral, JComponent piedDePage) {
        return Theme.createSectionCard(titre, sousTitre, contenuCentral, piedDePage);
    }

    public static JLabel creerLabelObligatoire(String texte) {
        return Theme.createFormLabel(texte);
    }

    public static JLabel creerLabelChamp(String texte) {
        return Theme.createFormLabel(texte);
    }

    public static Border bordureChampNormal() {
        return Theme.normalFieldBorder();
    }

    public static Border bordureChampErreur() {
        return Theme.errorFieldBorder();
    }

    public static void styliserTable(JTable table) {
        Theme.styleTable(table);
    }

    public static JPanel creerCarteKpi(String titre, JLabel valeurLabel, String sousTitre, Color couleurIndicateur) {
        return Theme.createKpiCard(titre, valeurLabel, sousTitre);
    }

    public static void appliquerPlaceholder(JTextField champ, String placeholder) {
        Theme.applyPlaceholder(champ, placeholder);
    }
}
