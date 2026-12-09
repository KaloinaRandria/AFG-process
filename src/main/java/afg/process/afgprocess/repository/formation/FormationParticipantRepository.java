package afg.process.afgprocess.repository.formation;

import afg.process.afgprocess.model.formation.FormationParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface FormationParticipantRepository extends JpaRepository<FormationParticipant, Integer> {

    // Dernière présence à une formation terminée, par [idUtilisateur, idProcedure, date de saisie de la présence] :
    // les échecs au quiz antérieurs à cette date ne comptent plus.

    String DEBLOCAGES = """
            select fp.utilisateur.id, f.procedure.id, max(f.dateCloture) from FormationParticipant fp join fp.formation f
            where fp.present = true and f.statut = afg.process.afgprocess.model.formation.StatutFormation.TERMINEE""";
    String PAR_COUPLE = " group by fp.utilisateur.id, f.procedure.id";

    @Query(DEBLOCAGES + " and fp.utilisateur.id = :idUtilisateur" + PAR_COUPLE)
    List<Object[]> deblocagesUtilisateur(int idUtilisateur);

    @Query(DEBLOCAGES + " and f.procedure.id = :idProcedure" + PAR_COUPLE)
    List<Object[]> deblocagesProcedure(Integer idProcedure);

    @Query(DEBLOCAGES + PAR_COUPLE)
    List<Object[]> deblocages();

    /** Convocations à des formations planifiées (toutes procédures). */
    @Query("""
            select fp from FormationParticipant fp join fetch fp.formation f
            where f.statut = afg.process.afgprocess.model.formation.StatutFormation.PLANIFIEE
            order by f.dateDebut""")
    List<FormationParticipant> convocationsPlanifiees();

    /** Formations d'un collaborateur, de la plus récente à la plus ancienne. */
    @Query("""
            select fp from FormationParticipant fp join fetch fp.formation f join fetch f.procedure p join fetch p.direction
            where fp.utilisateur.id = :idUtilisateur
            order by f.dateDebut desc""")
    List<FormationParticipant> findByUtilisateur(int idUtilisateur);

    boolean existsByFormationIdAndUtilisateurId(Integer idFormation, int idUtilisateur);
}
