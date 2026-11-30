-- LearnHub LMS — demo seed data (run AFTER database.sql)
--
--   mysql -u root -p lms < seed.sql
--
-- Demo logins (CHANGE THESE PASSWORDS immediately after first login,
-- via the Admin dashboard, or delete these accounts in production):
--   Admin:      admin@learnhub.local      / Admin@12345
--   Instructor: instructor@learnhub.local / Instructor@12345
--
-- Passwords below are PBKDF2 hashes (210,000 iterations, same format
-- as util/PasswordHasher), NOT plaintext. To make your own hash, run:
--   java -cp <classes> main.GeneratePasswordHash 'YourPassword123'
-- and paste the output into the INSERT below.
--
-- This file is idempotent: re-running it will not duplicate rows.

USE `lms`;

INSERT INTO `users` (`user_id`, `name`, `email`, `password_hash`, `role`, `status`)
VALUES
  (1, 'Admin', 'admin@learnhub.local',
   '210000:wkb1+6dQkzdSYDzlat7k2g==:OlO6HY1mKbpwgAiZDj1GGh+HR9EVCrNE74hCN9wSvM0=',
   'ADMIN', 'ACTIVE'),
  (2, 'Demo Instructor', 'instructor@learnhub.local',
   '210000:TgKPs4sF1s2BXPbM2P/USg==:hd/64k0Xu9Uce7sRNwqHfjAXtA1QTmj1XetRyztv2Bg=',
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
-- dashboard is not empty on first login.
INSERT INTO `courses` (`course_id`, `title`, `description`, `syllabus`, `instructor_id`)
VALUES
  (1, 'Introduction to Java', 'Learn Java fundamentals: OOP, collections, and JDBC.',
   'Week 1: Java basics. Week 2: OOP. Week 3: Collections. Week 4: JDBC and MySQL.',
   2)
ON DUPLICATE KEY UPDATE
  `title` = VALUES(`title`),
  `description` = VALUES(`description`);
