package afg.process.afgprocess.model;

/**
 * Schéma PostgreSQL du référentiel commun aux applis achat, process et RH : utilisateurs et
 * directions (table {@code service}). Cette appli n'y a qu'un droit de LECTURE : les comptes et
 * les directions se créent et se modifient dans l'application RH (afg-rh).
 * Voir AFG-approv-achat/docs/plan-migration-referentiel.md et
 * afg-rh/docs/plan-centralisation-referentiel.md (afg-rh seule à écrire depuis la phase 4).
 */
public final class Referentiel {

    public static final String SCHEMA = "referentiel";

    private Referentiel() {
    }
}
