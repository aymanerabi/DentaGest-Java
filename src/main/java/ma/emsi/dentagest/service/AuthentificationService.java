package ma.emsi.dentagest.service;

import ma.emsi.dentagest.dao.UtilisateurDAO;
import ma.emsi.dentagest.dao.UtilisateurDAOImpl;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.PasswordUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Service métier gérant l'authentification sécurisée (hachage SHA-256 selon RG-08),
 * le contrôle d'accès basé sur les rôles (RBAC) et la création de comptes utilisateurs.
 */
public class AuthentificationService {

    public static final int MAX_TENTATIVES_CONNEXION = 3;
    public static final long DUREE_BLOCAGE_SECONDES = 60L;

    private final UtilisateurDAO utilisateurDAO;
    private Utilisateur utilisateurConnecte;
    private int echecsConsecutifs = 0;
    private long bloqueJusquaMillis = 0L;

    public AuthentificationService() {
        this(new UtilisateurDAOImpl());
    }

    public AuthentificationService(UtilisateurDAO utilisateurDAO) {
        this.utilisateurDAO = utilisateurDAO;
    }

    /**
     * Authentifie un utilisateur à partir de son identifiant et de son mot de passe en clair.
     *
     * @param username      Nom d'utilisateur
     * @param plainPassword Mot de passe saisi
     * @return L'entité {@link Utilisateur} authentifiée (Dentiste, Secretaire ou Administrateur)
     * @throws AuthentificationException Si les identifiants sont invalides ou le compte inactif
     */
    public long getSecondesBlocageRestantes() {
        long restant = bloqueJusquaMillis - System.currentTimeMillis();
        if (restant <= 0) {
            return 0L;
        }
        return (restant + 999L) / 1000L;
    }

    public boolean estBloqueTemporairement() {
        return getSecondesBlocageRestantes() > 0;
    }

    public int getEchecsConsecutifs() {
        return echecsConsecutifs;
    }

    private void enregistrerEchecConnexion() throws AuthentificationException {
        echecsConsecutifs++;
        if (echecsConsecutifs >= MAX_TENTATIVES_CONNEXION) {
            bloqueJusquaMillis = System.currentTimeMillis() + (DUREE_BLOCAGE_SECONDES * 1000L);
            echecsConsecutifs = 0;
            throw new AuthentificationException(
                    "Trop de tentatives échouées (3/3). Saisie bloquée pendant 1 minute (EF-01).");
        }
        int restantes = MAX_TENTATIVES_CONNEXION - echecsConsecutifs;
        throw new AuthentificationException(
                "Identifiant ou mot de passe incorrect. (" + restantes + " tentative(s) restante(s)).");
    }

    public Utilisateur authentifier(String username, String plainPassword) throws AuthentificationException {
        long restantSec = getSecondesBlocageRestantes();
        if (restantSec > 0) {
            throw new AuthentificationException(
                    "Connexion temporairement bloquée suite à 3 échecs. Réessayez dans " + restantSec + " s.");
        }

        if (username == null || username.isBlank() || plainPassword == null || plainPassword.isBlank()) {
            throw new AuthentificationException("Veuillez saisir votre nom d'utilisateur et votre mot de passe.");
        }

        Optional<Utilisateur> optUser = utilisateurDAO.findByUsername(username.trim());
        if (optUser.isEmpty()) {
            enregistrerEchecConnexion();
        }

        Utilisateur user = optUser.get();
        if (!user.isActif()) {
            throw new AuthentificationException("Ce compte utilisateur est désactivé. Contactez l'administrateur.");
        }

        if (!PasswordUtils.verifyPassword(plainPassword, user.getPasswordHash())) {
            enregistrerEchecConnexion();
        }

        this.echecsConsecutifs = 0;
        this.bloqueJusquaMillis = 0L;
        this.utilisateurConnecte = user;
        return user;
    }

    /**
     * Crée un nouveau compte utilisateur après validation et hachage SHA-256 du mot de passe (RG-08).
     */
    public Utilisateur creerCompteUtilisateur(Utilisateur nouvelUtilisateur, String motDePasseClair)
            throws ValidationException {
        if (nouvelUtilisateur == null) {
            throw new ValidationException("Les informations du compte utilisateur sont requises.");
        }
        if (nouvelUtilisateur.getNom() == null || nouvelUtilisateur.getNom().trim().length() < 2) {
            throw new ValidationException("Le nom est obligatoire.");
        }
        if (nouvelUtilisateur.getPrenom() == null || nouvelUtilisateur.getPrenom().trim().length() < 2) {
            throw new ValidationException("Le prénom est obligatoire.");
        }
        if (nouvelUtilisateur.getCin() == null || nouvelUtilisateur.getCin().isBlank()) {
            throw new ValidationException("Le numéro CIN est obligatoire.");
        }
        if (nouvelUtilisateur.getUsername() == null || nouvelUtilisateur.getUsername().trim().length() < 3) {
            throw new ValidationException("Le nom d'utilisateur doit contenir au moins 3 caractères.");
        }
        if (motDePasseClair == null || motDePasseClair.length() < 4) {
            throw new ValidationException("Le mot de passe doit contenir au moins 4 caractères.");
        }
        if (utilisateurDAO.findByUsername(nouvelUtilisateur.getUsername().trim()).isPresent()) {
            throw new ValidationException("Cet identifiant (" + nouvelUtilisateur.getUsername() + ") est déjà utilisé.");
        }

        nouvelUtilisateur.setUsername(nouvelUtilisateur.getUsername().trim());
        nouvelUtilisateur.setPasswordHash(PasswordUtils.hashPassword(motDePasseClair));
        nouvelUtilisateur.setActif(true);
        return utilisateurDAO.create(nouvelUtilisateur);
    }

