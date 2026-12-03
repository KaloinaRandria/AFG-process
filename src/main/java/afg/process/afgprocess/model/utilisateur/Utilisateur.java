package afg.process.afgprocess.model.utilisateur;

import afg.process.afgprocess.model.Referentiel;
import afg.process.afgprocess.model.procedure.Direction;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Collaborateur, lu dans le référentiel commun (referentiel.utilisateur) : l'identité, la
 * direction et le statut actif sont gérés par l'application RH (afg-rh) et sont ici en lecture seule
 * (aucun setter, colonnes non modifiables). Le mot de passe n'est pas stocké : il est vérifié
 * par l'Active Directory.
 *
 * <p>Seuls les rôles de cette appli (process.utilisateur_role) se modifient ici.
 */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "utilisateur", schema = Referentiel.SCHEMA)
public class Utilisateur {

    @Id
    @Column(name = "id_utilisateur", insertable = false, updatable = false)
    private int id;

    @Column(insertable = false, updatable = false)
    private String nom;

    @Column(insertable = false, updatable = false)
    private String prenom;

    @Column(insertable = false, updatable = false)
    private String mail;

    /** Poste occupé (referentiel.poste), facultatif. */
    @ManyToOne
    @JoinColumn(name = "id_poste", insertable = false, updatable = false)
    private Poste poste;

    /** Direction de rattachement (referentiel.service), facultative. */
    @ManyToOne
    @JoinColumn(name = "id_service", insertable = false, updatable = false)
    private Direction direction;

    /** Rôles de cette appli : table process.utilisateur_role (schéma par défaut). */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "utilisateur_role",
            joinColumns = @JoinColumn(name = "id_utilisateur"),
            inverseJoinColumns = @JoinColumn(name = "id_role")
    )
    private Set<Role> roles = new HashSet<>();

    /** Un collaborateur parti est désactivé dans l'application RH (afg-rh) : il ne peut plus se connecter. */
    @Column(name = "actif", insertable = false, updatable = false)
    private boolean actif = true;

    public boolean hasRole(RoleApplication role) {
        return roles.stream().anyMatch(r -> role.name().equals(r.getRole()));
    }

    public boolean isAdmin() {
        return hasRole(RoleApplication.ADMIN);
    }

    /** Codes des rôles, triés (ex. [ADMIN, IT]). */
    public Set<String> getCodesRoles() {
        return roles.stream().map(Role::getRole).collect(Collectors.toCollection(TreeSet::new));
    }

    public String getNomComplet() {
        return ((prenom != null ? prenom + " " : "") + (nom != null ? nom : "")).trim();
    }
}
