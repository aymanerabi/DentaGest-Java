package ma.emsi.dentagest.service;

import ma.emsi.dentagest.dao.UtilisateurDAO;
import ma.emsi.dentagest.dao.UtilisateurDAOImpl;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.PasswordUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Service métier gérant l'authentification sécurisée (hachage SHA-256 selon RG-08)
 * et le contrôle d'accès basé sur les rôles (RBAC).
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
}
