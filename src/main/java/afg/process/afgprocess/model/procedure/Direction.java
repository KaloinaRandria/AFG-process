package afg.process.afgprocess.model.procedure;

import afg.process.afgprocess.model.Referentiel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Direction de la banque, lue dans le référentiel commun (referentiel.service) : chaque
 * direction possède ses procédures. Les directions se créent et se modifient dans l'application RH (afg-rh)
 * (écran Organisation) ; ici elles sont en lecture seule.
 */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "service", schema = Referentiel.SCHEMA)
public class Direction {

    @Id
    @Column(name = "id_service", insertable = false, updatable = false)
    private Integer id;

    /** Sigle court, ex. DSI, DRH (colonne acronyme du référentiel). */
    @Column(name = "acronyme", insertable = false, updatable = false)
    private String code;

    @Column(insertable = false, updatable = false)
    private String libelle;

    @Column(insertable = false, updatable = false)
    private boolean actif = true;

    public String getNomAffiche() {
        return code == null ? libelle : code + " – " + libelle;
    }
}
