package afg.process.afgprocess.model.formation;

import afg.process.afgprocess.model.utilisateur.Utilisateur;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Collaborateur convoqué à une formation, et sa présence une fois la formation terminée. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "formation_participant",
        uniqueConstraints = @UniqueConstraint(columnNames = {"id_formation", "id_utilisateur"}),
        indexes = @Index(name = "idx_formation_participant_utilisateur", columnList = "id_utilisateur"))
public class FormationParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_formation_participant")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_formation", nullable = false)
    private Formation formation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_utilisateur", nullable = false)
    private Utilisateur utilisateur;

    /** null tant que la présence n'est pas saisie. */
    private Boolean present;

    public FormationParticipant(Formation formation, Utilisateur utilisateur) {
        this.formation = formation;
        this.utilisateur = utilisateur;
    }

    public boolean isPresent() {
        return Boolean.TRUE.equals(present);
    }
}
