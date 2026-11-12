package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Entité représentant un acte dentaire codifié dans le catalogue tarifaire du cabinet.
 */
public class Acte implements Serializable {

    private Integer id;
    private String code;
    private String libelle;
    private CategorieActe categorie;
    private BigDecimal tarifBase;
    private String description;

    public Acte() {
        this.tarifBase = BigDecimal.ZERO;
        this.categorie = CategorieActe.SOINS_CONSERVATEURS;
    }

    public Acte(Integer id, String code, String libelle, CategorieActe categorie,
                BigDecimal tarifBase, String description) {
        this.id = id;
        this.code = code;
        this.libelle = libelle;
        this.categorie = categorie;
        this.tarifBase = tarifBase != null ? tarifBase : BigDecimal.ZERO;
        this.description = description;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getLibelle() {
        return libelle;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle;
    }

    public CategorieActe getCategorie() {
        return categorie;
    }

    public void setCategorie(CategorieActe categorie) {
        this.categorie = categorie;
    }

    public BigDecimal getTarifBase() {
        return tarifBase;
    }

    public void setTarifBase(BigDecimal tarifBase) {
        this.tarifBase = tarifBase;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Acte acte)) return false;
        if (id != null && acte.id != null) {
            return Objects.equals(id, acte.id);
        }
        return Objects.equals(code, acte.code);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(code);
    }

    @Override
    public String toString() {
        return code + " - " + libelle + " (" + tarifBase + " MAD)";
    }
}
