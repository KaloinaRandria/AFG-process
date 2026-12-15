# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Projet

AFG-process (AFG Bank Madagascar) : formation du personnel aux procédures de la banque. Chaque direction possède des procédures (un PDF chacune) ; le collaborateur lit le PDF puis passe un quiz de `app.quiz.nb-questions` (10) questions tirées au hasard dans la banque de questions de la procédure. La note (nombre de bonnes réponses) comparée au seuil de la procédure donne « Acquis » ou « Formation requise ».

Stack : Spring Boot 4.2 (Java 21), Spring MVC + Thymeleaf (rendu serveur, pas de front séparé), Spring Data JPA / PostgreSQL, Spring Security + Active Directory (LDAP), Lombok, WebJars (Bootstrap 5, jQuery, Font Awesome). Packaging `war` (déployé sur Tomcat, contexte `/AFG-process`). Code, commentaires, messages et commits sont en français.

## Commandes

```powershell
.\mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"     # lancer en local (profil dev)
.\mvnw package                                              # construire le war
.\mvnw test                                                 # tests (contextLoads nécessite la base)
.\mvnw test "-Dtest=NomDeLaClasse#methode"                  # un seul test
.\mvnw test "-Dtest=SchemaValidationTest" "-Dschema.validation=true"   # vérifier le schéma réel vs entités
```

`.claude/launch.json` définit `afg-process-dev` (profil dev, port 8083, JDK 21) pour la prévisualisation. URL locale : `http://localhost:<port>/AFG-process`.

## Configuration

- `application.properties` contient les valeurs de **production** ; le profil `dev` (`application-dev.properties`) les remplace : base de développement `ACHAT_APPROV_DEV` avec le login `process_dev_app` (mot de passe : clé `dev.datasource.password` dans `application-secret.properties` ; ne jamais développer sur `ACHAT_APPROV_PREPROD`, réservée à la recette ; base recréée par `afg-rh/scriptSQL/DEV/creer_base_dev.ps1`), mails seulement tracés dans les logs (`app.mail.enabled=false`), connexion de test sans AD (`app.auth.test-login.*`) pour une liste de comptes qui doivent exister en base.
- Profil `local` (`application-local.properties`), utilisable seul, pour travailler hors réseau AFG : base commune locale `ACHAT_APPROV_LOCAL` sur `localhost` (copie de `ACHAT_APPROV_DEV` restaurée par `AFG-approv-achat/.claude/restaurer-base-locale.sh`), utilisateur `postgres` (mot de passe : clé `local.datasource.password`), mails tracés dans les logs, connexion de test sans AD (mêmes comptes que `dev`). Sous macOS : `.claude/run-local.sh` (port 8083, entrée `afg-process-local-mac` de `.claude/launch.json`).
- Secrets (mot de passe BD, compte de service AD, mot de passe des comptes de test) dans `application-secret.properties`, non suivi par Git ; modèle : `application-secret.properties.example`.
- `spring.jpa.hibernate.ddl-auto=validate` : Hibernate ne modifie jamais la base. Toute évolution de schéma (tables `process.*`) passe par un script numéroté dans `AFG-approv-achat/scriptSQL/PROD/` (seul historique de la base commune, joué par Flyway pour les trois applis : `AFG-approv-achat/scriptSQL/FLYWAY.md` ; pas de Flyway dans cette appli), exécuté sur `ACHAT_APPROV_DEV`, puis PREPROD, puis PROD, avant le déploiement. Après une modification d'entité, écrire le script et lancer `SchemaValidationTest`. Ici, `scriptSQL/PROD/` ne contient que les données d'initialisation de PROD (premiers ADMIN, MAKER, CHECKER) ; voir `scriptSQL/README.md`.
- Le login BD applicatif (`process_<env>_app`) est créé par `AFG-approv-achat/scriptSQL/PROD/07_schema_process.sql` : écriture sur `process`, lecture seule sur `referentiel`, aucun droit DDL (même un `DDL_AUTO=update` échouerait).
- `spring.jpa.open-in-view=false` : tout chargement paresseux doit se faire dans un service `@Transactional` (les services sont `@Transactional(readOnly = true)` au niveau classe, écriture méthode par méthode).

## Architecture

