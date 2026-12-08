# LearnHub – Online Learning Management System

A web-based Online Learning Management System (LMS) developed using Java, Jakarta Servlets, JDBC, MySQL, HTML, CSS, and JavaScript. The platform provides separate interfaces for administrators, instructors, and students to manage courses, learning materials, assignments, submissions, quizzes, and academic progress.

## Project Overview

LearnHub is designed to simplify the online learning process by bringing students, instructors, and administrators together on a single platform.

The system provides role-based authentication and dashboards, allowing each type of user to access features according to their responsibilities.

## Key Features

### 1. Student Module
- Student registration and login (with password show/hide).
- Browse and enroll in available courses.
- Access course learning materials.
- View and submit assignments.
- Attempt online quizzes — with open/close timetables and a live countdown timer that auto-submits when time runs out.
- Track academic progress.
- View assignment marks and instructor feedback.

### 2. Instructor Module
- Instructor dashboard with a **Work To Do** panel — assignments waiting for grading, with a direct Grade Now action.
- Create and manage courses; **My Courses** shows per-course stats (enrolled students, materials, assignments, quizzes) with search.
- Upload course learning materials.
- Create and manage assignments.
- View student submissions.
- Evaluate submissions and award marks.
- Provide feedback to students.
- Create quizzes and manage quiz questions (with an optional Topic/Chapter tag per question), including open/close dates and a time limit.
- **Performance Analytics** — visual charts with no external library: Score Distribution (bar chart), Performance Trend over time (line graph), and Topic-wise Weakness (wrong-answer rate per topic).

### 3. Administrator Module
- Admin dashboard with platform stats merged into Overview.
- Manage registered users — split into Students, Instructors, and Admins panels with a shared search.
- Activate and deactivate user accounts.
- Manage courses and platform activities.
- **Activity Monitoring** — live stat cards (activity today, new users, submissions today, failed logins), a 7-day activity trend chart, type filters + search over the 50 latest events, quiz attempts, and a locked-accounts security panel.
- Admin profile (My Profile) and system settings.
- Monitor the overall LMS platform.

### 4. Quizzes & Assessment
- Quizzes have an open/close timetable (`available_from` / `available_until`), enforced on the server — students cannot start outside the window.
- A per-quiz time limit with a server-side start timestamp and a live countdown timer on the attempt page; the quiz auto-submits at 0:00 and a page reload never restarts the clock.
- Every answer is recorded per question (`quiz_answers`), which powers the instructor's topic-wise weakness chart.

## Technologies Used

| Category | Technology |
|---|---|
| Programming Language | Java |
| Backend | Jakarta Servlets |
| Database Connectivity | JDBC + HikariCP 5.1.0 connection pool |
| Database | MySQL 8.0 |
| Frontend | HTML5, CSS3, JavaScript |
| Web Server | Apache Tomcat 10.1 |
| Build Tool | Apache Maven |
| Logging | SLF4J |
| Database Tool | MySQL Workbench |
| IDE / Editor | Visual Studio Code |

## Project Structure

```text
Online-Learning-Management-System/
│
├── src/
│   ├── dao/
│   ├── model/
│   ├── servlet/
│   ├── util/          # DBConnection (env-based, HikariCP), PasswordHasher, FileStorage
│   └── main/          # GeneratePasswordHash (CLI), TestConnection
│
├── web/
│   ├── css/
│   ├── js/
│   ├── pages/         # admin/instructor/student dashboards, browse-courses, course-details, my-courses
│   ├── META-INF/      # context.xml (SameSite=Lax cookies)
│   ├── WEB-INF/
│   ├── index.html
│   ├── login.html
│   └── register.html
│
├── pom.xml            # Maven build — see Installation below
├── .env.example       # Copy to .env locally; never commit real secrets
├── database.sql       # 13 tables, creates the `lms` database itself
├── seed.sql           # Demo admin + instructor (hashed passwords)
└── README.md
```

## Database Setup

The project uses MySQL as its relational database.

**Database Name:** `lms`

The database contains the following 13 tables:

1. `users`
2. `courses`
3. `course_feedback`
4. `enrollments`
5. `assignments`
6. `submissions`
7. `materials`
8. `quizzes`
9. `quiz_questions`
10. `quiz_attempts`
11. `quiz_answers`
12. `system_settings`
13. `login_attempts`

### Steps to Configure the Database

```bash
# database.sql creates the `lms` database itself and is safe to re-run
# (it uses CREATE TABLE IF NOT EXISTS, it does not drop your data).
mysql -u root -p < database.sql

# Optional demo data: one admin + one instructor + one demo course.
# Change the demo passwords right after first login.
mysql -u root -p lms < seed.sql
```

> **Note:** `database.sql` is `CREATE TABLE IF NOT EXISTS` only — it is
> **not a migration**. Re-running it will *not* alter an existing table
> (no new columns, no changed constraints). Schema changes for an
> existing database live in the guarded `ALTER` statements at the end
> of `database.sql` (safe to re-run), or must be applied manually.

Demo logins from `seed.sql` — **local development only**. Change these
passwords immediately after first login (Admin dashboard → Change
Password), or delete the demo accounts before any real/shared
deployment. Never reuse these passwords anywhere else.
- Admin: `admin@learnhub.local`
- Instructor: `instructor@learnhub.local`
(The demo passwords are intentionally not written here — they live
only in the local database as PBKDF2 hashes. If you forget one, reset
it from the Admin dashboard or with a fresh hash from
`main.GeneratePasswordHash`.)

