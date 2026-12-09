package afg.process.afgprocess.controller;

import afg.process.afgprocess.model.evaluation.Evaluation;
import afg.process.afgprocess.model.procedure.Procedure;
import afg.process.afgprocess.model.utilisateur.Utilisateur;
import afg.process.afgprocess.service.evaluation.EvaluationService;
import afg.process.afgprocess.service.evaluation.TableauDeBordService;
import afg.process.afgprocess.service.formation.BlocageQuizService;
import afg.process.afgprocess.service.procedure.ProcedureService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.WebAttributes;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class LoginController {

    private final ProcedureService procedureService;
    private final EvaluationService evaluationService;
    private final BlocageQuizService blocageQuizService;
    private final TableauDeBordService tableauDeBordService;

    public LoginController(ProcedureService procedureService, EvaluationService evaluationService,
                           BlocageQuizService blocageQuizService, TableauDeBordService tableauDeBordService) {
        this.procedureService = procedureService;
        this.evaluationService = evaluationService;
        this.blocageQuizService = blocageQuizService;
        this.tableauDeBordService = tableauDeBordService;
    }

    @GetMapping("/login")
    public String login(HttpServletRequest request, Model model) {
        if (request.getParameter("logout") != null) {
            model.addAttribute("infoMessage", "Vous êtes déconnecté.");
        } else if (request.getParameter("expired") != null) {
            model.addAttribute("infoMessage",
                    "Votre session a été fermée : votre compte s'est connecté depuis un autre navigateur ou un autre poste.");
        }
        return "login";
    }

    @GetMapping("/login-error")
    public String loginError(HttpServletRequest request, Model model) {
        String message = "Email ou mot de passe incorrect";
        HttpSession session = request.getSession(false);
        if (session != null
                && session.getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION) instanceof AuthenticationException ex) {
            message = ex.getMessage();
        }
        model.addAttribute("errorMessage", message);
        return "login";
    }

    /** Accueil : situation du collaborateur sur les procédures actives (et tableau de bord pour les administrateurs). */
    @GetMapping("/")
    public String index(@AuthenticationPrincipal Utilisateur moi, Model model) {
        List<Procedure> actives = procedureService.actives();
        Map<Integer, Evaluation> derniers = evaluationService.derniersResultats(moi);
        List<Evaluation> aRevoir = actives.stream()
                .map(p -> derniers.get(p.getId()))
                .filter(e -> e != null && e.isFormationRequise())
                .toList();
        long acquises = actives.stream()
                .map(p -> derniers.get(p.getId()))
                .filter(e -> e != null && !e.isFormationRequise())
                .count();
        model.addAttribute("nbProcedures", actives.size());
        model.addAttribute("nbAcquises", acquises);
        model.addAttribute("aRevoir", aRevoir);
        model.addAttribute("bloquees", blocageQuizService.proceduresBloquees(moi.getId()));
        model.addAttribute("nbNonEvaluees", actives.size() - acquises - aRevoir.size());
        // Administrateurs : tableau de bord de tous les collaborateurs
        if (moi.isAdmin()) {
            model.addAttribute("tdb", tableauDeBordService.calculer());
        }
        return "index";
    }

    /** Toutes méthodes : un refus d'accès sur un POST est aussi renvoyé (forward) vers cette page. */
    @RequestMapping("/error/403")
    public String accessDenied() {
        return "error/403";
    }
}