### Base partagée avec l'appli achat (AFG-approv-achat)
Une seule base PostgreSQL, deux schémas :
- `process` (schéma par défaut, `hibernate.default_schema`) : tables de cette appli (procédures, questions, évaluations, rôles, demandes…).
- `referentiel` (constante `model.Referentiel.SCHEMA`) : utilisateurs, postes, directions (table `service`), **en lecture seule** ici. Les entités `Utilisateur`, `Direction`, `Poste` n'ont pas de setters et leurs colonnes sont `insertable = false, updatable = false`. Comptes, postes et directions se créent et se modifient dans l'application RH **afg-rh** (seule à écrire dans le référentiel depuis la phase 4 de son plan). Seuls les rôles de cette appli (`process.utilisateur_role`) se modifient ici.
- Référence des plans : `AFG-approv-achat/docs/plan-migration-referentiel.md`, puis `afg-rh/docs/plan-centralisation-referentiel.md`.

### Sécurité
`MyAuthenticationProvider` : mot de passe vérifié par l'AD (`ActiveDirectory`), puis l'utilisateur doit exister et être actif dans `referentiel.utilisateur`, et avoir au moins un rôle dans l'application (`USER` = accès minimal ; sans rôle, la connexion est refusée). Le principal est l'entité `Utilisateur` elle-même (récupérée dans les contrôleurs par `@AuthenticationPrincipal Utilisateur moi`). Les autorités sont `ROLE_` + les codes de `RoleApplication` : `USER`, `ADMIN`, `IT`, `MAKER`, `CHECKER` ; `RolesInitializer` crée au démarrage les rôles manquants. La gestion des utilisateurs suit le principe des quatre yeux (`DemandeUtilisateur` : un MAKER saisit, un CHECKER différent valide). CSRF actif : les formulaires doivent utiliser `th:action`. Une seule session par utilisateur.

### Couches
`controller` → `service` (logique métier, transactions) → `repository` (Spring Data JPA), organisés par domaine (`procedure`, `evaluation`, `utilisateur`). Les DTO de formulaire et de filtres sont dans `dto` / `dto.filtre`.
- Erreur fonctionnelle : lever `MetierException` ; `MetierExceptionHandler` redirige vers l'accueil avec le message en flash `ko` (messages de succès/erreur : attributs flash `ok` / `ko`, affichés par `fragment/load_pop_up.html`).
- `GlobalModelAttribute` (`@ControllerAdvice`) fournit à toutes les pages `currentUri` (menu), `liste`, `resultats`, et le compteur de demandes en attente pour les CHECKER.

### Listes paginées / filtrées côté serveur
Modèle à reproduire pour toute nouvelle liste :
- Filtres : un objet `dto.filtre.*Filtre` lié en `@ModelAttribute("filtre")`, plus `Pageable` (`@PageableDefault`).
- Tri : `ListeTri.par(triParDefaut, propriétés autorisées…).appliquer(pageable)` dans le contrôleur (liste blanche des colonnes triables).
- Requête : `repository.specification.*Specifications` construites avec `Criteres` (critères ignorés quand la valeur est vide ; chemins avec associations `direction.code` en LEFT JOIN).
- Vue : fragment `fragment/liste.html` et liens via la variable `liste` (`ListeHelper` : `${liste.page(n)}`, `${liste.tri('nom')}`, `${liste.memesFiltres('/export')}`…) — Thymeleaf 3.1 interdit les appels de beans `@…` et `param` dans les liens, d'où ce helper exposé en attribut de modèle.

### Fichiers PDF
Les PDF des procédures sont stockés **sur le disque du serveur**, jamais en base : `StockageService`, sous `storage.location/procedures/{code direction}/{nom du fichier}` (en local : `./pieces/`, ignoré par Git). La base ne garde que le chemin relatif. Les PDF s'affichent dans une iframe de l'appli (`frameOptions sameOrigin`).

### Vues
Templates Thymeleaf dans `templates/<domaine>/` ; convention de nommage `*-liste`, `*-fiche` (consultation), `*-saisie` (formulaire). Fragments communs (sidebar, CSS, scripts, pop-up) dans `templates/fragment/`. Styles maison dans `static/css/theme.css` et `datatables.css`.

## Recette
Cahier de recette : `docs/Cahier_de_recette_AFG-process.xlsx`.
