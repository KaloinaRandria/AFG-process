package afg.process.afgprocess.dto;

import afg.process.afgprocess.model.formation.Formation;
import afg.process.afgprocess.model.formation.FormationParticipant;
import afg.process.afgprocess.model.formation.ModaliteFormation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Saisie d'une formation : quoi (procédure, intitulé), qui (formateur, participants), quand, où. */
@Getter
@Setter
public class FormationForm {

    private Integer id;

    @NotNull(message = "Choisissez la procédure concernée.")
    private Integer idProcedure;

    @NotBlank(message = "L'intitulé est obligatoire.")
    @Size(max = 255, message = "Intitulé : 255 caractères au maximum.")
    private String intitule;

    @Size(max = 2000, message = "Description : 2000 caractères au maximum.")
    private String description;

    @NotBlank(message = "Indiquez le formateur.")
    @Size(max = 255, message = "Formateur : 255 caractères au maximum.")
    private String formateur;

    @NotNull(message = "Choisissez la modalité (présentiel ou Teams).")
    private ModaliteFormation modalite = ModaliteFormation.PRESENTIEL;

    @Size(max = 500, message = "Lieu ou lien Teams : 500 caractères au maximum.")
    private String lieu;

    @NotNull(message = "Indiquez la date et l'heure de début.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime dateDebut;

    @NotNull(message = "Indiquez la date et l'heure de fin.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime dateFin;

    /** Id des collaborateurs convoqués. */
    private List<Integer> participants = new ArrayList<>();

    public static FormationForm depuis(Formation f) {
        FormationForm form = new FormationForm();
        form.id = f.getId();
        form.idProcedure = f.getProcedure().getId();
        form.intitule = f.getIntitule();
        form.description = f.getDescription();
        form.formateur = f.getFormateur();
        form.modalite = f.getModalite();
        form.lieu = f.getLieu();
        form.dateDebut = f.getDateDebut();
        form.dateFin = f.getDateFin();
        form.participants = new ArrayList<>(f.getParticipants().stream()
                .map(FormationParticipant::getUtilisateur).map(u -> u.getId()).toList());
        return form;
    }
}
