package afg.process.afgprocess.controller;

import afg.process.afgprocess.controller.support.ListeTri;
import afg.process.afgprocess.dto.filtre.DemandeFiltre;
import afg.process.afgprocess.dto.filtre.UtilisateurFiltre;
import afg.process.afgprocess.model.utilisateur.StatutDemande;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import afg.process.afgprocess.model.utilisateur.DemandeUtilisateur;
import afg.process.afgprocess.model.utilisateur.RoleApplication;
import afg.process.afgprocess.model.utilisateur.TypeDemande;
import afg.process.afgprocess.model.utilisateur.Utilisateur;
import afg.process.afgprocess.service.exception.MetierException;
import afg.process.afgprocess.service.procedure.DirectionService;
import afg.process.afgprocess.service.utilisateur.DemandeUtilisateurService;
import afg.process.afgprocess.service.utilisateur.UtilisateurService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.HtmlUtils;

import java.util.List;

/**
 * Habilitations des collaborateurs par l'IT, en maker-checker :
 * IT (consultation), MAKER (saisie des demandes de rôles), CHECKER (validation / rejet).
 * Les collaborateurs viennent du référentiel commun : ils se créent et se modifient dans l'application
 * RH (afg-rh). Ici, seuls les rôles de cette appli se gèrent ; le mot de passe est celui de l'Active Directory.
 */
