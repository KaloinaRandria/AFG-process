package afg.process.afgprocess.controller;

import afg.process.afgprocess.controller.support.ListeTri;
import afg.process.afgprocess.dto.FormationForm;
import afg.process.afgprocess.dto.filtre.FormationFiltre;
import afg.process.afgprocess.model.formation.Formation;
import afg.process.afgprocess.model.formation.ModaliteFormation;
import afg.process.afgprocess.model.formation.StatutFormation;
import afg.process.afgprocess.model.utilisateur.Utilisateur;
import afg.process.afgprocess.service.exception.MetierException;
import afg.process.afgprocess.service.formation.BlocageQuizService;
import afg.process.afgprocess.service.formation.FormationService;
import afg.process.afgprocess.service.procedure.DirectionService;
import afg.process.afgprocess.service.procedure.ProcedureService;
import afg.process.afgprocess.service.stockage.StockageService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Suivi des formations (présentiel ou Teams) : planification par l'administrateur (responsable),
 * puis saisie de la présence qui débloque le quiz des présents.
 */
@Controller
@RequestMapping("/formation")
public class FormationController {

    private final FormationService formationService;
    private final BlocageQuizService blocageQuizService;
    private final ProcedureService procedureService;
    private final DirectionService directionService;
    private final StockageService stockageService;

    public FormationController(FormationService formationService, BlocageQuizService blocageQuizService,
                               ProcedureService procedureService, DirectionService directionService,
                               StockageService stockageService) {
        this.formationService = formationService;
        this.blocageQuizService = blocageQuizService;
        this.procedureService = procedureService;
        this.directionService = directionService;
        this.stockageService = stockageService;
    }

    private static final ListeTri TRI = ListeTri.par(Sort.by(Sort.Direction.DESC, "dateDebut"),
            "dateDebut", "intitule", "procedure.reference", "formateur", "statut");

    // ── Listes ───────────────────────────────────────────────────────────────

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/list")
    public String list(@ModelAttribute("filtre") FormationFiltre filtre, @PageableDefault(size = 20) Pageable pageable,
                       Model model) {
        model.addAttribute("page", formationService.rechercher(filtre, TRI.appliquer(pageable)));
        model.addAttribute("procedures", procedureService.toutes());
        model.addAttribute("directions", directionService.toutes());
        model.addAttribute("statuts", StatutFormation.values());
        model.addAttribute("modalites", ModaliteFormation.values());
        return "formation/formation-liste";
    }

    /** Collaborateurs bloqués au quiz d'une procédure, à convoquer à une formation. */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/a-former")
    public String aFormer(@RequestParam(required = false) Integer procedure,
                          @RequestParam(required = false) Integer direction, Model model) {
        model.addAttribute("lignes", formationService.aFormer(procedure, direction));
        model.addAttribute("procedures", procedureService.toutes());
        model.addAttribute("directions", directionService.toutes());
        model.addAttribute("procedureChoisie", procedure);
        model.addAttribute("directionChoisie", direction);
        model.addAttribute("echecsAvantFormation", blocageQuizService.getEchecsAvantFormation());
        return "formation/a-former-liste";
    }

    /** Formations auxquelles le collaborateur connecté est convoqué. */
    @GetMapping("/mes-formations")
    public String mesFormations(@AuthenticationPrincipal Utilisateur moi, Model model) {
        model.addAttribute("convocations", formationService.mesFormations(moi));
        return "formation/mes-formations-liste";
    }

    // ── Fiche ────────────────────────────────────────────────────────────────

    @GetMapping("/{id:\\d+}")
    public String voir(@PathVariable Integer id, @AuthenticationPrincipal Utilisateur moi, Model model) {
        Formation f = formationService.getPourUtilisateur(id, moi);
        model.addAttribute("formation", f);
        model.addAttribute("maParticipation", f.getParticipants().stream()
                .filter(p -> p.getUtilisateur().getId() == moi.getId()).findFirst().orElse(null));
        return "formation/formation-fiche";
    }

