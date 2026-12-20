<div align="center">

# LearnHub

### Online Learning Management System

A full-stack learning platform for **students, instructors and administrators** —
courses, materials, assignments, timed quizzes, grading and analytics in one place.

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Jakarta Servlets](https://img.shields.io/badge/Jakarta_Servlets-6.0-2C3E50?style=flat-square)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Tomcat](https://img.shields.io/badge/Apache_Tomcat-10.1-F8DC75?style=flat-square&logo=apachetomcat&logoColor=black)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-C71A36?style=flat-square&logo=apachemaven&logoColor=white)
![HikariCP](https://img.shields.io/badge/HikariCP-5.1.0-122A47?style=flat-square)

**Galgotias University · B.Tech CSE (AI & ML) · Academic Project**

</div>

---

## Table of Contents

- [About the Project](#about-the-project)
- [Highlights](#highlights)
- [Features by Role](#features-by-role)
  - [Student](#student)
  - [Instructor](#instructor)
  - [Administrator](#administrator)
- [Quizzes and Assessment](#quizzes-and-assessment)
- [Design](#design)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Database](#database)
- [API Endpoints](#api-endpoints)
- [Security](#security)
- [Getting Started](#getting-started)
  - [Prerequisites](#prerequisites)
  - [1. Clone the Repository](#1-clone-the-repository)
  - [2. Set Up the Database](#2-set-up-the-database)
  - [3. Configure Environment Variables](#3-configure-environment-variables)
  - [4. Build and Deploy](#4-build-and-deploy)
  - [5. Open the Application](#5-open-the-application)
- [Demo Accounts](#demo-accounts)
- [Troubleshooting](#troubleshooting)
- [Roadmap](#roadmap)
- [Author](#author)

---

## About the Project

**LearnHub** is a web-based Online Learning Management System (LMS) built with
Java, Jakarta Servlets, JDBC and MySQL on the backend, and HTML, CSS and
JavaScript on the frontend.

It brings the three sides of a classroom onto one platform:

- **Students** browse and enrol in courses, download materials, submit
  assignments and attempt timed quizzes.
- **Instructors** create courses, upload materials, set assignments and
  quizzes, grade submissions and track class performance with analytics.
- **Administrators** manage users and courses, monitor platform activity and
  control system settings.

Every role gets its own dashboard, its own navigation and only the data it is
allowed to see — enforced on the server, not just hidden in the UI.

## Highlights

- **Three role-based dashboards** — student, instructor and admin, each with
  one-section-at-a-time navigation and a profile dropdown menu
  (My Profile, Change Password, Logout).
- **Timed quizzes with timetables** — open/close windows enforced on the
  server, a live countdown timer, auto-submit at 0:00, and a clock that never
  restarts on page reload.
- **Instructor analytics** — score distribution, performance trend and
  topic-wise weakness charts, drawn with pure CSS/SVG (no chart library).
- **Work To Do panel** — ungraded submissions surface on the instructor's
  overview with a direct *Grade Now* action.
- **Activity Monitoring** — live stat cards, a 7-day activity trend, type
  filters with search, and a locked-accounts security panel for admins.
- **Security-first build** — PBKDF2 password hashing, brute-force lockout,
  CSRF protection, session hardening and safe file uploads (details in
  [Security](#security)).
- **Classic premium design** — warm ivory, deep navy and muted champagne gold
  with serif headings across the home, login, register, admin and instructor
  pages.

## Features by Role

### Student

- Register and sign in (new accounts are created as students), with password
  show/hide, a password-strength meter and a live match hint on registration.
- Browse available courses and enrol.
- Access and download course learning materials.
- View assignments and submit work before the deadline; late submissions are
  rejected on the server.
- Attempt quizzes inside their open/close window, with a live countdown timer
  and auto-submit when time runs out.
- Track academic progress, assignment marks and instructor feedback.

### Instructor

- **Overview** with course/student/material stats, quick actions and the
  **Work To Do** panel of submissions waiting for grading.
- Create and manage courses; **My Courses** shows per-course stats (enrolled
  students, materials, assignments, quizzes) with search.
- Upload learning materials (safe file types only, stored outside the webapp).
- Create assignments, view student submissions, award marks and give feedback.
- Create quizzes with questions, an optional Topic/Chapter tag per question,
  open/close dates and a time limit.
- **Performance Analytics** — Score Distribution (bar chart), Performance
  Trend (line graph) and Topic-wise Weakness (wrong-answer rate per topic).
- Profile dropdown menu with **My Profile** and a dedicated
  **Change Password** page (current-password verified, strength meter,
  show/hide toggles).

### Administrator

- **Overview** with platform stats (users, courses, instructors, students) and
  merged analytics.
- **User Management** — students, instructors and admins in separate panels
  with a shared search; create, edit, activate/deactivate and delete accounts,
  with a last-admin guard so the platform can never lose its only admin.
- **Course Management** — view and manage every course on the platform.
- **Activity Monitoring** — activity today, new users (30 days), submissions
  today, failed logins, a 7-day trend chart, filters + search over the latest
  events, and locked accounts.
- **System Settings** — toggles for user registration, course creation and
  email notifications, enforced across the app.
- Profile dropdown menu with **My Profile** and **Change Password**, same as
  the instructor dashboard.

## Quizzes and Assessment

Quizzes are a first-class part of LearnHub, not an afterthought:

- **Timetable** — each quiz can have `available_from` / `available_until`
  dates. The server refuses to start a quiz outside its window, and the
  student UI disables the Start button with a clear status.
- **Time limit** — the attempt start time is stamped by the server. The
  attempt page shows a live countdown and auto-submits at 0:00; reloading the
  page never resets the clock.
- **Per-question answers** — every answer is stored in `quiz_answers`, which
  powers the instructor's topic-wise weakness chart.
- **Enrolment check** — only students enrolled in the course can attempt its
  quizzes.

## Design

LearnHub uses a **classic professional premium** theme:

| Element | Choice |
|---|---|
| Background | Warm ivory `#FAF8F3` |
| Primary | Deep navy `#122A47` |
| Accent | Muted champagne gold `#B08D4C` |
| Headings | Serif (Georgia) |
| Logo | LH monogram favicon on every page |

The home page has a fixed navigation bar with scroll-spy, a working
learning-track filter, a syllabus modal, role tabs and an FAQ accordion — all
with real links into the actual login and registration flow. Entrance
animations use GSAP and degrade gracefully if the CDN is unreachable;
`prefers-reduced-motion` is respected.

## Tech Stack

| Category | Technology |
|---|---|
| Language | Java 17+ |
| Backend | Jakarta Servlets 6.0 |
| Database | MySQL 8.0 |
| DB access | JDBC + HikariCP 5.1.0 connection pool |
| MySQL driver | MySQL Connector/J 8.0.33 |
| Frontend | HTML5, CSS3, JavaScript (no framework) |
| Animation | GSAP 3.12.5 (CDN, optional at runtime) |
| Web server | Apache Tomcat 10.1 |
| Build tool | Apache Maven 3.8+ |
| Logging | SLF4J 2.0.9 |
| IDE | Visual Studio Code |

## Architecture

LearnHub follows a classic layered servlet architecture:

```text
Browser (HTML / CSS / JavaScript)
        │  fetch() + JSON
        ▼
Servlets  ──  AuthFilter (role check) · CsrfFilter (origin check)
        │
        ▼
DAOs (PreparedStatement, transactions)
        │
        ▼
HikariCP connection pool  ──►  MySQL 8.0  (database: lms, 13 tables)
```

- **61 Java classes**: 41 servlet/filter classes, 9 DAOs, 4 models,
  5 utilities and 2 CLI helpers.
- **38 HTTP endpoints**, grouped in [API Endpoints](#api-endpoints).
- Uploaded files are stored **outside the webapp** with UUID names and served
  only through authenticated download servlets.
- Database credentials come from **environment variables only** — never from
  code.

## Project Structure

```text
Online-Learning-Management-System/
│
├── src/
│   ├── dao/          # Data access objects (users, courses, quizzes, ...)
│   ├── model/        # Plain model classes
│   ├── servlet/      # Servlets + AuthFilter + CsrfFilter
│   ├── util/         # DBConnection (HikariCP), PasswordHasher, FileStorage
│   └── main/         # GeneratePasswordHash (CLI), TestConnection
│
├── web/
│   ├── css/          # dashboard.css + per-page themes (login, register,
│   │                 #   admin-dashboard, instructor-dashboard)
│   ├── js/           # Shared page scripts
│   ├── pages/        # admin / instructor / student dashboards,
│   │                 #   browse-courses, course-details, my-courses
│   ├── META-INF/     # context.xml (SameSite=Lax cookies)
│   ├── WEB-INF/      # web.xml
│   ├── index.html    # Home page
│   ├── login.html
│   └── register.html
│
├── pom.xml           # Maven build (produces target/lms.war)
├── .env.example      # Environment template — never commit real secrets
├── database.sql      # Creates the `lms` database + 13 tables (re-runnable)
├── seed.sql          # Demo admin + instructor + course (hashed passwords)
└── README.md
```

## Database

Database name: **`lms`** · 13 tables:

| Table | Purpose |
|---|---|
| `users` | Accounts for all three roles, with status |
| `courses` | Courses created by instructors |
| `enrollments` | Which students are in which courses |
| `materials` | Uploaded learning materials per course |
| `assignments` | Assignments with deadlines and max marks |
| `submissions` | Student submissions, marks and feedback |
| `quizzes` | Quizzes with timetable and time limit |
| `quiz_questions` | Questions, options, correct answer, topic tag |
| `quiz_attempts` | Attempts with server-side start time and score |
| `quiz_answers` | Per-question answers (powers topic analytics) |
| `course_feedback` | Student feedback on courses |
| `system_settings` | Admin toggles (registration, course creation, ...) |
| `login_attempts` | Failed-login tracking for brute-force lockout |

Referential integrity uses `ON DELETE CASCADE` where it is safe, and
multi-step writes run inside transactions.

## API Endpoints

All endpoints are relative to the app context (`/lms`). Most return JSON and
require a signed-in session with the right role.

**Authentication & account**

| Endpoint | Method | Purpose |
|---|---|---|
| `/register` | POST | Create a student account |
| `/login` | POST | Sign in |
| `/logout` | POST | Sign out (POST-only) |
| `/change-password` | POST | Change own password (current password verified) |

**Student**

| Endpoint | Method | Purpose |
|---|---|---|
| `/courses` | GET | Browse courses |
| `/enroll` | POST | Enrol in a course |
| `/my-courses` | GET | Enrolled courses |
| `/materials` | GET | Course materials |
| `/assignments` | GET | Course assignments |
| `/submit-assignment` | POST | Submit assignment work |
| `/my-submission` | GET | Own submission and marks |
| `/quiz-list` | GET | Quizzes with open/close status |
| `/quiz-questions` | GET | Start/continue a quiz attempt |
| `/quiz-submit` | POST | Submit quiz answers |
| `/course-feedback` | POST | Give course feedback |
| `/student-profile` | GET | Own profile |

**Instructor**

| Endpoint | Method | Purpose |
|---|---|---|
| `/instructor-profile` | GET | Own profile |
| `/instructor-my-courses` | GET | Own courses with stats |
| `/instructor-pending-work` | GET | Submissions waiting for grading |
| `/upload-material` | POST | Upload a material file |
| `/create-assignment` | POST | Create an assignment |
| `/assignment-submissions` | GET | Submissions for an assignment |
| `/grade-submission` | POST | Award marks and feedback |
| `/create-quiz` | POST | Create a quiz |
| `/add-quiz-question` | POST | Add a question to a quiz |
| `/instructor-quiz-list` | GET | Own quizzes |
| `/instructor-quiz-results` | GET | Quiz results |
| `/instructor-analytics` | GET | Performance analytics data |
| `/instructor-students` | GET | Students across own courses |
| `/instructor-feedback` | GET | Feedback received |

**Administrator**

| Endpoint | Method | Purpose |
|---|---|---|
| `/admin/dashboard` | GET | Stats, users, courses, activity |
| `/admin/users` | POST / DELETE | Manage user accounts |
| `/admin/courses` | POST / DELETE | Manage courses |
| `/admin/settings` | POST | Update system settings |
| `/admin-profile` | GET | Own profile |

**Downloads** (authenticated, role-checked)

| Endpoint | Method | Purpose |
|---|---|---|
| `/download-material` | GET | Download a course material |
| `/download-assignment` | GET | Download an assignment file |
| `/download-submission` | GET | Download a student submission |

## Security

Security was treated as a feature, not a patch:

- **Password hashing** — PBKDF2 with 210,000 iterations and per-user salt;
  passwords are never stored or logged in plaintext.
- **Password policy** — 8–128 characters with at least one letter and one
  number, enforced on registration and password change.
- **Brute-force protection** — 5 failed logins lock the account for
  15 minutes (`login_attempts` table).
- **Session hardening** — session re-validation on every request,
  session-fixation fix, session-id rotation on password change, 30-minute
  timeout, HttpOnly cookies with `SameSite=Lax`.
- **CSRF protection** — fail-closed origin/referer check on state-changing
  requests.
- **Role-based access** — an auth filter checks the session role for every
  protected page and endpoint; ownership checks prevent IDOR.
- **Safe uploads** — extension allowlist plus magic-byte content sniffing,
  size limits, UUID file names, storage outside the webapp, downloads only
  through authenticated servlets.
- **SQL injection** — every query uses `PreparedStatement`; no string-built
  SQL with user input.
- **XSS** — user content is escaped before it is rendered into pages.
- **Secrets** — database credentials come from environment variables only;
  `.env` files are git-ignored and real passwords are never committed.
- **Last-admin guard** — the final administrator account cannot be deleted or
  deactivated.

> Note: the session cookie's `Secure` flag is intentionally off for plain-HTTP
> localhost development. Turn it on when serving over HTTPS.

## Getting Started

### Prerequisites

- JDK 17 or newer
- Maven 3.8+
- MySQL Server 8.0
- Apache Tomcat 10.1

### 1. Clone the Repository

```bash
git clone https://github.com/Dharmendra-0716/Online-Learning-Management-System.git
cd Online-Learning-Management-System
```

### 2. Set Up the Database

`database.sql` creates the `lms` database itself and is safe to re-run
(`CREATE TABLE IF NOT EXISTS` — it never drops your data).

```bash
mysql -u root -p < database.sql

# Optional demo data: one admin, one instructor, one demo course.
mysql -u root -p lms < seed.sql
```

> `database.sql` is **not a migration**: re-running it will not alter existing
> tables. Schema changes for an existing database live in the guarded `ALTER`
> statements at the end of `database.sql`, or must be applied manually.

Create a least-privilege database user for the app:

```sql
CREATE USER 'lms_app'@'localhost' IDENTIFIED BY 'a-strong-password';
GRANT SELECT, INSERT, UPDATE, DELETE ON lms.* TO 'lms_app'@'localhost';
```

### 3. Configure Environment Variables

Credentials are read from the environment — **never put a password in code**.

Linux / macOS (before starting Tomcat, or in `$CATALINA_BASE/bin/setenv.sh`):

```bash
export DB_URL="jdbc:mysql://localhost:3306/lms?serverTimezone=Asia/Kolkata"
export DB_USER="lms_app"
export DB_PASSWORD="a-strong-password"

# Optional: upload storage (defaults to $HOME/lms-uploads).
# Keep it OUTSIDE the webapp — files under web/uploads would be
# downloadable without logging in.
export LMS_UPLOAD_DIR="$HOME/lms-uploads"
```

Windows (PowerShell) — `setx` saves the values permanently:

```powershell
setx DB_URL "jdbc:mysql://localhost:3306/lms?serverTimezone=Asia/Kolkata"
setx DB_USER "lms_app"
setx DB_PASSWORD "a-strong-password"
setx LMS_UPLOAD_DIR "$HOME\lms-uploads"
```

> **Windows warning:** `setx` does not affect windows that are already open.
> Start Tomcat from a **completely fresh** PowerShell window after changing a
> value — new tabs inherit the old environment. Or refresh the value in the
> same window first:
> `$env:DB_PASSWORD = [Environment]::GetEnvironmentVariable("DB_PASSWORD", "User")`

### 4. Build and Deploy

Stop Tomcat first, and delete the old deployment so a stale war is never
served:

```bash
mvn clean package
rm -rf $CATALINA_HOME/webapps/lms $CATALINA_HOME/webapps/lms.war
cp target/lms.war $CATALINA_HOME/webapps/lms.war
$CATALINA_HOME/bin/startup.sh
```

Windows (PowerShell):

```powershell
mvn clean package
Remove-Item -Recurse -Force $env:CATALINA_HOME\webapps\lms, $env:CATALINA_HOME\webapps\lms.war
Copy-Item target\lms.war $env:CATALINA_HOME\webapps\lms.war
# Fresh PowerShell window, then:
& $env:CATALINA_HOME\bin\catalina.bat run
```

Verify the copy actually landed — check that `lms.war` exists in `webapps`
with a fresh timestamp before starting Tomcat.

### 5. Open the Application

```text
http://localhost:8080/lms/
```

Sign in with a demo account (below) or register a new student account.

## Demo Accounts

`seed.sql` creates two demo accounts for **local development only**:

| Role | Email |
|---|---|
| Administrator | `admin@learnhub.local` |
| Instructor | `instructor@learnhub.local` |

Passwords are stored only as PBKDF2 hashes and are intentionally not written
in this README. Change them immediately after first login
(profile menu → **Change Password**), or delete the demo accounts before any
shared deployment. If you forget one, reset it from the Admin dashboard or
generate a fresh hash with `main.GeneratePasswordHash`.

## Troubleshooting

- **Login fails after changing `DB_PASSWORD`** — Tomcat reads environment
  variables only at startup. Restart it from a completely fresh terminal
  window (on Windows, new tabs inherit the old values).
- **"Login failed" but the page loads** — the app cannot reach MySQL (check
  the Tomcat log for `Access denied for user 'lms_app'`), or the account is
  locked after 5 failed logins (wait 15 minutes).
- **HTTP 404 at `/lms/`** — the war was not copied into `webapps`, or Tomcat
  is serving an old deployment. Verify `lms.war` and its timestamp in
  `webapps`, then restart Tomcat.
- **A new feature is missing after deploying** — hard-refresh the browser
  (`Ctrl+Shift+R`); a cached page or stylesheet can look like a bug.
- **Quiz timer looks wrong** — make sure `DB_URL` uses the same timezone your
  MySQL server uses (for example `serverTimezone=Asia/Kolkata`).

## Roadmap

- [ ] Student dashboard in the classic premium theme (home, login, register,
      admin and instructor are done)
- [ ] Email notifications for assignments and announcements
- [ ] Certificates of completion for finished courses
- [ ] Course discussion / Q&A for students and instructors
- [ ] Public hosting with HTTPS

## Author

**Dharmendra Kumar**
B.Tech, Computer Science and Engineering (AI & ML) — Galgotias University

- GitHub: [@Dharmendra-0716](https://github.com/Dharmendra-0716)
- LinkedIn: [dharmendra-kumar](https://www.linkedin.com/in/dharmendra-kumar-516275440)

---

<div align="center">

*Built as an academic project to demonstrate Java web development, database
management, role-based access control and full-stack application development.*

</div>
