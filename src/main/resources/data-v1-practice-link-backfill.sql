-- MUST run before any older seed MERGE resets the current diagnostic-to-practice links.
-- Capture what is present at upgrade; do not pretend to reconstruct the original session link.
INSERT INTO diagnostic_item_practice_links
(session_id, question_id, practice_question_id, snapshot_basis)
SELECT d.session_id, d.question_id, l.practice_question_id, 'UPGRADE_CURRENT'
  FROM diagnostic_items d
  JOIN diagnostic_practice_links l ON l.diagnostic_question_id = d.question_id
 WHERE NOT EXISTS (SELECT 1 FROM diagnostic_item_practice_links s
                    WHERE s.session_id = d.session_id AND s.question_id = d.question_id);
