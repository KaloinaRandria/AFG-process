-- ============================================================================
-- Simulation de passages de quiz sur les 8 procédures achat (DAMG, AMG-14.xx)
-- Données de TEST uniquement : ACHAT_APPROV_LOCAL / ACHAT_APPROV_DEV. Jamais en PREPROD/PROD.
--
-- 40 collaborateurs actifs (les 10 de la DAMG, les comptes de connexion de test, 25 autres
-- tirés au hasard), 128 couples collaborateur × procédure, du 12/10 au 08/12/2026 environ.
-- Mêmes règles que EvaluationService / BlocageQuizService :
--   * 10 questions actives tirées au hasard, 1 point par bonne réponse, seuil = seuil de la procédure ;
--   * on repasse le quiz après un échec, et on s'arrête après 2 échecs de suite (quiz bloqué :
--     le collaborateur doit suivre une formation) ou dès que le quiz est acquis ;
--   * certaines dernières tentatives restent EN_COURS (questions tirées, pas de réponse).
-- Chaque réponse est juste avec la probabilité « niveau » du collaborateur (qui progresse de 0,10
-- après un échec), sinon une mauvaise proposition est choisie, ou rien (3 % des cas).
--
-- Marqueur : date_debut se termine par .777777 (microsecondes). Le script commence par supprimer
-- les évaluations portant ce marqueur : il est rejouable et donne toujours le même résultat (setseed).
-- Pour retirer la simulation : exécuter seulement le bloc « Nettoyage ».
-- Généré par Claude Code (plan tiré avec une graine fixe).
-- ============================================================================
BEGIN;

-- ── Nettoyage d'une simulation précédente ───────────────────────────────────
DELETE FROM process.evaluation_reponse WHERE id_evaluation IN
    (SELECT id_evaluation FROM process.evaluation WHERE to_char(date_debut, 'US') = '777777');
DELETE FROM process.evaluation WHERE to_char(date_debut, 'US') = '777777';

-- ── Plan : collaborateur, procédure, date du premier quiz, niveau, dernière tentative en cours ──
CREATE TEMP TABLE simu_plan (id_utilisateur int, reference varchar, debut timestamp, niveau numeric, en_cours boolean)
    ON COMMIT DROP;
