package afg.process.afgprocess.service.procedure;

import afg.process.afgprocess.model.procedure.Direction;
import afg.process.afgprocess.repository.procedure.DirectionRepository;
import afg.process.afgprocess.repository.procedure.ProcedureRepository;
import afg.process.afgprocess.service.exception.MetierException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Directions, lues dans le référentiel commun (lecture seule). Elles se créent, se renomment et se
 * désactivent dans l'application RH (afg-rh).
 *
 * <p>Le dossier des PDF d'une direction porte son code : si une direction est renommée dans l'application
 * RH (afg-rh), les PDF déjà enregistrés restent lisibles (chaque procédure garde le chemin complet de son
 * fichier) ; les nouveaux PDF iront dans un dossier au nouveau code.
 */
@Service
@Transactional(readOnly = true)
public class DirectionService {

    private final DirectionRepository directionRepository;
    private final ProcedureRepository procedureRepository;

    public DirectionService(DirectionRepository directionRepository, ProcedureRepository procedureRepository) {
        this.directionRepository = directionRepository;
        this.procedureRepository = procedureRepository;
    }

    public List<Direction> toutes() {
        return directionRepository.findAllByOrderByCodeAsc();
    }

    public List<Direction> actives() {
        return directionRepository.findByActifTrueOrderByCodeAsc();
    }

    public Direction get(Integer id) {
        return directionRepository.findById(id).orElseThrow(() -> new MetierException("Direction introuvable."));
    }

    public Map<Integer, Long> nbProceduresParDirection() {
        return toutes().stream().collect(Collectors.toMap(Direction::getId,
                d -> procedureRepository.countByDirectionId(d.getId())));
    }
}
