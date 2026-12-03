package afg.process.afgprocess.model.utilisateur;

import lombok.Getter;

@Getter
public enum TypeDemande {
    /** Premiers rôles donnés à un collaborateur du référentiel qui n'en avait pas. */
    CREATION("Ouverture d'accès"),
    /** Changement (ou retrait) des rôles d'un collaborateur qui en a déjà. */
    MODIFICATION("Modification des rôles");

    private final String libelle;

    TypeDemande(String libelle) {
        this.libelle = libelle;
    }
}
