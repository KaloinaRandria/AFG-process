package afg.process.afgprocess.repository.specification;

import afg.process.afgprocess.dto.filtre.FormationFiltre;
import afg.process.afgprocess.model.formation.Formation;
import org.springframework.data.jpa.domain.Specification;

/** Recherche multicritère des formations. */
public final class FormationSpecifications {

    private FormationSpecifications() {
    }

    public static Specification<Formation> filtre(FormationFiltre f) {
        return Criteres.<Formation>pour()
                .contient(f.getQ(), "intitule", "formateur", "procedure.reference", "procedure.titre")
                .egal("procedure.id", f.getProcedure())
                .egal("procedure.direction.id", f.getDirection())
                .egal("statut", f.getStatut())
                .egal("modalite", f.getModalite())
                .entre("dateDebut", f.getDu(), f.getAu())
                .construire();
    }
}
