package afg.process.afgprocess.model;

/**
 * Schéma PostgreSQL du référentiel commun aux applis achat et process : utilisateurs et
 * directions (table {@code service}). Cette appli n'y a qu'un droit de LECTURE : les comptes et
 * les directions se créent et se modifient dans l'appli achat.
 * Voir AFG-approv-achat/docs/plan-migration-referentiel.md.
 */
public final class Referentiel {

    public static final String SCHEMA = "referentiel";

    private Referentiel() {
    }
}