**Note:** `database.sql` contains the structure only. `seed.sql` contains the demo accounts (passwords stored as PBKDF2 hashes, never plaintext).

## Installation and Execution

### Prerequisites

- Java Development Kit (JDK) 17+
- Maven 3.8+
- MySQL Server 8.0
- Apache Tomcat 10.1
- Visual Studio Code or another Java IDE

### Steps

1. Clone this repository.
2. Set up the database (see Database Setup above).
3. Create a least-privilege database user and set the credentials
   as environment variables — **never put a password in the code**:

```sql
-- In MySQL (as root):
CREATE USER 'lms_app'@'localhost' IDENTIFIED BY 'a-strong-password';
GRANT SELECT, INSERT, UPDATE, DELETE ON lms.* TO 'lms_app'@'localhost';
```

Linux / macOS — before starting Tomcat (or in `$CATALINA_BASE/bin/setenv.sh`):

```bash
export DB_URL="jdbc:mysql://localhost:3306/lms?serverTimezone=UTC"
export DB_USER="lms_app"
export DB_PASSWORD="a-strong-password"

# Optional: where uploaded files are stored (defaults to $HOME/lms-uploads).
# Files are stored OUTSIDE the webapp on purpose — never put them
# under web/uploads, or anyone could download them without logging in.
export LMS_UPLOAD_DIR="$HOME/lms-uploads"
```

Windows (PowerShell) — `setx` saves the values permanently:

```powershell
setx DB_URL "jdbc:mysql://localhost:3306/lms?serverTimezone=UTC"
setx DB_USER "lms_app"
setx DB_PASSWORD "a-strong-password"
setx LMS_UPLOAD_DIR "$HOME\lms-uploads"
```

> **Important (Windows):** `setx` does not affect windows that are
> already open. Always start Tomcat from a **completely fresh**
> PowerShell window after changing a value (new tabs inherit the old
> environment). Or refresh the value in the same window first:
> `$env:DB_PASSWORD = [Environment]::GetEnvironmentVariable("DB_PASSWORD", "User")`

4. Build and deploy — stop Tomcat first, and delete the old deployment
   so a stale war is never served:

```bash
mvn clean package
# Stop Tomcat, then:
rm -rf $CATALINA_HOME/webapps/lms $CATALINA_HOME/webapps/lms.war
cp target/lms.war $CATALINA_HOME/webapps/lms.war
$CATALINA_HOME/bin/startup.sh
```

Windows (PowerShell) — same idea, and start Tomcat from a fresh window:

```powershell
mvn clean package
# Stop Tomcat, then:
Remove-Item -Recurse -Force $env:CATALINA_HOME\webapps\lms, $env:CATALINA_HOME\webapps\lms.war
Copy-Item target\lms.war $env:CATALINA_HOME\webapps\lms.war
# Fresh PowerShell window:
& $env:CATALINA_HOME\bin\catalina.bat run
```

5. Open the application in your browser:

```text
http://localhost:8080/lms/
```

Log in with a demo account from `seed.sql`, or register a new student account.

## Application Roles

| Role | Main Responsibility |
|---|---|
| Administrator | Platform and user management |
| Instructor | Course and academic content management |
| Student | Learning, enrollment, and assessments |

## Security and Access Control

- Role-based access to application features.
- Password hashing (PBKDF2, 210,000 iterations) for secure password storage; password policy (8–128 characters, at least one letter and one number) and a change-password flow with session-id rotation.
- Database credentials from environment variables only — never hardcoded.
- Brute-force protection: 5 failed logins lock the account for 15 minutes (`login_attempts` table).
- Session re-validation on every request, session-fixation fix, 30-minute session timeout, HttpOnly cookies.
- CSRF protection (fail-closed) with SameSite=Lax cookies.
- Uploads restricted to safe file types with magic-byte content checks, stored outside the webapp with UUID names.
- Account activation and deactivation, with a last-admin guard.
- Server-side authentication and session management.
- Database operations using JDBC with PreparedStatement (no SQL injection), transactions, and `ON DELETE CASCADE` referential integrity.

## Troubleshooting

- **Login fails after changing `DB_PASSWORD`:** Tomcat only reads
  environment variables when it starts. Restart it from a completely
  fresh terminal window (on Windows, new tabs inherit the old values).
  Or refresh the value in the same PowerShell window first:
  `$env:DB_PASSWORD = [Environment]::GetEnvironmentVariable("DB_PASSWORD", "User")`.
- **"Login failed" but the page loads:** the app cannot reach MySQL
  (wrong database user/password — check the Tomcat log for
  `Access denied for user 'lms_app'`), or the account is locked after
  5 failed logins (15 minutes).
- **A new feature is missing after a deploy:** hard-refresh the browser
  (`Ctrl+Shift+R`) — a cached page can look like a bug. If it is still
  missing, check that the deployed files under `webapps/lms` actually
  contain the change; a stale war may still be deployed.

## Future Enhancements

- Email notifications for assignments and announcements.
- Certificates of completion for finished courses.
- Course discussion / Q&A for students and instructors.

## Project Information

**Project Name:** LearnHub – Online Learning Management System

**Project Type:** Academic / Web Application Project

**Department:** Computer Science and Engineering – Artificial Intelligence and Machine Learning

**University:** Galgotias University

---

*Developed as an academic project to demonstrate Java web development, database management, role-based access control, and full-stack application development.*
