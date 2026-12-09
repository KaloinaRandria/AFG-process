package afg.process.afgprocess.dto;

import afg.process.afgprocess.model.formation.Formation;
import afg.process.afgprocess.model.utilisateur.Utilisateur;

import java.time.LocalDateTime;

/**
 * Collaborateur proposé à la convocation d'une formation : en échec au quiz de la procédure
 * (bloqué au-delà du nombre d'échecs autorisés), ou déjà convoqué.
 * @param autreFormation autre formation planifiée sur la procédure où il est déjà convoqué (ou null)
 */
public record CandidatFormation(Utilisateur utilisateur, int echecs, LocalDateTime dernierEchec, boolean bloque,
                                Formation autreFormation) {
}
