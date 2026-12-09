package afg.process.afgprocess.service.formation;

import afg.process.afgprocess.dto.CandidatFormation;
import afg.process.afgprocess.dto.FormationForm;
import afg.process.afgprocess.dto.LigneAFormer;
import afg.process.afgprocess.dto.filtre.FormationFiltre;
import afg.process.afgprocess.model.formation.Formation;
import afg.process.afgprocess.model.formation.FormationParticipant;
import afg.process.afgprocess.model.formation.ModaliteFormation;
import afg.process.afgprocess.model.formation.StatutFormation;
import afg.process.afgprocess.model.procedure.Procedure;
import afg.process.afgprocess.model.utilisateur.Utilisateur;
import afg.process.afgprocess.repository.formation.FormationParticipantRepository;
import afg.process.afgprocess.repository.formation.FormationRepository;
import afg.process.afgprocess.repository.procedure.ProcedureRepository;
import afg.process.afgprocess.repository.specification.FormationSpecifications;
import afg.process.afgprocess.repository.utilisateur.UtilisateurRepository;
import afg.process.afgprocess.service.exception.MetierException;
import afg.process.afgprocess.service.formation.BlocageQuizService.Cle;
import afg.process.afgprocess.service.formation.BlocageQuizService.Situation;
import afg.process.afgprocess.service.procedure.ProcedureService;
import afg.process.afgprocess.service.stockage.StockageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Suivi des formations : planification (procédure, formateur, date, modalité, participants),
 * puis clôture par le responsable (fiche de présence jointe, présents cochés) qui débloque le quiz des présents.
 */
@Service
@Transactional(readOnly = true)
public class FormationService {

    private final FormationRepository formationRepository;
    private final FormationParticipantRepository participantRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ProcedureRepository procedureRepository;
    private final ProcedureService procedureService;
    private final BlocageQuizService blocageQuizService;
    private final StockageService stockageService;

    public FormationService(FormationRepository formationRepository, FormationParticipantRepository participantRepository,
                            UtilisateurRepository utilisateurRepository, ProcedureRepository procedureRepository,
                            ProcedureService procedureService, BlocageQuizService blocageQuizService,
                            StockageService stockageService) {
        this.formationRepository = formationRepository;
        this.participantRepository = participantRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.procedureRepository = procedureRepository;
        this.procedureService = procedureService;
        this.blocageQuizService = blocageQuizService;
        this.stockageService = stockageService;
    }

    // ── Consultation ─────────────────────────────────────────────────────────

    public Page<Formation> rechercher(FormationFiltre filtre, Pageable pageable) {
        Page<Formation> page = formationRepository.findAll(FormationSpecifications.filtre(filtre), pageable);
        page.forEach(f -> f.getParticipants().size());   // nombre de participants et de présents
        return page;
    }

    /** Formation avec ses participants. */
    public Formation get(Integer id) {
        Formation f = formationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        f.getParticipants().size();
        f.getParticipants().sort(Comparator.comparing((FormationParticipant p) -> p.getUtilisateur().getNomComplet(),
                String.CASE_INSENSITIVE_ORDER));
        return f;
    }

