package afg.process.afgprocess.service.utilisateur;

import afg.process.afgprocess.dto.filtre.DemandeFiltre;
import afg.process.afgprocess.repository.specification.DemandeSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import afg.process.afgprocess.model.utilisateur.*;
import afg.process.afgprocess.repository.utilisateur.DemandeUtilisateurRepository;
import afg.process.afgprocess.repository.utilisateur.UtilisateurRepository;
import afg.process.afgprocess.service.exception.MetierException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Circuit maker-checker des habilitations : un MAKER saisit une demande de rôles pour un
 * collaborateur du référentiel, un CHECKER différent la valide (les rôles sont alors
 * appliqués) ou la rejette avec un motif. Personne ne traite une demande qui le concerne ou
 * qu'il a saisie lui-même. Les comptes eux-mêmes se gèrent dans l'application RH (afg-rh).
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class DemandeUtilisateurService {

    private final DemandeUtilisateurRepository demandeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurService utilisateurService;

    public DemandeUtilisateurService(DemandeUtilisateurRepository demandeRepository,
                                     UtilisateurRepository utilisateurRepository,
                                     UtilisateurService utilisateurService) {
        this.demandeRepository = demandeRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.utilisateurService = utilisateurService;
    }

    public List<DemandeUtilisateur> enAttente() {
        return demandeRepository.findByStatut(StatutDemande.EN_ATTENTE);
    }

    /** Historique des demandes traitées, filtré et paginé. */
    public Page<DemandeUtilisateur> historique(DemandeFiltre filtre, Pageable pageable) {
        return demandeRepository.findAll(DemandeSpecifications.historique(filtre), pageable);
    }

    public long nbEnAttente() {
        return demandeRepository.countByStatut(StatutDemande.EN_ATTENTE);
    }

    public DemandeUtilisateur get(Integer id) {
        return demandeRepository.findById(id).orElseThrow(() -> new MetierException("Demande introuvable."));
    }

    /** Id des utilisateurs ayant une demande de modification en attente. */
    public Set<Integer> utilisateursAvecDemandeEnAttente() {
        Set<Integer> ids = new HashSet<>();
        for (DemandeUtilisateur d : enAttente()) {
            if (d.getUtilisateur() != null) ids.add(d.getUtilisateur().getId());
        }
        return ids;
    }

    // ── Maker ────────────────────────────────────────────────────────────────

    /**
     * Saisie d'une demande de rôles par un MAKER, pour un collaborateur du référentiel.
     * Les comptes eux-mêmes (création, identité, direction, désactivation) se gèrent dans
     * l'application RH (afg-rh) : la demande ne porte que sur les rôles de cette appli. L'identité du
     * collaborateur y est recopiée pour l'historique.
     */
    @Transactional
    public DemandeUtilisateur soumettre(Utilisateur maker, Integer idUtilisateur, Collection<String> roles) {
        if (idUtilisateur == null) {
            throw new MetierException("Choisissez le collaborateur concerné.");
        }
        Set<String> codesRoles = verifierRoles(roles);
        Utilisateur cible = utilisateurService.get(idUtilisateur);
        if (cible.getId() == maker.getId()) {
            throw new MetierException("Vous ne pouvez pas saisir de demande sur votre propre compte.");
        }
        if (!cible.isActif()) {
            throw new MetierException("Ce compte est désactivé dans le référentiel (application RH, afg-rh) : "
                    + "il faut d'abord le réactiver là-bas.");
        }
        if (cible.getMail() == null || cible.getMail().isBlank()) {
            throw new MetierException("Ce collaborateur n'a pas d'adresse mail dans le référentiel : "
                    + "il ne pourrait pas se connecter. Complétez sa fiche dans l'application RH (afg-rh).");
        }
        if (demandeRepository.existsByStatutAndUtilisateurId(StatutDemande.EN_ATTENTE, cible.getId())) {
            throw new MetierException("Une demande est déjà en attente de validation pour ce compte.");
        }
        if (cible.getCodesRoles().equals(codesRoles)) {
            throw new MetierException("Aucune modification par rapport aux rôles actuels.");
        }

        DemandeUtilisateur d = new DemandeUtilisateur();
        d.setType(cible.getRoles().isEmpty() ? TypeDemande.CREATION : TypeDemande.MODIFICATION);
        d.setUtilisateur(cible);
        d.setMail(cible.getMail().trim().toLowerCase());
        d.setNom(cible.getNom());
        d.setPrenom(cible.getPrenom());
        d.setDirection(cible.getDirection());
        d.setActif(cible.isActif());
        d.setRoles(codesRoles);
        d.setMaker(utilisateurRepository.getReferenceById(maker.getId()));
        d.setDateDemande(LocalDateTime.now());
        d.setStatut(StatutDemande.EN_ATTENTE);
        DemandeUtilisateur enregistree = demandeRepository.save(d);
        log.info("Demande de rôles n°{} ({} pour {} : {}) saisie par {}", enregistree.getId(), d.getType(),
                d.getMail(), codesRoles, maker.getMail());
        return enregistree;
    }

    /** Le maker retire sa propre demande tant qu'elle n'est pas traitée. */
    @Transactional
    public void annuler(Integer idDemande, Utilisateur maker) {
        DemandeUtilisateur d = demandeEnAttente(idDemande);
        if (d.getMaker().getId() != maker.getId()) {
            throw new MetierException("Seul l'auteur de la demande peut l'annuler.");
        }
        cloturer(d, StatutDemande.ANNULEE, null, null);
    }

    // ── Checker ──────────────────────────────────────────────────────────────

    @Transactional
    public Utilisateur valider(Integer idDemande, Utilisateur checker, String commentaire) {
        DemandeUtilisateur d = demandeEnAttente(idDemande);
        verifierQuatreYeux(d, checker);
        if (d.getUtilisateur() == null) {
            // Demande de création de compte saisie avant le référentiel commun : plus applicable
            throw new MetierException("Cette demande crée un compte : les comptes se créent désormais "
                    + "dans l'application RH (afg-rh). Rejetez-la, puis saisissez une demande de rôles.");
        }
        Utilisateur u = utilisateurService.appliquerRoles(d);
        cloturer(d, StatutDemande.VALIDEE, checker, commentaire);
        log.info("Demande utilisateur n°{} validée par {}", d.getId(), checker.getMail());
        return u;
    }

    @Transactional
    public void rejeter(Integer idDemande, Utilisateur checker, String motif) {
        if (motif == null || motif.isBlank()) {
            throw new MetierException("Le motif du rejet est obligatoire.");
        }
        DemandeUtilisateur d = demandeEnAttente(idDemande);
        verifierQuatreYeux(d, checker);
        cloturer(d, StatutDemande.REJETEE, checker, motif);
        log.info("Demande utilisateur n°{} rejetée par {}", d.getId(), checker.getMail());
    }

    /** Raison pour laquelle cet utilisateur ne peut pas traiter la demande, ou null s'il le peut. */
    public String empechementChecker(DemandeUtilisateur d, Utilisateur checker) {
        if (d.getMaker().getId() == checker.getId()) {
            return "Vous avez saisi cette demande : un autre CHECKER doit la valider.";
        }
        boolean concerne = (d.getUtilisateur() != null && d.getUtilisateur().getId() == checker.getId())
                || d.getMail().equalsIgnoreCase(checker.getMail());
        if (concerne) {
            return "Cette demande concerne votre propre compte : un autre CHECKER doit la valider.";
        }
        return null;
    }

    // ── Outils ───────────────────────────────────────────────────────────────

    private void verifierQuatreYeux(DemandeUtilisateur d, Utilisateur checker) {
        String empechement = empechementChecker(d, checker);
        if (empechement != null) {
            throw new MetierException(empechement);
        }
    }

    private DemandeUtilisateur demandeEnAttente(Integer id) {
        DemandeUtilisateur d = get(id);
        if (!d.isEnAttente()) {
            throw new MetierException("Cette demande a déjà été traitée (" + d.getStatut().getLibelle().toLowerCase() + ").");
        }
        return d;
    }

    private void cloturer(DemandeUtilisateur d, StatutDemande statut, Utilisateur checker, String commentaire) {
        d.setStatut(statut);
        d.setChecker(checker == null ? null : utilisateurRepository.getReferenceById(checker.getId()));
        d.setDateTraitement(LocalDateTime.now());
        d.setCommentaire(commentaire == null || commentaire.isBlank() ? null : commentaire.trim());
    }

    private static Set<String> verifierRoles(Collection<String> roles) {
        Set<String> codes = new TreeSet<>();
        if (roles == null) return codes;
        for (String code : roles) {
            try {
                codes.add(RoleApplication.valueOf(code).name());
            } catch (IllegalArgumentException e) {
                throw new MetierException("Rôle inconnu : " + code);
            }
        }
        return codes;
    }
}
