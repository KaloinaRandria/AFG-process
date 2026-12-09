package afg.process.afgprocess.repository.formation;

import afg.process.afgprocess.model.formation.Formation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FormationRepository extends JpaRepository<Formation, Integer>, JpaSpecificationExecutor<Formation> {
}
