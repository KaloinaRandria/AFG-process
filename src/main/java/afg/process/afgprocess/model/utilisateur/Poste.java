package afg.process.afgprocess.model.utilisateur;

import afg.process.afgprocess.model.Referentiel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Poste d'un collaborateur, lu dans le référentiel commun (referentiel.poste), en lecture seule :
 * les postes se gèrent dans l'application RH (afg-rh).
 */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "poste", schema = Referentiel.SCHEMA)
public class Poste {

    @Id
    @Column(name = "id_poste", insertable = false, updatable = false)
    private Integer id;

    /** Intitulé du poste, ex. « Administrateur Systèmes et Réseaux ». */
    @Column(name = "poste", insertable = false, updatable = false)
    private String libelle;
}
