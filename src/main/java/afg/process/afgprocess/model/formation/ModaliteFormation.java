package afg.process.afgprocess.model.formation;

import lombok.Getter;

/** Déroulement de la formation : en salle ou à distance par Microsoft Teams. */
@Getter
public enum ModaliteFormation {
    PRESENTIEL("Présentiel", "fa-chalkboard-teacher"),
    TEAMS("Microsoft Teams", "fa-video");

    private final String libelle;
    private final String icone;

    ModaliteFormation(String libelle, String icone) {
        this.libelle = libelle;
        this.icone = icone;
    }
}
