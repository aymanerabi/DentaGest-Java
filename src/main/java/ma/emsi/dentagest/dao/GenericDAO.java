package ma.emsi.dentagest.dao;

import java.util.List;
import java.util.Optional;

/**
 * Interface générique définissant le contrat CRUD standard pour tous les DAOs de DentaGest.
 *
 * @param <T>  Type de l'entité métier
 * @param <ID> Type de l'identifiant (clé primaire)
 */
public interface GenericDAO<T, ID> {

    T create(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    T update(T entity);

    boolean delete(ID id);
}