    /**
     * Vérifie si un utilisateur dispose des droits d'accès (lecture ou écriture) à un module
     * conformément à la matrice « 4. Acteurs et droits d'accès » du cahier des charges.
     */
    public boolean aAccesAuModule(Utilisateur user, String codeModule) {
        if (user == null || user.getRole() == null || codeModule == null) {
            return false;
        }
        String module = codeModule.toUpperCase();
        return switch (user.getRole()) {
            case ADMINISTRATEUR -> Set.of("DASHBOARD", "PATIENTS", "AGENDA", "CAISSE", "CATALOGUE", "ADMIN", "UTILISATEURS")
                    .contains(module);
            case DENTISTE -> Set.of("DASHBOARD", "PATIENTS", "HISTORIQUE_MEDICAL", "AGENDA",
                    "CONSULTATIONS", "DOCUMENTS", "CAISSE", "CATALOGUE")
                    .contains(module);
            case SECRETAIRE -> Set.of("PATIENTS", "AGENDA", "CAISSE", "DOCUMENTS_PRINT")
                    .contains(module);
        };
    }

    /**
     * Vérifie si un utilisateur dispose des droits de création / modification dans un module
     * (par opposition à un accès en simple « consultation »).
     */
    public boolean peutModifierModule(Utilisateur user, String codeModule) {
        if (user == null || user.getRole() == null || codeModule == null) {
            return false;
        }
        String module = codeModule.toUpperCase();
        return switch (user.getRole()) {
            case ADMINISTRATEUR -> Set.of("ADMIN", "UTILISATEURS", "CATALOGUE").contains(module);
            case DENTISTE -> Set.of("PATIENTS", "AGENDA", "CONSULTATIONS", "DOCUMENTS").contains(module);
            case SECRETAIRE -> Set.of("PATIENTS", "AGENDA", "CAISSE").contains(module);
        };
    }

    /**
     * Retourne le module d'accueil par défaut selon le profil connecté.
     */
    public String getModuleAccueil(Utilisateur user) {
        return aAccesAuModule(user, "DASHBOARD") ? "DASHBOARD" : "AGENDA";
    }

    public Utilisateur getUtilisateurConnecte() {
        return utilisateurConnecte;
    }

    public void deconnecter() {
        this.utilisateurConnecte = null;
    }

    public List<Dentiste> listerDentistes() {
        return utilisateurDAO.findAllDentistes();
    }

    public List<Utilisateur> listerTousLesUtilisateurs() {
        return utilisateurDAO.findAll();
    }

    public Utilisateur basculerStatutActif(Integer userId, boolean actif) throws ValidationException {
        Utilisateur u = utilisateurDAO.findById(userId)
                .orElseThrow(() -> new ValidationException("Compte utilisateur introuvable (#" + userId + ")."));
        if (utilisateurConnecte != null && utilisateurConnecte.getId().equals(userId) && !actif) {
            throw new ValidationException("Vous ne pouvez pas désactiver votre propre compte actif.");
        }
        u.setActif(actif);
        return utilisateurDAO.update(u);
    }

    public void reinitialiserMotDePasse(Integer userId, String nouveauMotDePasse) throws ValidationException {
        if (nouveauMotDePasse == null || nouveauMotDePasse.length() < 4) {
            throw new ValidationException("Le nouveau mot de passe doit contenir au moins 4 caractères.");
        }
        Utilisateur u = utilisateurDAO.findById(userId)
                .orElseThrow(() -> new ValidationException("Compte utilisateur introuvable (#" + userId + ")."));
        u.setPasswordHash(PasswordUtils.hashPassword(nouveauMotDePasse));
        utilisateurDAO.update(u);
    }

    /**
     * Permet à l'utilisateur connecté de modifier son propre mot de passe (EF-03).
     */
    public void changerMotDePasse(Integer userId, String ancienMotDePasse, String nouveauMotDePasse)
            throws ValidationException {
        if (ancienMotDePasse == null || ancienMotDePasse.isBlank()) {
            throw new ValidationException("Veuillez saisir votre mot de passe actuel.");
        }
        if (nouveauMotDePasse == null || nouveauMotDePasse.length() < 4) {
            throw new ValidationException("Le nouveau mot de passe doit contenir au moins 4 caractères.");
        }
        Utilisateur u = utilisateurDAO.findById(userId)
                .orElseThrow(() -> new ValidationException("Compte utilisateur introuvable (#" + userId + ")."));
        if (!PasswordUtils.verifyPassword(ancienMotDePasse, u.getPasswordHash())) {
            throw new ValidationException("Le mot de passe actuel est incorrect.");
        }
        u.setPasswordHash(PasswordUtils.hashPassword(nouveauMotDePasse));
        utilisateurDAO.update(u);
        if (utilisateurConnecte != null && utilisateurConnecte.getId().equals(userId)) {
            utilisateurConnecte.setPasswordHash(u.getPasswordHash());
        }
    }

    public boolean supprimerUtilisateur(Integer userId) throws ValidationException {
        if (utilisateurConnecte != null && utilisateurConnecte.getId().equals(userId)) {
            throw new ValidationException("Vous ne pouvez pas supprimer votre propre compte connecté.");
        }
        return utilisateurDAO.delete(userId);
    }
}
