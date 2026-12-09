package afg.process.afgprocess.model.formation;

import lombok.Getter;

@Getter
public enum StatutFormation {
    /** Créée, en attente de la saisie de la présence. */
    PLANIFIEE("Planifiée", "st-encours"),
    /** Présence saisie et fiche de présence jointe : les présents peuvent repasser le quiz. */
    TERMINEE("Terminée", "st-acquis"),
    ANNULEE("Annulée", "st-neutre");

    private final String libelle;
    /** Classe CSS du badge. */
    private final String badge;

    StatutFormation(String libelle, String badge) {
        this.libelle = libelle;
        this.badge = badge;
    }
}
