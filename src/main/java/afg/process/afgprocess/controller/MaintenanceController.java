package afg.process.afgprocess.controller;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Page de maintenance, visible sans être connecté (voir WebSecurityConfig). */
@Controller
public class MaintenanceController {

    @GetMapping("/maintenance")
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE) // renvoie 503
    public String maintenance() {
        return "error/maintenance";
    }
}
