-- 01 — Initialisation (PROD) : rôle ADMIN de l'appli process pour un premier collaborateur.
-- À exécuter (en tant que postgres) sur la base commune ACHAT_APPROV_PROD,
-- après la série AFG-approv-achat/scriptSQL/PROD (07 : schéma process ; 15 : reprise du référentiel).
-- Inutile en PREPROD et en dev (rôles repris de PROCESS_PREPROD le 26/11/2026).
--
-- Le collaborateur doit déjà exister dans le référentiel : les comptes se créent dans afg-rh.
-- Remplacer l'adresse ci-dessous avant exécution.

INSERT INTO process.role (role)
VALUES ('ADMIN')
ON CONFLICT (role) DO NOTHING;

INSERT INTO process.utilisateur_role (id_utilisateur, id_role)
SELECT u.id_utilisateur, r.id_role
FROM referentiel.utilisateur u, process.role r
WHERE lower(u.mail) = lower('kaloina.randriambololona@afgbank.mg')
  AND r.role = 'ADMIN'
ON CONFLICT DO NOTHING;

-- Contrôle : doit afficher le collaborateur (aucune ligne = adresse absente du référentiel)
SELECT u.mail, r.role
FROM process.utilisateur_role ur
JOIN process.role r ON r.id_role = ur.id_role
JOIN referentiel.utilisateur u ON u.id_utilisateur = ur.id_utilisateur
WHERE r.role = 'ADMIN';
