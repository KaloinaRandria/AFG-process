package afg.process.afgprocess.dto;

import afg.process.afgprocess.model.formation.Formation;
import afg.process.afgprocess.model.procedure.Procedure;
import afg.process.afgprocess.model.utilisateur.Utilisateur;

import java.time.LocalDateTime;

/**
 * Collaborateur bloqué sur une procédure (trop d'échecs consécutifs au quiz).
 * @param formationPrevue formation planifiée où il est déjà convoqué (ou null : à planifier)
 */
public record LigneAFormer(Utilisateur utilisateur, Procedure procedure, int echecs, LocalDateTime dernierEchec,
                           Formation formationPrevue) {
}