INSERT INTO simu_plan VALUES
    (37, 'AMG-14.07', TIMESTAMP '2026-11-08 12:26:00.777777', 0.72, false),
    (37, 'AMG-14.02', TIMESTAMP '2026-11-21 10:28:00.777777', 0.64, false),
    (37, 'AMG-14.08', TIMESTAMP '2026-11-18 09:57:00.777777', 0.72, false),
    (37, 'AMG-14.06', TIMESTAMP '2026-10-31 08:03:00.777777', 0.63, false),
    (37, 'AMG-14.01', TIMESTAMP '2026-11-13 09:37:00.777777', 0.77, false),
    (72, 'AMG-14.08', TIMESTAMP '2026-11-18 15:17:00.777777', 0.81, false),
    (72, 'AMG-14.07', TIMESTAMP '2026-10-18 11:16:00.777777', 0.97, false),
    (72, 'AMG-14.02', TIMESTAMP '2026-10-14 10:22:00.777777', 0.96, false),
    (72, 'AMG-14.05', TIMESTAMP '2026-11-10 10:19:00.777777', 0.89, false),
    (72, 'AMG-14.01', TIMESTAMP '2026-11-18 11:17:00.777777', 0.92, false),
    (72, 'AMG-14.13', TIMESTAMP '2026-11-23 16:20:00.777777', 0.92, false),
    (72, 'AMG-14.11', TIMESTAMP '2026-10-28 09:40:00.777777', 0.84, false),
    (72, 'AMG-14.06', TIMESTAMP '2026-10-25 15:06:00.777777', 0.83, false),
    (73, 'AMG-14.02', TIMESTAMP '2026-10-13 16:44:00.777777', 0.72, false),
    (73, 'AMG-14.08', TIMESTAMP '2026-11-10 15:33:00.777777', 0.8, false),
    (73, 'AMG-14.06', TIMESTAMP '2026-11-19 14:07:00.777777', 0.62, false),
    (73, 'AMG-14.11', TIMESTAMP '2026-11-22 15:24:00.777777', 0.65, false),
    (73, 'AMG-14.13', TIMESTAMP '2026-11-06 12:52:00.777777', 0.69, false),
    (73, 'AMG-14.01', TIMESTAMP '2026-10-26 09:06:00.777777', 0.7, false),
    (73, 'AMG-14.07', TIMESTAMP '2026-11-13 12:21:00.777777', 0.7, false),
    (81, 'AMG-14.06', TIMESTAMP '2026-10-15 08:43:00.777777', 0.63, false),
    (81, 'AMG-14.08', TIMESTAMP '2026-11-04 12:51:00.777777', 0.62, false),
    (81, 'AMG-14.01', TIMESTAMP '2026-11-04 13:02:00.777777', 0.68, false),
    (81, 'AMG-14.07', TIMESTAMP '2026-11-05 10:14:00.777777', 0.72, false),
    (81, 'AMG-14.13', TIMESTAMP '2026-10-24 15:05:00.777777', 0.53, false),
    (81, 'AMG-14.05', TIMESTAMP '2026-11-04 16:58:00.777777', 0.72, false),
    (81, 'AMG-14.11', TIMESTAMP '2026-11-24 13:56:00.777777', 0.64, false),
    (81, 'AMG-14.02', TIMESTAMP '2026-10-12 09:52:00.777777', 0.71, false),
    (133, 'AMG-14.01', TIMESTAMP '2026-10-15 09:24:00.777777', 0.72, false),
    (133, 'AMG-14.05', TIMESTAMP '2026-11-09 15:56:00.777777', 0.63, false),
    (133, 'AMG-14.06', TIMESTAMP '2026-10-22 14:48:00.777777', 0.74, true),
    (133, 'AMG-14.11', TIMESTAMP '2026-11-26 13:16:00.777777', 0.65, false),
    (133, 'AMG-14.13', TIMESTAMP '2026-10-18 11:22:00.777777', 0.59, false),
    (133, 'AMG-14.02', TIMESTAMP '2026-11-19 15:49:00.777777', 0.76, false),
    (133, 'AMG-14.08', TIMESTAMP '2026-10-30 08:21:00.777777', 0.63, false),
    (133, 'AMG-14.07', TIMESTAMP '2026-11-13 13:32:00.777777', 0.73, false),
    (149, 'AMG-14.07', TIMESTAMP '2026-10-16 16:12:00.777777', 0.72, false),
    (149, 'AMG-14.02', TIMESTAMP '2026-11-05 08:16:00.777777', 0.63, false),
    (149, 'AMG-14.05', TIMESTAMP '2026-11-12 13:28:00.777777', 0.8, false),
    (149, 'AMG-14.11', TIMESTAMP '2026-11-03 10:27:00.777777', 0.8, false),
    (149, 'AMG-14.06', TIMESTAMP '2026-10-25 08:52:00.777777', 0.64, false),
    (149, 'AMG-14.01', TIMESTAMP '2026-11-05 14:11:00.777777', 0.68, false),
    (149, 'AMG-14.08', TIMESTAMP '2026-11-11 16:22:00.777777', 0.84, false),
    (149, 'AMG-14.13', TIMESTAMP '2026-11-19 14:05:00.777777', 0.7, false),
    (150, 'AMG-14.07', TIMESTAMP '2026-10-24 15:23:00.777777', 0.81, false),
    (150, 'AMG-14.13', TIMESTAMP '2026-10-30 08:13:00.777777', 0.75, false),
    (150, 'AMG-14.08', TIMESTAMP '2026-11-18 12:47:00.777777', 0.72, false),
    (150, 'AMG-14.06', TIMESTAMP '2026-10-29 16:12:00.777777', 0.81, false),
    (156, 'AMG-14.02', TIMESTAMP '2026-10-14 13:05:00.777777', 0.69, false),
    (156, 'AMG-14.08', TIMESTAMP '2026-11-21 12:25:00.777777', 0.62, false),
    (156, 'AMG-14.06', TIMESTAMP '2026-10-30 12:18:00.777777', 0.68, false),
    (156, 'AMG-14.01', TIMESTAMP '2026-11-11 14:34:00.777777', 0.73, false),
    (156, 'AMG-14.07', TIMESTAMP '2026-10-31 08:39:00.777777', 0.72, false),
    (161, 'AMG-14.08', TIMESTAMP '2026-10-27 10:08:00.777777', 0.64, false),
    (161, 'AMG-14.01', TIMESTAMP '2026-10-31 16:56:00.777777', 0.52, false),
    (161, 'AMG-14.13', TIMESTAMP '2026-11-02 14:00:00.777777', 0.67, false),
    (161, 'AMG-14.11', TIMESTAMP '2026-10-30 12:55:00.777777', 0.58, false),
    (161, 'AMG-14.05', TIMESTAMP '2026-11-17 16:20:00.777777', 0.7, false),
    (165, 'AMG-14.01', TIMESTAMP '2026-11-12 13:06:00.777777', 0.9, false),
    (165, 'AMG-14.02', TIMESTAMP '2026-10-26 13:07:00.777777', 0.78, false),
    (165, 'AMG-14.07', TIMESTAMP '2026-10-18 08:37:00.777777', 0.9, false),
    (165, 'AMG-14.11', TIMESTAMP '2026-10-20 13:35:00.777777', 0.85, false),
    (165, 'AMG-14.05', TIMESTAMP '2026-10-24 16:54:00.777777', 0.71, false),
    (42, 'AMG-14.01', TIMESTAMP '2026-11-12 10:09:00.777777', 0.69, false),
    (42, 'AMG-14.11', TIMESTAMP '2026-11-04 15:00:00.777777', 0.56, false),
    (51, 'AMG-14.11', TIMESTAMP '2026-10-31 12:38:00.777777', 0.8, false),
    (53, 'AMG-14.06', TIMESTAMP '2026-11-12 15:42:00.777777', 0.78, false),
    (53, 'AMG-14.13', TIMESTAMP '2026-11-19 12:21:00.777777', 0.85, false),
    (53, 'AMG-14.01', TIMESTAMP '2026-10-31 11:56:00.777777', 0.77, false),
    (53, 'AMG-14.02', TIMESTAMP '2026-11-13 16:26:00.777777', 0.71, false),
    (121, 'AMG-14.01', TIMESTAMP '2026-11-09 14:38:00.777777', 0.79, false),
    (121, 'AMG-14.06', TIMESTAMP '2026-11-03 15:37:00.777777', 0.67, true),
    (157, 'AMG-14.06', TIMESTAMP '2026-11-03 12:19:00.777777', 0.51, false),
    (157, 'AMG-14.13', TIMESTAMP '2026-10-13 14:57:00.777777', 0.68, false),
    (67, 'AMG-14.06', TIMESTAMP '2026-11-26 12:06:00.777777', 0.57, false),
    (148, 'AMG-14.13', TIMESTAMP '2026-11-16 15:01:00.777777', 0.64, false),
    (148, 'AMG-14.06', TIMESTAMP '2026-11-21 15:08:00.777777', 0.51, false),
    (148, 'AMG-14.11', TIMESTAMP '2026-11-25 15:50:00.777777', 0.73, false),
    (172, 'AMG-14.11', TIMESTAMP '2026-11-19 15:04:00.777777', 0.68, false),
    (172, 'AMG-14.13', TIMESTAMP '2026-10-19 08:02:00.777777', 0.74, false),
    (172, 'AMG-14.07', TIMESTAMP '2026-11-09 11:24:00.777777', 0.82, false),
    (139, 'AMG-14.11', TIMESTAMP '2026-10-19 14:43:00.777777', 0.83, false),
    (139, 'AMG-14.13', TIMESTAMP '2026-10-20 09:07:00.777777', 0.75, false),
    (84, 'AMG-14.01', TIMESTAMP '2026-11-10 13:51:00.777777', 0.39, false),
    (84, 'AMG-14.06', TIMESTAMP '2026-11-06 16:25:00.777777', 0.4, false),
    (84, 'AMG-14.13', TIMESTAMP '2026-11-14 10:34:00.777777', 0.4, false),
    (91, 'AMG-14.01', TIMESTAMP '2026-10-24 12:25:00.777777', 0.77, false),
    (91, 'AMG-14.06', TIMESTAMP '2026-11-12 14:39:00.777777', 0.75, false),
    (91, 'AMG-14.13', TIMESTAMP '2026-10-19 15:33:00.777777', 0.81, false),
    (109, 'AMG-14.11', TIMESTAMP '2026-10-13 12:08:00.777777', 0.81, false),
    (109, 'AMG-14.06', TIMESTAMP '2026-10-21 14:24:00.777777', 0.71, false),
    (144, 'AMG-14.06', TIMESTAMP '2026-10-31 08:04:00.777777', 0.57, false),
    (66, 'AMG-14.13', TIMESTAMP '2026-11-21 12:07:00.777777', 0.56, false),
    (66, 'AMG-14.01', TIMESTAMP '2026-10-23 08:05:00.777777', 0.48, false),
    (66, 'AMG-14.06', TIMESTAMP '2026-10-24 13:10:00.777777', 0.53, false),
    (125, 'AMG-14.06', TIMESTAMP '2026-10-23 15:46:00.777777', 0.6, false),
    (125, 'AMG-14.11', TIMESTAMP '2026-10-26 08:40:00.777777', 0.59, false),
    (125, 'AMG-14.01', TIMESTAMP '2026-11-19 10:33:00.777777', 0.51, false),
    (163, 'AMG-14.13', TIMESTAMP '2026-10-28 08:19:00.777777', 0.62, false),
    (163, 'AMG-14.01', TIMESTAMP '2026-10-20 13:17:00.777777', 0.5, false),
    (120, 'AMG-14.06', TIMESTAMP '2026-11-06 14:11:00.777777', 0.89, false),
    (120, 'AMG-14.11', TIMESTAMP '2026-10-20 08:57:00.777777', 0.9, false),
    (171, 'AMG-14.06', TIMESTAMP '2026-10-21 09:44:00.777777', 0.89, false),
    (76, 'AMG-14.11', TIMESTAMP '2026-10-14 14:50:00.777777', 0.55, false),
    (76, 'AMG-14.13', TIMESTAMP '2026-11-07 11:54:00.777777', 0.36, false),
    (135, 'AMG-14.13', TIMESTAMP '2026-10-26 08:37:00.777777', 0.52, false),
    (154, 'AMG-14.13', TIMESTAMP '2026-11-25 11:23:00.777777', 0.88, false),
    (154, 'AMG-14.11', TIMESTAMP '2026-11-11 14:47:00.777777', 0.79, false),
    (154, 'AMG-14.01', TIMESTAMP '2026-11-22 12:32:00.777777', 0.84, false),
    (19, 'AMG-14.06', TIMESTAMP '2026-10-18 13:05:00.777777', 0.7, false),
    (19, 'AMG-14.07', TIMESTAMP '2026-11-16 13:44:00.777777', 0.8, false),
    (159, 'AMG-14.06', TIMESTAMP '2026-10-13 08:57:00.777777', 0.92, true),
    (159, 'AMG-14.01', TIMESTAMP '2026-10-21 15:59:00.777777', 0.78, false),
    (159, 'AMG-14.11', TIMESTAMP '2026-11-18 16:54:00.777777', 0.76, false),
    (58, 'AMG-14.06', TIMESTAMP '2026-11-05 08:50:00.777777', 0.63, false),
    (145, 'AMG-14.13', TIMESTAMP '2026-11-01 08:08:00.777777', 0.61, false),
    (145, 'AMG-14.08', TIMESTAMP '2026-11-11 14:35:00.777777', 0.46, false),
    (48, 'AMG-14.01', TIMESTAMP '2026-10-23 12:39:00.777777', 0.71, false),
    (143, 'AMG-14.01', TIMESTAMP '2026-11-10 14:09:00.777777', 0.49, false),
    (146, 'AMG-14.01', TIMESTAMP '2026-11-11 09:36:00.777777', 0.46, false),
    (146, 'AMG-14.13', TIMESTAMP '2026-10-13 12:58:00.777777', 0.49, false),
    (146, 'AMG-14.11', TIMESTAMP '2026-11-11 13:46:00.777777', 0.62, false),
    (57, 'AMG-14.01', TIMESTAMP '2026-10-12 13:17:00.777777', 0.79, false),
    (57, 'AMG-14.13', TIMESTAMP '2026-11-15 11:39:00.777777', 0.77, false),
    (57, 'AMG-14.11', TIMESTAMP '2026-11-26 16:26:00.777777', 0.89, false),
    (60, 'AMG-14.01', TIMESTAMP '2026-11-15 11:54:00.777777', 0.4, false),
    (60, 'AMG-14.13', TIMESTAMP '2026-11-06 09:09:00.777777', 0.47, false),
    (60, 'AMG-14.11', TIMESTAMP '2026-11-12 16:40:00.777777', 0.49, false);

