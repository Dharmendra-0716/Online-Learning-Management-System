# LearnHub – Online Learning Management System

A web-based Online Learning Management System (LMS) developed using Java, Jakarta Servlets, JDBC, MySQL, HTML, CSS, and JavaScript. The platform provides separate interfaces for administrators, instructors, and students to manage courses, learning materials, assignments, submissions, quizzes, and academic progress.

## Project Overview

LearnHub is designed to simplify the online learning process by bringing students, instructors, and administrators together on a single platform.

The system provides role-based authentication and dashboards, allowing each type of user to access features according to their responsibilities.

## Key Features

### 1. Student Module
- Student registration and login.
- Browse and enroll in available courses.
- Access course learning materials.
- View and submit assignments.
- Attempt online quizzes.
- Track academic progress.
- View assignment marks and instructor feedback.

### 2. Instructor Module
- Instructor dashboard.
- Create and manage courses.
- Upload course learning materials.
- Create and manage assignments.
- View student submissions.
- Evaluate submissions and award marks.
- Provide feedback to students.
- Create quizzes and manage quiz questions.
- Monitor student performance and enrollment.

### 3. Administrator Module
- Admin dashboard.
- Manage registered users.
- Activate and deactivate user accounts.
- Manage courses and platform activities.
- View platform statistics and performance information.
- Manage system settings.
- Monitor the overall LMS platform.

## Technologies Used

| Category | Technology |
|---|---|
| Programming Language | Java |
| Backend | Jakarta Servlets |
| Database Connectivity | JDBC |
| Database | MySQL |
| Frontend | HTML5, CSS3, JavaScript |
| Web Server | Apache Tomcat 10.1 |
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
│   ├── util/          # DBConnection (env-based), PasswordHasher, FileStorage
│   └── main/          # GeneratePasswordHash (CLI)
│
├── web/
│   ├── css/
│   ├── js/
│   ├── pages/
│   ├── WEB-INF/
│   ├── index.html
│   ├── login.html
│   └── register.html
│
├── pom.xml            # Maven build — see Installation below
├── .env.example       # Copy to .env locally; never commit real secrets
├── database.sql       # 12 tables, creates the `lms` database itself
├── seed.sql           # Demo admin + instructor (hashed passwords)
└── README.md
```

## Database Setup

The project uses MySQL as its relational database.

**Database Name:** `lms`

The database contains the following 12 tables:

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
11. `system_settings`
12. `login_attempts`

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
- Admin: `admin@learnhub.local` / `XH37xsf4!ZLT6C`
- Instructor: `instructor@learnhub.local` / `YyFul^C!7yMvQw`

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

```bash
# In MySQL:
#   CREATE USER 'lms_app'@'localhost' IDENTIFIED BY 'a-strong-password';
#   GRANT SELECT, INSERT, UPDATE, DELETE ON lms.* TO 'lms_app'@'localhost';

# Before starting Tomcat (or in $CATALINA_BASE/bin/setenv.sh):
export DB_URL="jdbc:mysql://localhost:3306/lms"
export DB_USER="lms_app"
export DB_PASSWORD="a-strong-password"

# Optional: where uploaded files are stored (defaults to $HOME/lms-uploads).
# Files are stored OUTSIDE the webapp on purpose — never put them
# under web/uploads, or anyone could download them without logging in.
export LMS_UPLOAD_DIR="$HOME/lms-uploads"
```

4. Build and deploy:

```bash
mvn clean package
cp target/lms.war $CATALINA_HOME/webapps/lms.war
$CATALINA_HOME/bin/startup.sh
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
- Password hashing (PBKDF2, 210,000 iterations) for secure password storage.
- Database credentials from environment variables only — never hardcoded.
- Uploads restricted to safe file types, stored outside the webapp with UUID names.
- Account activation and deactivation.
- Server-side authentication and session management.
- Database operations using JDBC with PreparedStatement (no SQL injection).

## Future Enhancements

- Email notifications for assignments and announcements.
- Advanced analytics and reporting.
- Improved learning progress visualization.
- Additional assessment and learning tools.

## Project Information

**Project Name:** LearnHub – Online Learning Management System

**Project Type:** Academic / Web Application Project

**Department:** Computer Science and Engineering – Artificial Intelligence and Machine Learning

**University:** Galgotias University

---

*Developed as an academic project to demonstrate Java web development, database management, role-based access control, and full-stack application development.*