package afg.process.afgprocess.model.formation;

import afg.process.afgprocess.model.procedure.Procedure;
import afg.process.afgprocess.model.utilisateur.Utilisateur;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Formation sur une procédure, suivie dans l'appli (elle se déroule en salle ou sur Teams).
 * Le responsable la planifie avec ses participants, puis, une fois la formation passée,
 * joint la fiche de présence et coche les présents : ceux-ci peuvent de nouveau passer le quiz.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "formation")
public class Formation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_formation")
    private Integer id;

    /** Procédure sur laquelle porte la formation. */
    @ManyToOne(optional = false)
    @JoinColumn(name = "id_procedure", nullable = false)
    private Procedure procedure;

    @Column(nullable = false)
    private String intitule;

    @Column(length = 2000)
    private String description;

    /** Personne qui anime la formation (texte libre : interne ou externe). */
    @Column(nullable = false)
    private String formateur;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModaliteFormation modalite;

    /** Salle (présentiel) ou lien de la réunion Teams. */
    @Column(length = 500)
    private String lieu;

    @Column(name = "date_debut", nullable = false)
    private LocalDateTime dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDateTime dateFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutFormation statut = StatutFormation.PLANIFIEE;

    /** Administrateur qui a créé la formation. */
    @ManyToOne(optional = false)
    @JoinColumn(name = "id_responsable", nullable = false)
    private Utilisateur responsable;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;

    /** Saisie de la présence (formation terminée). */
    @Column(name = "date_cloture")
    private LocalDateTime dateCloture;

    @ManyToOne
    @JoinColumn(name = "id_cloture_par")
    private Utilisateur cloturePar;

    /** Chemin relatif de la fiche de présence sur le disque du serveur. */
    @Column(name = "fiche_presence_stockee")
    private String fichePresenceStockee;

    /** Nom d'origine de la fiche de présence. */
    @Column(name = "fiche_presence_nom")
    private String fichePresenceNom;

    @Column(name = "motif_annulation", length = 1000)
    private String motifAnnulation;

    @OneToMany(mappedBy = "formation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FormationParticipant> participants = new ArrayList<>();

    public boolean isPlanifiee() {
        return statut == StatutFormation.PLANIFIEE;
    }

    public boolean isTerminee() {
        return statut == StatutFormation.TERMINEE;
    }

    /** La formation a commencé : la présence peut être saisie. */
    public boolean isCommencee() {
        return dateDebut != null && !dateDebut.isAfter(LocalDateTime.now());
    }

    public boolean isLienTeams() {
        return modalite == ModaliteFormation.TEAMS && lieu != null && lieu.matches("(?i)^https://\\S+$");
    }

    public long getNbPresents() {
        return participants.stream().filter(FormationParticipant::isPresent).count();
    }
}