SELECT setseed(0.20261209);

DO $$
DECLARE
    p        record;
    v_proc   int;
    v_seuil  int;
    v_eval   int;
    v_date   timestamp;
    v_niveau numeric;
    v_note   int;
    v_echecs int;
    v_tent   int;
    v_ordre  int;
    v_q      int;
    v_choix  int;
    v_ok     boolean;
    v_alea   double precision;
BEGIN
    FOR p IN SELECT * FROM simu_plan ORDER BY debut, id_utilisateur LOOP
        SELECT id_procedure, seuil_reussite INTO v_proc, v_seuil
          FROM process.procedures WHERE reference = p.reference AND actif;
        CONTINUE WHEN v_proc IS NULL;
        v_date := p.debut; v_niveau := p.niveau; v_echecs := 0; v_tent := 0;
        LOOP
            v_tent := v_tent + 1;
            INSERT INTO process.evaluation (id_utilisateur, id_procedure, date_debut, statut, nb_questions, seuil)
            VALUES (p.id_utilisateur, v_proc, v_date, 'EN_COURS', 10, v_seuil)
            RETURNING id_evaluation INTO v_eval;

            v_ordre := 0;
            FOR v_q IN SELECT id_question FROM process.question
                        WHERE id_procedure = v_proc AND actif ORDER BY random() LIMIT 10 LOOP
                v_ordre := v_ordre + 1;
                INSERT INTO process.evaluation_reponse (id_evaluation, id_question, ordre)
                VALUES (v_eval, v_q, v_ordre);
            END LOOP;

            -- Quiz commencé mais jamais soumis (une fois sur deux pour les couples « en cours »)
            IF p.en_cours AND random() < 0.5 THEN EXIT; END IF;

            v_note := 0;
            FOR v_q, v_ordre IN SELECT id_question, ordre FROM process.evaluation_reponse
                                 WHERE id_evaluation = v_eval ORDER BY ordre LOOP
                v_alea := random();
                IF v_alea < 0.03 THEN
                    v_choix := NULL; v_ok := false;                       -- sans réponse
                ELSIF random() < v_niveau THEN
                    SELECT id_choix INTO v_choix FROM process.choix WHERE id_question = v_q AND correct;
                    v_ok := true;
                ELSE
                    SELECT id_choix INTO v_choix FROM process.choix
                     WHERE id_question = v_q AND NOT correct ORDER BY random() LIMIT 1;
                    v_ok := false;
                END IF;
                IF v_ok THEN v_note := v_note + 1; END IF;
                UPDATE process.evaluation_reponse SET id_choix = v_choix, correct = v_ok
                 WHERE id_evaluation = v_eval AND ordre = v_ordre;
            END LOOP;

            UPDATE process.evaluation
               SET note = v_note,
                   resultat = CASE WHEN v_note >= v_seuil THEN 'ACQUIS' ELSE 'FORMATION_REQUISE' END,
                   statut = 'TERMINEE',
                   date_fin = v_date + make_interval(mins => 6 + floor(random() * 15)::int, secs => floor(random() * 60)::int)
             WHERE id_evaluation = v_eval;

            EXIT WHEN v_note >= v_seuil;                     -- acquis
            v_echecs := v_echecs + 1;
            EXIT WHEN v_echecs >= 2;                         -- bloqué : formation requise
            -- Nouvelle tentative 1 à 6 jours plus tard, après relecture de la procédure
            v_niveau := least(0.97, v_niveau + 0.10);
            v_date := v_date + make_interval(days => 1 + floor(random() * 6)::int, hours => floor(random() * 5)::int);
            v_date := date_trunc('minute', v_date) + interval '0.777777 second';
            IF p.en_cours THEN
                -- tentative suivante commencée puis abandonnée en cours de quiz
                INSERT INTO process.evaluation (id_utilisateur, id_procedure, date_debut, statut, nb_questions, seuil)
                VALUES (p.id_utilisateur, v_proc, v_date, 'EN_COURS', 10, v_seuil)
                RETURNING id_evaluation INTO v_eval;
                INSERT INTO process.evaluation_reponse (id_evaluation, id_question, ordre)
                SELECT v_eval, id_question, row_number() OVER ()
                  FROM (SELECT id_question FROM process.question
                         WHERE id_procedure = v_proc AND actif ORDER BY random() LIMIT 10) q;
                EXIT;
            END IF;
        END LOOP;
    END LOOP;
END $$;

COMMIT;

-- ── Contrôle ────────────────────────────────────────────────────────────────
SELECT p.reference,
       count(*) FILTER (WHERE e.statut = 'TERMINEE')            AS quiz_termines,
       count(*) FILTER (WHERE e.resultat = 'ACQUIS')            AS acquis,
       count(*) FILTER (WHERE e.resultat = 'FORMATION_REQUISE') AS formation_requise,
       count(*) FILTER (WHERE e.statut = 'EN_COURS')            AS en_cours,
       round(avg(e.note), 1)                                    AS note_moyenne
  FROM process.evaluation e JOIN process.procedures p USING (id_procedure)
 WHERE to_char(e.date_debut, 'US') = '777777'
 GROUP BY p.reference ORDER BY p.reference;
