-- LearnHub LMS — demo seed data (run AFTER database.sql)
--
--   mysql -u root -p lms < seed.sql
--
-- Demo logins (LOCAL DEVELOPMENT ONLY — never use these accounts on
-- any real/shared deployment. Change the passwords immediately after
-- first login via the Admin dashboard / Change Password, or delete
-- these accounts entirely before going live):
--   Admin:      admin@learnhub.local
--   Instructor: instructor@learnhub.local
-- (Demo passwords are intentionally NOT written in this file. The
-- hashes below are the only copy — keep the passwords in your own
-- password manager, or reset them with main.GeneratePasswordHash.)
--
-- Passwords below are PBKDF2 hashes (210,000 iterations, same format
-- as util/PasswordHasher), NOT plaintext. To make your own hash, run:
--   java -cp <classes> main.GeneratePasswordHash 'YourPassword123'
-- and paste the output into the INSERT below.
--
-- This file is idempotent: re-running it will not duplicate rows and
-- will NOT overwrite any real account. The users INSERT is keyed on
-- the UNIQUE email (not on a hard-coded user_id), so a re-run only
-- touches the row whose email is the demo email; the password hash
-- is deliberately NOT part of the ON DUPLICATE KEY UPDATE, so
-- re-running seed.sql never resets a rotated demo password.
-- The demo course INSERT is guarded by NOT EXISTS on
-- (title, instructor), so re-running it never duplicates the course.

USE `lms`;

INSERT INTO `users` (`name`, `email`, `password_hash`, `role`, `status`)
VALUES
  ('Admin', 'admin@learnhub.local',
   '210000:h8zdhh04gkrASCR3EaFPQg==:j0thraL2WZhNa+KcJ7hjclfPRs7oiWFlBxaK/2kxJHc=',
   'ADMIN', 'ACTIVE'),
  ('Demo Instructor', 'instructor@learnhub.local',
   '210000:J8zbZCzsURC/C7Qhthzn7A==:zJ/a32HOoMg8bUG6f80cwOrIx0zaqalX4ELAKGmKBEs=',
   'INSTRUCTOR', 'ACTIVE')
ON DUPLICATE KEY UPDATE
  `name` = VALUES(`name`),
  `role` = VALUES(`role`),
  `status` = VALUES(`status`);

INSERT INTO `system_settings` (`setting_key`, `setting_value`)
VALUES
  ('registration_enabled', 'true'),
  ('course_creation_enabled', 'true'),
  ('email_notifications_enabled', 'true')
ON DUPLICATE KEY UPDATE `setting_value` = VALUES(`setting_value`);

-- One demo course owned by the demo instructor, so the instructor
-- dashboard is not empty on first login. The instructor id is looked
-- up by email (no hard-coded id), and the INSERT is skipped entirely
-- if a course with this title already exists for that instructor,
-- so re-running seed.sql never overwrites a real course.
INSERT INTO `courses` (`title`, `description`, `syllabus`, `instructor_id`)
SELECT 'Introduction to Java',
  'Learn Java fundamentals: OOP, collections, and JDBC.',
  'Week 1: Java basics. Week 2: OOP. Week 3: Collections. Week 4: JDBC and MySQL.',
  `u`.`user_id`
FROM `users` `u`
WHERE `u`.`email` = 'instructor@learnhub.local'
  AND NOT EXISTS (
    SELECT 1 FROM `courses` `c`
    WHERE `c`.`title` = 'Introduction to Java'
      AND `c`.`instructor_id` = `u`.`user_id`
  );