@Controller
@RequestMapping("/user")
@PreAuthorize("hasAnyRole('IT', 'MAKER', 'CHECKER')")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;
    private final DemandeUtilisateurService demandeService;
    private final DirectionService directionService;

    public UtilisateurController(UtilisateurService utilisateurService, DemandeUtilisateurService demandeService,
                                 DirectionService directionService) {
        this.utilisateurService = utilisateurService;
        this.demandeService = demandeService;
        this.directionService = directionService;
    }

    // ── Consultation (IT, MAKER, CHECKER) ─────────────────────────────────

    private static final ListeTri TRI_UTILISATEURS = ListeTri.par(Sort.by("nom", "prenom"),
            "nom", "mail", "poste.libelle", "direction.code", "actif");

    private static final ListeTri TRI_DEMANDES = ListeTri.par(Sort.by(Sort.Direction.DESC, "dateTraitement"),
            "id", "mail", "dateTraitement", "statut", "type");

    @GetMapping("/list")
    public String list(@ModelAttribute("filtre") UtilisateurFiltre filtre, @PageableDefault(size = 20) Pageable pageable,
                       Model model) {
        model.addAttribute("page", utilisateurService.rechercher(filtre, TRI_UTILISATEURS.appliquer(pageable)));
        model.addAttribute("enAttente", demandeService.utilisateursAvecDemandeEnAttente());
        model.addAttribute("directions", directionService.toutes());
        model.addAttribute("roles", RoleApplication.values());
        return "utilisateur/utilisateur-liste";
    }

    /** Demandes en attente (toutes) et historique des demandes traitées (filtré, paginé). */
    @GetMapping("/demandes")
    public String demandes(@ModelAttribute("filtre") DemandeFiltre filtre, @PageableDefault(size = 20) Pageable pageable,
                           Model model) {
        model.addAttribute("enAttente", demandeService.enAttente());
        model.addAttribute("page", demandeService.historique(filtre, TRI_DEMANDES.appliquer(pageable)));
        model.addAttribute("types", TypeDemande.values());
        model.addAttribute("statuts", new StatutDemande[]{StatutDemande.VALIDEE, StatutDemande.REJETEE, StatutDemande.ANNULEE});
        return "utilisateur/demande-liste";
    }

    @GetMapping("/demande/{id:\\d+}")
    public String demande(@PathVariable Integer id, @AuthenticationPrincipal Utilisateur moi, Model model) {
        DemandeUtilisateur d = demandeService.get(id);
        model.addAttribute("demande", d);
        // Valeurs actuelles du compte, pour comparer avec la modification proposée
        model.addAttribute("actuel", d.isEnAttente() && d.getUtilisateur() != null
                ? utilisateurService.get(d.getUtilisateur().getId()) : null);
        model.addAttribute("roles", RoleApplication.values());
        model.addAttribute("empechement", demandeService.empechementChecker(d, moi));
        model.addAttribute("moi", moi);
        return "utilisateur/demande-fiche";
    }

    // ── Saisie (MAKER) ────────────────────────────────────────────────────

    /** Ancienne page « Demande de création » : les comptes se créent dans l'application RH (afg-rh). */
    @GetMapping("/add")
    public String add(RedirectAttributes ra) {
        ra.addFlashAttribute("ko", "Les comptes se créent désormais dans l'application RH (afg-rh). Ici, choisissez un "
                + "collaborateur dans la liste pour lui donner des rôles.");
        return "redirect:/user/list";
    }

    @PreAuthorize("hasRole('MAKER')")
    @GetMapping("/{id:\\d+}/edit")
    public String edit(@PathVariable Integer id, Model model) {
        return formulaire(utilisateurService.get(id), model);
    }

    @PreAuthorize("hasRole('MAKER')")
    @PostMapping("/save")
    public String save(@RequestParam Integer id, @RequestParam(required = false) List<String> roles,
                       @AuthenticationPrincipal Utilisateur moi, RedirectAttributes ra) {
        try {
            DemandeUtilisateur d = demandeService.soumettre(moi, id, roles);
            ra.addFlashAttribute("ok", "Demande (" + d.getType().getLibelle().toLowerCase() + ") pour <b>"
                    + HtmlUtils.htmlEscape(d.getMail()) + "</b> enregistrée.<br>Elle doit maintenant être validée par un CHECKER.");
            return "redirect:/user/demande/" + d.getId();
        } catch (MetierException e) {
            ra.addFlashAttribute("ko", HtmlUtils.htmlEscape(e.getMessage()));
            return "redirect:/user/" + id + "/edit";
        }
    }

    @PreAuthorize("hasRole('MAKER')")
    @PostMapping("/demande/{id:\\d+}/annuler")
    public String annuler(@PathVariable Integer id, @AuthenticationPrincipal Utilisateur moi, RedirectAttributes ra) {
        demandeService.annuler(id, moi);
        ra.addFlashAttribute("ok", "Demande annulée.");
        return "redirect:/user/demandes";
    }

    // ── Validation (CHECKER) ─────────────────────────────────────────────────

    @PreAuthorize("hasRole('CHECKER')")
    @PostMapping("/demande/{id:\\d+}/valider")
    public String valider(@PathVariable Integer id, @RequestParam(required = false) String commentaire,
                          @AuthenticationPrincipal Utilisateur moi, RedirectAttributes ra) {
        try {
            Utilisateur u = demandeService.valider(id, moi, commentaire);
            ra.addFlashAttribute("ok", "Demande validée : les rôles de <b>" + HtmlUtils.htmlEscape(u.getMail())
                    + "</b> sont à jour.");
        } catch (MetierException e) {
            ra.addFlashAttribute("ko", HtmlUtils.htmlEscape(e.getMessage()));
        }
        return "redirect:/user/demande/" + id;
    }

    @PreAuthorize("hasRole('CHECKER')")
    @PostMapping("/demande/{id:\\d+}/rejeter")
    public String rejeter(@PathVariable Integer id, @RequestParam(required = false) String motif,
                          @AuthenticationPrincipal Utilisateur moi, RedirectAttributes ra) {
        try {
            demandeService.rejeter(id, moi, motif);
            ra.addFlashAttribute("ok", "Demande rejetée.");
        } catch (MetierException e) {
            ra.addFlashAttribute("ko", HtmlUtils.htmlEscape(e.getMessage()));
        }
        return "redirect:/user/demande/" + id;
    }

    private String formulaire(Utilisateur u, Model model) {
        model.addAttribute("utilisateur", u);
        model.addAttribute("roles", RoleApplication.values());
        return "utilisateur/utilisateur-saisie";
    }
}