    /** Fiche de présence jointe à la clôture : affichée dans le navigateur, ou téléchargée avec ?telecharger. */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id:\\d+}/fiche-presence")
    public ResponseEntity<Resource> fichePresence(@PathVariable Integer id,
                                                  @RequestParam(required = false) String telecharger) {
        Formation f = formationService.get(id);
        if (f.getFichePresenceStockee() == null) {
            throw new MetierException("Aucune fiche de présence pour cette formation.");
        }
        String nom = f.getFichePresenceNom() == null ? "fiche-presence" : f.getFichePresenceNom();
        ContentDisposition disposition = (telecharger != null ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(nom, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(f.getFichePresenceStockee()).orElse(MediaType.APPLICATION_OCTET_STREAM))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(stockageService.chargerFichePresence(f.getFichePresenceStockee()));
    }

    // ── Saisie ───────────────────────────────────────────────────────────────

    /**
     * Nouvelle formation ; avec ?procedure=, les collaborateurs bloqués sur cette procédure
     * sont proposés et cochés d'office.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/add")
    public String add(@RequestParam(required = false) Integer procedure, Model model) {
        FormationForm form = new FormationForm();
        if (procedure != null) {
            var p = procedureService.get(procedure);
            form.setIdProcedure(p.getId());
            form.setIntitule("Formation " + p.getReference() + " – " + p.getTitre());
            form.setDateDebut(LocalDate.now().plusDays(1).atTime(LocalTime.of(9, 0)));
            form.setDateFin(LocalDate.now().plusDays(1).atTime(LocalTime.of(11, 0)));
            formationService.candidats(procedure, null, List.of()).stream()
                    .filter(c -> c.bloque() && c.autreFormation() == null)
                    .forEach(c -> form.getParticipants().add(c.utilisateur().getId()));
        }
        return formulaire(form, model);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id:\\d+}/edit")
    public String edit(@PathVariable Integer id, Model model) {
        Formation f = formationService.get(id);
        if (!f.isPlanifiee()) {
            throw new MetierException("Cette formation est " + f.getStatut().getLibelle().toLowerCase()
                    + " : elle ne peut plus être modifiée.");
        }
        return formulaire(FormationForm.depuis(f), model);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("form") FormationForm form, BindingResult erreurs,
                       @AuthenticationPrincipal Utilisateur moi, Model model, RedirectAttributes ra) {
        if (erreurs.hasErrors()) {
            model.addAttribute("ko", HtmlUtils.htmlEscape(erreurs.getAllErrors().getFirst().getDefaultMessage()));
            return formulaire(form, model);
        }
        try {
            boolean creation = form.getId() == null;
            Formation f = formationService.enregistrer(form, moi);
            ra.addFlashAttribute("ok", "Formation <b>" + HtmlUtils.htmlEscape(f.getIntitule()) + "</b> "
                    + (creation ? "planifiée" : "modifiée") + " (" + f.getParticipants().size() + " participant(s)).");
            return "redirect:/formation/" + f.getId();
        } catch (MetierException e) {
            model.addAttribute("ko", HtmlUtils.htmlEscape(e.getMessage()));
            return formulaire(form, model);
        }
    }

    private String formulaire(FormationForm form, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("procedures", procedureService.toutes());
        model.addAttribute("modalites", ModaliteFormation.values());
        model.addAttribute("candidats", formationService.candidats(form.getIdProcedure(), form.getId(),
                form.getParticipants() == null ? List.of() : form.getParticipants()));
        model.addAttribute("echecsAvantFormation", blocageQuizService.getEchecsAvantFormation());
        return "formation/formation-saisie";
    }

    // ── Clôture et annulation ────────────────────────────────────────────────

    /** Saisie de la présence : fiche de présence signée et présents cochés. */
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id:\\d+}/cloturer")
    public String cloturer(@PathVariable Integer id,
                           @RequestParam(value = "presents", required = false) List<Integer> presents,
                           @RequestParam(value = "fichePresence", required = false) MultipartFile fichePresence,
                           @AuthenticationPrincipal Utilisateur moi, RedirectAttributes ra) {
        try {
            Formation f = formationService.cloturer(id, presents, fichePresence, moi);
            ra.addFlashAttribute("ok", "Présence enregistrée : <b>" + f.getNbPresents() + "</b> présent(s) sur "
                    + f.getParticipants().size() + ". Les présents peuvent de nouveau passer le quiz.");
        } catch (MetierException e) {
            ra.addFlashAttribute("ko", HtmlUtils.htmlEscape(e.getMessage()));
        }
        return "redirect:/formation/" + id;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id:\\d+}/annuler")
    public String annuler(@PathVariable Integer id, @RequestParam(required = false) String motif,
                          RedirectAttributes ra) {
        try {
            formationService.annuler(id, motif);
            ra.addFlashAttribute("ok", "Formation annulée.");
        } catch (MetierException e) {
            ra.addFlashAttribute("ko", HtmlUtils.htmlEscape(e.getMessage()));
        }
        return "redirect:/formation/" + id;
    }
}
