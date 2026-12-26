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

    private final UtilisateurDAO utilisateurDAO;
    private Utilisateur utilisateurConnecte;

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
    public Utilisateur authentifier(String username, String plainPassword) throws AuthentificationException {
        if (username == null || username.isBlank() || plainPassword == null || plainPassword.isBlank()) {
            throw new AuthentificationException("Veuillez saisir votre nom d'utilisateur et votre mot de passe.");
        }

        Optional<Utilisateur> optUser = utilisateurDAO.findByUsername(username.trim());
        if (optUser.isEmpty()) {
            throw new AuthentificationException("Identifiant ou mot de passe incorrect.");
        }

        Utilisateur user = optUser.get();
        if (!user.isActif()) {
            throw new AuthentificationException("Ce compte utilisateur est désactivé. Contactez l'administrateur.");
        }

        if (!PasswordUtils.verifyPassword(plainPassword, user.getPasswordHash())) {
            throw new AuthentificationException("Identifiant ou mot de passe incorrect.");
        }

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
     * Vérifie si un utilisateur dispose des droits d'accès à un module fonctionnel donné.
     */
    public boolean aAccesAuModule(Utilisateur user, String codeModule) {
        if (user == null || user.getRole() == null || codeModule == null) {
            return false;
        }
        RoleUtilisateur role = user.getRole();
        return switch (role) {
            case ADMINISTRATEUR -> true; // Accès complet à tous les modules
            case DENTISTE -> Set.of("DASHBOARD", "PATIENTS", "AGENDA", "CONSULTATIONS", "DOCUMENTS", "CAISSE")
                    .contains(codeModule.toUpperCase());
            case SECRETAIRE -> Set.of("DASHBOARD", "PATIENTS", "AGENDA", "CAISSE")
                    .contains(codeModule.toUpperCase());
        };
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

    public boolean supprimerUtilisateur(Integer userId) throws ValidationException {
        if (utilisateurConnecte != null && utilisateurConnecte.getId().equals(userId)) {
            throw new ValidationException("Vous ne pouvez pas supprimer votre propre compte connecté.");
        }
        return utilisateurDAO.delete(userId);
    }
}
