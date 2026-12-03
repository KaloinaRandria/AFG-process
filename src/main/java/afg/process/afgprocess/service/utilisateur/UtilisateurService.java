package afg.process.afgprocess.service.utilisateur;

import afg.process.afgprocess.dto.filtre.UtilisateurFiltre;
import afg.process.afgprocess.repository.specification.UtilisateurSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import afg.process.afgprocess.model.utilisateur.DemandeUtilisateur;
import afg.process.afgprocess.model.utilisateur.Role;
import afg.process.afgprocess.model.utilisateur.Utilisateur;
import afg.process.afgprocess.repository.utilisateur.RoleRepository;
import afg.process.afgprocess.repository.utilisateur.UtilisateurRepository;
import afg.process.afgprocess.service.exception.MetierException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;

    public UtilisateurService(UtilisateurRepository utilisateurRepository, RoleRepository roleRepository) {
        this.utilisateurRepository = utilisateurRepository;
        this.roleRepository = roleRepository;
    }

    public Utilisateur getUtilisateurByMail(String mail) {
        return utilisateurRepository.findByMailIgnoreCase(mail).orElse(null);
    }

    /** Recherche multicritère paginée. */
    public Page<Utilisateur> rechercher(UtilisateurFiltre filtre, Pageable pageable) {
        return utilisateurRepository.findAll(UtilisateurSpecifications.filtre(filtre), pageable);
    }

    public Utilisateur get(Integer id) {
        return utilisateurRepository.findById(id).orElseThrow(() -> new MetierException("Utilisateur introuvable."));
    }

    /**
     * Applique une demande validée : remplace les rôles de cette appli du collaborateur par ceux
     * de la demande. Seule la table process.utilisateur_role est modifiée : l'identité du
     * collaborateur appartient au référentiel (application RH, afg-rh).
     * Appelé uniquement par le circuit de validation (DemandeUtilisateurService).
     */
    @Transactional
    public Utilisateur appliquerRoles(DemandeUtilisateur demande) {
        Utilisateur u = get(demande.getUtilisateur().getId());
        u.getRoles().clear();
        for (String code : demande.getRoles()) {
            u.getRoles().add(roleRepository.findByRole(code).orElseGet(() -> roleRepository.save(new Role(code))));
        }
        return u;
    }
}
