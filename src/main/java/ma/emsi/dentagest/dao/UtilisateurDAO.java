package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Utilisateur;

import java.util.List;
import java.util.Optional;

/**
 * Interface DAO pour la gestion des utilisateurs (Administrateur, Dentiste, Secrétaire).
 */
public interface UtilisateurDAO extends GenericDAO<Utilisateur, Integer> {

    Optional<Utilisateur> findByUsername(String username);

    List<Dentiste> findAllDentistes();
}