    /** Formation visible par un administrateur ou par un collaborateur convoqué. */
    public Formation getPourUtilisateur(Integer id, Utilisateur moi) {
        if (!moi.isAdmin() && !participantRepository.existsByFormationIdAndUtilisateurId(id, moi.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return get(id);
    }

    /** Formations auxquelles le collaborateur est (ou a été) convoqué, de la plus récente à la plus ancienne. */
    public List<FormationParticipant> mesFormations(Utilisateur moi) {
        return participantRepository.findByUtilisateur(moi.getId());
    }

    /** Formation planifiée sur la procédure où le collaborateur est convoqué (la plus proche), ou null. */
    public Formation formationPrevue(Utilisateur moi, Integer idProcedure) {
        return participantRepository.findByUtilisateur(moi.getId()).stream()
                .map(FormationParticipant::getFormation)
                .filter(f -> f.isPlanifiee() && f.getProcedure().getId().equals(idProcedure))
                .min(Comparator.comparing(Formation::getDateDebut))
                .orElse(null);
    }

    /**
     * Collaborateurs bloqués (trop d'échecs consécutifs au quiz), toutes procédures, avec la formation
     * planifiée où ils sont déjà convoqués. Les collaborateurs désactivés sont ignorés.
     */
    public List<LigneAFormer> aFormer(Integer idProcedure, Integer idDirection) {
        Map<Cle, Situation> bloques = blocageQuizService.tousBloques();
        if (bloques.isEmpty()) return List.of();
        Map<Integer, Utilisateur> utilisateurs = parId(utilisateurRepository.findAllById(
                bloques.keySet().stream().map(Cle::idUtilisateur).collect(Collectors.toSet())), Utilisateur::getId);
        Map<Integer, Procedure> procedures = parId(procedureRepository.findAllById(
                bloques.keySet().stream().map(Cle::idProcedure).collect(Collectors.toSet())), Procedure::getId);
        Map<Cle, Formation> prevues = convocationsPlanifiees();

        List<LigneAFormer> lignes = new ArrayList<>();
        bloques.forEach((cle, s) -> {
            Utilisateur u = utilisateurs.get(cle.idUtilisateur());
            Procedure p = procedures.get(cle.idProcedure());
            if (u == null || !u.isActif() || p == null) return;
            if (idProcedure != null && !idProcedure.equals(p.getId())) return;
            if (idDirection != null && !idDirection.equals(p.getDirection().getId())) return;
            lignes.add(new LigneAFormer(u, p, s.echecs(), s.dernierEchec(), prevues.get(cle)));
        });
        lignes.sort(Comparator.comparing((LigneAFormer l) -> l.formationPrevue() != null)
                .thenComparing(l -> l.procedure().getReference())
                .thenComparing(l -> l.utilisateur().getNomComplet(), String.CASE_INSENSITIVE_ORDER));
        return lignes;
    }

    /**
     * Collaborateurs proposés à la convocation : ceux qui sont en échec au dernier quiz de la procédure
     * (les bloqués d'abord), plus les participants déjà convoqués à cette formation.
     */
    public List<CandidatFormation> candidats(Integer idProcedure, Integer idFormation, Collection<Integer> dejaConvoques) {
        if (idProcedure == null) return List.of();
        Map<Integer, Situation> situations = blocageQuizService.situationsProcedure(idProcedure);
        Set<Integer> ids = new HashSet<>(situations.keySet());
        ids.addAll(dejaConvoques);
        Map<Cle, Formation> prevues = convocationsPlanifiees();

        List<CandidatFormation> candidats = new ArrayList<>();
        for (Utilisateur u : utilisateurRepository.findAllById(ids)) {
            if (!u.isActif() && !dejaConvoques.contains(u.getId())) continue;
            Situation s = situations.get(u.getId());
            Formation autre = prevues.get(new Cle(u.getId(), idProcedure));
            if (autre != null && autre.getId().equals(idFormation)) autre = null;
            candidats.add(new CandidatFormation(u, s == null ? 0 : s.echecs(), s == null ? null : s.dernierEchec(),
                    s != null && s.bloque(), autre));
        }
        candidats.sort(Comparator.comparing((CandidatFormation c) -> !c.bloque())
                .thenComparing(c -> c.utilisateur().getNomComplet(), String.CASE_INSENSITIVE_ORDER));
        return candidats;
    }

    // ── Écriture ─────────────────────────────────────────────────────────────

    /** Crée ou modifie une formation planifiée. */
    @Transactional
    public Formation enregistrer(FormationForm form, Utilisateur moi) {
        Formation f;
        if (form.getId() == null) {
            f = new Formation();
            f.setResponsable(utilisateurRepository.getReferenceById(moi.getId()));
            f.setDateCreation(LocalDateTime.now());
            f.setStatut(StatutFormation.PLANIFIEE);
        } else {
            f = get(form.getId());
            if (!f.isPlanifiee()) {
                throw new MetierException("Cette formation est " + f.getStatut().getLibelle().toLowerCase()
                        + " : elle ne peut plus être modifiée.");
            }
        }
        if (!form.getDateFin().isAfter(form.getDateDebut())) {
            throw new MetierException("La fin de la formation doit être postérieure à son début.");
        }
        String lieu = vide(form.getLieu());
        if (form.getModalite() == ModaliteFormation.TEAMS && lieu != null && !lieu.matches("(?i)^https://\\S+$")) {
            throw new MetierException("Le lien de la réunion Teams doit commencer par https://");
        }
        Set<Integer> ids = new LinkedHashSet<>(form.getParticipants() == null ? List.of() : form.getParticipants());
        ids.remove(null);
        if (ids.isEmpty()) {
            throw new MetierException("Convoquez au moins un collaborateur.");
        }

        f.setProcedure(procedureService.get(form.getIdProcedure()));
        f.setIntitule(form.getIntitule().trim());
        f.setDescription(vide(form.getDescription()));
        f.setFormateur(form.getFormateur().trim());
        f.setModalite(form.getModalite());
        f.setLieu(lieu);
        f.setDateDebut(form.getDateDebut());
        f.setDateFin(form.getDateFin());

        // Participants : retirés, conservés, ajoutés
        f.getParticipants().removeIf(p -> !ids.contains(p.getUtilisateur().getId()));
        Set<Integer> presents = f.getParticipants().stream().map(p -> p.getUtilisateur().getId()).collect(Collectors.toSet());
        List<Utilisateur> nouveaux = utilisateurRepository.findAllById(
                ids.stream().filter(id -> !presents.contains(id)).toList());
        if (nouveaux.size() != ids.size() - presents.size()) {
            throw new MetierException("Collaborateur introuvable dans la liste des participants.");
        }
        for (Utilisateur u : nouveaux) {
            if (!u.isActif()) {
                throw new MetierException(u.getNomComplet() + " est désactivé : il ne peut pas être convoqué.");
            }
            f.getParticipants().add(new FormationParticipant(f, u));
        }
        return formationRepository.save(f);
    }

    /**
     * Clôture : le responsable joint la fiche de présence et coche les présents.
     * Les présents peuvent de nouveau passer le quiz de la procédure.
     */
    @Transactional
    public Formation cloturer(Integer id, Collection<Integer> idsPresents, MultipartFile fichePresence, Utilisateur moi) {
        Formation f = get(id);
        if (!f.isPlanifiee()) {
            throw new MetierException("Cette formation est déjà " + f.getStatut().getLibelle().toLowerCase() + ".");
        }
        if (!f.isCommencee()) {
            throw new MetierException("La présence ne peut être saisie qu'une fois la formation commencée.");
        }
        Set<Integer> presents = new HashSet<>(idsPresents == null ? List.of() : idsPresents);
        f.setFichePresenceStockee(stockageService.enregistrerFichePresence(fichePresence, f.getId()));
        f.setFichePresenceNom(fichePresence.getOriginalFilename());
        for (FormationParticipant p : f.getParticipants()) {
            p.setPresent(presents.contains(p.getUtilisateur().getId()));
        }
        f.setStatut(StatutFormation.TERMINEE);
        f.setDateCloture(LocalDateTime.now());
        f.setCloturePar(utilisateurRepository.getReferenceById(moi.getId()));
        return f;
    }

    @Transactional
    public Formation annuler(Integer id, String motif) {
        Formation f = get(id);
        if (!f.isPlanifiee()) {
            throw new MetierException("Seule une formation planifiée peut être annulée.");
        }
        if (vide(motif) == null) {
            throw new MetierException("Indiquez le motif de l'annulation.");
        }
        f.setStatut(StatutFormation.ANNULEE);
        f.setMotifAnnulation(motif.trim());
        return f;
    }

    // ── Outils ───────────────────────────────────────────────────────────────

    /** Formation planifiée où chaque collaborateur est convoqué, par couple collaborateur × procédure. */
    private Map<Cle, Formation> convocationsPlanifiees() {
        Map<Cle, Formation> m = new HashMap<>();
        for (FormationParticipant fp : participantRepository.convocationsPlanifiees()) {
            m.putIfAbsent(new Cle(fp.getUtilisateur().getId(), fp.getFormation().getProcedure().getId()), fp.getFormation());
        }
        return m;
    }

    private static <T> Map<Integer, T> parId(List<T> liste, Function<T, Integer> id) {
        return liste.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static String vide(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
