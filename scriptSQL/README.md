# Scripts SQL

AFG-process n'a plus de base à elle : ses tables sont dans le schéma `process` de la **base
commune** (`ACHAT_APPROV_xxx`), avec `referentiel` (utilisateurs, directions, en lecture seule) et
les schémas d'achat et d'afg-rh.

| Où | Contenu |
|---|---|
| `AFG-approv-achat/scriptSQL/PROD/` | **Schéma** de la base commune, y compris `process` (07 : tables et login `process_<env>_app`). Toute évolution d'une table de process y a son script numéroté |
| `scriptSQL/PROD/` (ici) | **Données** d'initialisation de process, PROD seulement, après la série d'achat |
| `afg-rh/scriptSQL/DEV/` | Base de développement `ACHAT_APPROV_DEV` et validation du schéma |

## `PROD/` — initialisation en production

Process n'a jamais tourné en PROD : aucune donnée à reprendre, seulement les premières
habilitations. En PREPROD et en dev, elles viennent de la reprise de `PROCESS_PREPROD`
(26/11/2026) : ne pas exécuter ces scripts.

| N° | Script | Effet | PROD |
|---|---|---|---|
| 01 | `01_init_utilisateur_admin.sql` | Rôle ADMIN pour un premier compte (**remplacer le mail**) | **non** |
| 02 | `02_init_roles_it.sql` | Rôles IT / MAKER / CHECKER, premier MAKER et premier CHECKER (**deux personnes différentes**, remplacer les mails) | **non** |

Par `postgres`, sur `ACHAT_APPROV_PROD`, après `AFG-approv-achat/scriptSQL/PROD/15` (les comptes
doivent exister dans le référentiel, donc dans afg-rh). Le contrôle en fin de script doit lister
les comptes : aucune ligne = mail absent du référentiel.
