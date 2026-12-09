package afg.process.afgprocess.service.evaluation;

import afg.process.afgprocess.model.Referentiel;
import afg.process.afgprocess.service.formation.BlocageQuizService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Chiffres du tableau de bord des administrateurs (page d'accueil).
 * La « situation » d'un collaborateur sur une procédure est son dernier quiz terminé,
 * comme dans la vue « situation » du suivi ; seules les procédures actives comptent.
 * Les résultats sont des listes de Map (sérialisées telles quelles pour les graphiques ECharts).
 */
@Service
@Transactional(readOnly = true)
public class TableauDeBordService {

    /** Dernier quiz terminé de chaque collaborateur sur chaque procédure active. */
    private static final String DERNIERS = """
            with derniers as (
                select distinct on (e.id_utilisateur, e.id_procedure)
                       e.id_utilisateur, e.id_procedure, e.note, e.nb_questions, e.resultat
                  from process.evaluation e
                  join process.procedures p on p.id_procedure = e.id_procedure and p.actif
                 where e.statut = 'TERMINEE'
                 order by e.id_utilisateur, e.id_procedure, e.date_fin desc)
            """;

    private static final DateTimeFormatter SEMAINE = DateTimeFormatter.ofPattern("dd/MM");

    @PersistenceContext
    private EntityManager em;

    private final BlocageQuizService blocageQuizService;

    public TableauDeBordService(BlocageQuizService blocageQuizService) {
        this.blocageQuizService = blocageQuizService;
    }

    public Map<String, Object> calculer() {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("kpi", chiffresCles());
        t.put("semaines", parSemaine(12));
        t.put("procedures", parProcedure());
        t.put("directions", parDirection());
        t.put("notes", distributionNotes());
        t.put("questions", questionsEchouees(8));
        return t;
    }

    // ── Chiffres clés ────────────────────────────────────────────────────────

    private Map<String, Object> chiffresCles() {
        Object[] s = (Object[]) em.createNativeQuery(DERNIERS + """
                select count(*),
                       count(*) filter (where resultat = 'ACQUIS'),
                       count(distinct id_utilisateur)
                  from derniers""").getSingleResult();
        Object[] q = (Object[]) em.createNativeQuery("""
                select count(*) filter (where statut = 'TERMINEE'),
                       count(*) filter (where statut = 'TERMINEE' and date_fin >= current_date - 30),
                       count(*) filter (where statut = 'TERMINEE' and date_fin >= current_date - 60
                                                                  and date_fin <  current_date - 30),
                       count(*) filter (where statut = 'EN_COURS'),
                       round(avg(note * 10.0 / nullif(nb_questions, 0)) filter (where statut = 'TERMINEE'), 1)
                  from process.evaluation""").getSingleResult();
        long situations = n(s[0]);
        long acquis = n(s[1]);
        int bloques = blocageQuizService.tousBloques().size();

        Map<String, Object> k = new LinkedHashMap<>();
        k.put("situations", situations);
        k.put("acquis", acquis);
        k.put("bloques", bloques);
        // Formation requise mais quiz encore accessible (1 échec) : à repasser
        k.put("aRepasser", Math.max(0, situations - acquis - bloques));
        k.put("tauxReussite", situations == 0 ? null : Math.round(acquis * 1000.0 / situations) / 10.0);
        k.put("collaborateurs", n(s[2]));
        k.put("quizTermines", n(q[0]));
        k.put("quiz30j", n(q[1]));
        k.put("quiz30jAvant", n(q[2]));
        k.put("enCours", n(q[3]));
        k.put("noteMoyenne", q[4] == null ? null : ((Number) q[4]).doubleValue());
        // Seuil le plus courant des procédures actives (repère sur la distribution des notes)
        Object seuil = em.createNativeQuery(
                "select mode() within group (order by seuil_reussite) from process.procedures where actif")
                .getSingleResult();
        k.put("seuil", seuil == null ? null : ((Number) seuil).intValue());
        return k;
    }

    // ── Activité par semaine ─────────────────────────────────────────────────

    /** Quiz terminés par semaine (lundi), acquis / formation requise, sur les n dernières semaines. */
    private List<Map<String, Object>> parSemaine(int n) {
        LocalDate lundi = LocalDate.now().with(java.time.DayOfWeek.MONDAY);
        LocalDate debut = lundi.minusWeeks(n - 1L);
        Map<LocalDate, long[]> m = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) m.put(debut.plusWeeks(i), new long[2]);

        List<?> lignes = em.createNativeQuery("""
                select cast(date_trunc('week', date_fin) as date),
                       count(*) filter (where resultat = 'ACQUIS'),
                       count(*) filter (where resultat = 'FORMATION_REQUISE')
                  from process.evaluation
                 where statut = 'TERMINEE' and date_fin >= :debut
                 group by 1""").setParameter("debut", debut.atStartOfDay()).getResultList();
        for (Object o : lignes) {
            Object[] l = (Object[]) o;
            long[] v = m.get(date(l[0]));
            if (v != null) { v[0] = n(l[1]); v[1] = n(l[2]); }
        }
        List<Map<String, Object>> r = new ArrayList<>();
        m.forEach((sem, v) -> r.add(Map.of("semaine", sem.format(SEMAINE), "acquis", v[0], "formation", v[1])));
        return r;
    }

    // ── Réussite par procédure et par direction ──────────────────────────────

    private List<Map<String, Object>> parProcedure() {
        List<?> lignes = em.createNativeQuery(DERNIERS + """
                select p.id_procedure, p.reference, p.titre,
                       count(d.id_utilisateur),
                       count(*) filter (where d.resultat = 'ACQUIS'),
                       round(avg(d.note * 10.0 / nullif(d.nb_questions, 0)), 1)
                  from process.procedures p
                  left join derniers d on d.id_procedure = p.id_procedure
                 where p.actif
                 group by p.id_procedure, p.reference, p.titre
                 order by p.reference""").getResultList();
        List<Map<String, Object>> r = new ArrayList<>();
        for (Object o : lignes) {
            Object[] l = (Object[]) o;
            long total = n(l[3]);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n(l[0]));
            m.put("reference", l[1]);
            m.put("titre", l[2]);
            m.put("evalues", total);
            m.put("acquis", total == 0 ? 0 : n(l[4]));
            m.put("formation", total == 0 ? 0 : total - n(l[4]));
            m.put("noteMoyenne", l[5] == null ? null : ((Number) l[5]).doubleValue());
            r.add(m);
        }
        return r;
    }

    private List<Map<String, Object>> parDirection() {
        List<?> lignes = em.createNativeQuery(DERNIERS + """
                select s.id_service, coalesce(s.acronyme, 'Sans direction'),
                       count(*), count(*) filter (where d.resultat = 'ACQUIS')
                  from derniers d
                  join %1$s.utilisateur u on u.id_utilisateur = d.id_utilisateur
                  left join %1$s.service s on s.id_service = u.id_service
                 group by s.id_service, s.acronyme
                 order by count(*) desc""".formatted(Referentiel.SCHEMA)).getResultList();
        List<Map<String, Object>> r = new ArrayList<>();
        for (Object o : lignes) {
            Object[] l = (Object[]) o;
            long total = n(l[2]), acquis = n(l[3]);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l[0] == null ? null : n(l[0]));
            m.put("direction", l[1]);
            m.put("acquis", acquis);
            m.put("formation", total - acquis);
            r.add(m);
        }
        return r;
    }

    // ── Notes et questions ───────────────────────────────────────────────────

    /** Nombre de quiz terminés par note (0 à 10 bonnes réponses). */
    private List<Long> distributionNotes() {
        long[] v = new long[11];
        for (Object o : em.createNativeQuery("""
                select least(10, greatest(0, round(note * 10.0 / nullif(nb_questions, 0)))), count(*)
                  from process.evaluation where statut = 'TERMINEE' group by 1""").getResultList()) {
            Object[] l = (Object[]) o;
            if (l[0] != null) v[(int) n(l[0])] = n(l[1]);
        }
        List<Long> r = new ArrayList<>();
        for (long x : v) r.add(x);
        return r;
    }

    /** Questions actives les plus souvent manquées (au moins 5 réponses), à revoir en formation. */
    private List<Map<String, Object>> questionsEchouees(int limite) {
        List<?> lignes = em.createNativeQuery("""
                select q.id_question, p.reference, q.enonce, count(*),
                       count(*) filter (where not coalesce(r.correct, false))
                  from process.evaluation_reponse r
                  join process.evaluation e on e.id_evaluation = r.id_evaluation and e.statut = 'TERMINEE'
                  join process.question q on q.id_question = r.id_question and q.actif
                  join process.procedures p on p.id_procedure = q.id_procedure and p.actif
                 group by q.id_question, p.reference, q.enonce
                having count(*) >= 5
                 order by count(*) filter (where not coalesce(r.correct, false)) * 1.0 / count(*) desc, count(*) desc
                 limit :limite""").setParameter("limite", limite).getResultList();
        List<Map<String, Object>> r = new ArrayList<>();
        for (Object o : lignes) {
            Object[] l = (Object[]) o;
            long total = n(l[3]), ratees = n(l[4]);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("reference", l[1]);
            m.put("enonce", l[2]);
            m.put("reponses", total);
            m.put("tauxErreur", Math.round(ratees * 100.0 / total));
            r.add(m);
        }
        return r;
    }

    /** Hibernate 7 renvoie une LocalDate pour une colonne date ; un pilote plus ancien, une java.sql.Date. */
    private static LocalDate date(Object o) {
        return o instanceof java.sql.Date d ? d.toLocalDate() : (LocalDate) o;
    }

    private static long n(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
