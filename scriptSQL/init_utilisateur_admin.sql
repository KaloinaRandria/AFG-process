-- Initialisation : rôle ADMIN de l'appli process pour un premier collaborateur.
-- À exécuter (en tant que postgres) sur la base commune (ACHAT_APPROV_PREPROD, ACHAT_APPROV_PROD…),
-- après 07_schema_process.sql (AFG-approv-achat/scriptSQL/PROD).
--
-- Le collaborateur doit déjà exister dans le référentiel : les comptes se créent dans l'appli achat.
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
