package afg.process.afgprocess.configuration;

import afg.process.afgprocess.model.utilisateur.Role;
import afg.process.afgprocess.model.utilisateur.Utilisateur;
import afg.process.afgprocess.service.utilisateur.UtilisateurService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Accès sur habilitation : un compte sans rôle ne se connecte pas, USER suffit. */
class MyAuthenticationProviderTest {

    private static final String COMPTE = "testeur@afgbank.mg";

    private final ActiveDirectory annuaire = mock(ActiveDirectory.class);
    private final UtilisateurService utilisateurService = mock(UtilisateurService.class);
    private final MyAuthenticationProvider provider = new MyAuthenticationProvider(annuaire, utilisateurService);
    private final Utilisateur utilisateur = new Utilisateur();

    @BeforeEach
    void setUp() throws Exception {
        when(annuaire.authentify(COMPTE, "mdp")).thenReturn(true);
        when(utilisateurService.getUtilisateurByMail(COMPTE)).thenReturn(utilisateur);
    }

    private Authentication connecter() {
        return provider.authenticate(new UsernamePasswordAuthenticationToken(COMPTE, "mdp"));
    }

    @Test
    void unCompteSansRoleEstRefuse() {
        var refus = assertThrows(DisabledException.class, this::connecter);
        assertTrue(refus.getMessage().contains("USER"));
    }

    @Test
    void leRoleUserSuffitPourSeConnecter() {
        utilisateur.getRoles().add(new Role("USER"));
        assertEquals(List.of("ROLE_USER"), connecter().getAuthorities().stream().map(Object::toString).toList());
    }

    @Test
    void unCompteInactifResteRefuseMemeHabilite() {
        utilisateur.getRoles().add(new Role("USER"));
        ReflectionTestUtils.setField(utilisateur, "actif", false);
        assertThrows(DisabledException.class, this::connecter);
    }
}
