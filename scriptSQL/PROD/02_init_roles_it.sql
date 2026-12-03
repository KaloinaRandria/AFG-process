-- 02 — Initialisation (PROD) : habilitations de l'appli process (circuit maker-checker).
--
--   IT      : consulte les utilisateurs et les demandes
--   MAKER   : saisit les demandes de rôles
--   CHECKER : valide ou rejette les demandes saisies par une AUTRE personne
--
-- Les rôles sont créés automatiquement au démarrage de l'application (RolesInitializer) ;
-- les INSERT de rôles ci-dessous ne servent que si le script est passé avant.
--
-- Amorçage : comme personne ne peut valider sa propre demande, il faut au départ un MAKER et un
-- CHECKER qui soient deux personnes différentes. Ces deux premières habilitations sont données ici ;
-- toutes les suivantes passent par l'application.
--
-- À exécuter (en tant que postgres) sur la base commune, après 01_init_utilisateur_admin.sql.
-- Les collaborateurs doivent déjà exister dans le référentiel (comptes créés dans afg-rh).
-- Remplacer les adresses ci-dessous avant exécution.

INSERT INTO process.role (role) VALUES ('IT')      ON CONFLICT (role) DO NOTHING;
INSERT INTO process.role (role) VALUES ('MAKER')   ON CONFLICT (role) DO NOTHING;
INSERT INTO process.role (role) VALUES ('CHECKER') ON CONFLICT (role) DO NOTHING;

-- ── Premier MAKER ────────────────────────────────────────────────────────────
INSERT INTO process.utilisateur_role (id_utilisateur, id_role)
SELECT u.id_utilisateur, r.id_role
FROM referentiel.utilisateur u, process.role r
WHERE lower(u.mail) = lower('maker.it@afgbank.mg')
  AND r.role IN ('IT', 'MAKER')
ON CONFLICT DO NOTHING;

-- ── Premier CHECKER (une autre personne) ─────────────────────────────────────
INSERT INTO process.utilisateur_role (id_utilisateur, id_role)
SELECT u.id_utilisateur, r.id_role
FROM referentiel.utilisateur u, process.role r
WHERE lower(u.mail) = lower('checker.it@afgbank.mg')
  AND r.role IN ('IT', 'CHECKER')
ON CONFLICT DO NOTHING;

-- Contrôle : habilitations IT / MAKER / CHECKER (aucune ligne = adresses absentes du référentiel)
SELECT r.role, u.mail
FROM process.utilisateur_role ur
JOIN process.role r ON r.id_role = ur.id_role
JOIN referentiel.utilisateur u ON u.id_utilisateur = ur.id_utilisateur
WHERE r.role IN ('IT', 'MAKER', 'CHECKER')
ORDER BY 1, 2;
