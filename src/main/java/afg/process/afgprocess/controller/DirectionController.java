package afg.process.afgprocess.controller;

import afg.process.afgprocess.service.procedure.DirectionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Consultation des directions (administrateurs). Elles viennent du référentiel commun et se gèrent
 * dans l'application RH (afg-rh) : cette page est en lecture seule.
 */
@Controller
@RequestMapping("/direction")
@PreAuthorize("hasRole('ADMIN')")
public class DirectionController {

    private final DirectionService directionService;

    public DirectionController(DirectionService directionService) {
        this.directionService = directionService;
    }

    @GetMapping("/list")
    public String list(Model model) {
        model.addAttribute("directions", directionService.toutes());
        model.addAttribute("nbProcedures", directionService.nbProceduresParDirection());
        return "direction/direction-saisie-liste";
    }
}
