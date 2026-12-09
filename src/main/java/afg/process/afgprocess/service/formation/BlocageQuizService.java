package afg.process.afgprocess.service.formation;

import afg.process.afgprocess.model.evaluation.ResultatEvaluation;
import afg.process.afgprocess.repository.evaluation.EvaluationRepository;
import afg.process.afgprocess.repository.formation.FormationParticipantRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Règle de blocage du quiz : un collaborateur qui échoue {@code app.quiz.echecs-avant-formation} (2) fois
 * de suite au quiz d'une procédure ne peut plus le passer ; il doit suivre une formation. Sa présence,
 * saisie à la clôture d'une formation sur cette procédure, remet le compteur à zéro : seuls comptent
 * les quiz terminés après la dernière présence.
 */
@Service
@Transactional(readOnly = true)
public class BlocageQuizService {

    /** Couple collaborateur × procédure. */
    public record Cle(int idUtilisateur, int idProcedure) {
    }

    /**
     * Échecs consécutifs d'un collaborateur sur une procédure depuis sa dernière formation suivie
     * (seuls les couples avec au moins un échec en cours sont calculés).
     */
    public record Situation(int echecs, LocalDateTime dernierEchec, boolean bloque) {
    }

    private final EvaluationRepository evaluationRepository;
    private final FormationParticipantRepository participantRepository;

    @Value("${app.quiz.echecs-avant-formation:2}")
    private int echecsAvantFormation;

    public BlocageQuizService(EvaluationRepository evaluationRepository,
                              FormationParticipantRepository participantRepository) {
        this.evaluationRepository = evaluationRepository;
        this.participantRepository = participantRepository;
    }

    public int getEchecsAvantFormation() {
        return echecsAvantFormation;
    }

    /** Le collaborateur doit suivre une formation avant de repasser le quiz de cette procédure. */
    public boolean estBloque(int idUtilisateur, Integer idProcedure) {
        Map<Cle, Situation> m = situations(
                evaluationRepository.resultatsUtilisateurProcedure(idUtilisateur, idProcedure),
                participantRepository.deblocagesUtilisateur(idUtilisateur));
        Situation s = m.get(new Cle(idUtilisateur, idProcedure));
        return s != null && s.bloque();
    }

    /** Procédures dont le quiz est bloqué pour ce collaborateur. */
    public Set<Integer> proceduresBloquees(int idUtilisateur) {
        Set<Integer> ids = new HashSet<>();
        situations(evaluationRepository.resultatsUtilisateur(idUtilisateur),
                participantRepository.deblocagesUtilisateur(idUtilisateur))
                .forEach((cle, s) -> {
                    if (s.bloque()) ids.add(cle.idProcedure());
                });
        return ids;
    }

    /** Collaborateurs en échec sur cette procédure (id du collaborateur → situation). */
    public Map<Integer, Situation> situationsProcedure(Integer idProcedure) {
        Map<Integer, Situation> m = new HashMap<>();
        situations(evaluationRepository.resultatsProcedure(idProcedure),
                participantRepository.deblocagesProcedure(idProcedure))
                .forEach((cle, s) -> m.put(cle.idUtilisateur(), s));
        return m;
    }

    /** Tous les couples collaborateur × procédure bloqués. */
    public Map<Cle, Situation> tousBloques() {
        Map<Cle, Situation> m = situations(evaluationRepository.resultats(), participantRepository.deblocages());
        m.values().removeIf(s -> !s.bloque());
        return m;
    }

    /**
     * @param resultats  [idUtilisateur, idProcedure, dateFin, resultat], du plus récent au plus ancien
     * @param deblocages [idUtilisateur, idProcedure, date de la dernière présence à une formation]
     */
    private Map<Cle, Situation> situations(List<Object[]> resultats, List<Object[]> deblocages) {
        Map<Cle, LocalDateTime> depuis = new HashMap<>();
        for (Object[] d : deblocages) {
            depuis.put(new Cle((Integer) d[0], (Integer) d[1]), (LocalDateTime) d[2]);
        }
        Map<Cle, int[]> echecs = new LinkedHashMap<>();
        Map<Cle, LocalDateTime> dernier = new HashMap<>();
        Set<Cle> arretes = new HashSet<>();   // série interrompue (réussite ou formation suivie)
        for (Object[] r : resultats) {
            Cle cle = new Cle((Integer) r[0], (Integer) r[1]);
            if (arretes.contains(cle)) continue;
            LocalDateTime dateFin = (LocalDateTime) r[2];
            LocalDateTime formation = depuis.get(cle);
            if (r[3] != ResultatEvaluation.FORMATION_REQUISE || (formation != null && !dateFin.isAfter(formation))) {
                arretes.add(cle);
                continue;
            }
            echecs.computeIfAbsent(cle, k -> new int[1])[0]++;
            dernier.putIfAbsent(cle, dateFin);
        }
        Map<Cle, Situation> m = new LinkedHashMap<>();
        echecs.forEach((cle, n) -> m.put(cle, new Situation(n[0], dernier.get(cle), n[0] >= echecsAvantFormation)));
        return m;
    }
}
