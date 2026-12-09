package afg.process.afgprocess.dto.filtre;

import afg.process.afgprocess.model.formation.ModaliteFormation;
import afg.process.afgprocess.model.formation.StatutFormation;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Critères de la liste des formations. */
@Getter
@Setter
public class FormationFiltre {

    /** Texte cherché dans l'intitulé, le formateur, la référence ou le titre de la procédure. */
    private String q;
    private Integer procedure;
    private Integer direction;
    private StatutFormation statut;
    private ModaliteFormation modalite;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate du;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate au;

    public boolean isActif() {
        return ProcedureFiltre.notEmpty(q) || procedure != null || direction != null || statut != null
                || modalite != null || du != null || au != null;
    }
}
