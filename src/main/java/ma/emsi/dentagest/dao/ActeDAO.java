package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.CategorieActe;

import java.util.List;
import java.util.Optional;

/**
 * Interface DAO pour le catalogue des actes dentaires.
 */
public interface ActeDAO extends GenericDAO<Acte, Integer> {

    Optional<Acte> findByCode(String code);

    List<Acte> findByCategorie(CategorieActe categorie);
}
