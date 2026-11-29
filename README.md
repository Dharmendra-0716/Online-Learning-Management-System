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
│   └── main/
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
├── lib/
├── database.sql
└── README.md
```

## Database Setup

The project uses MySQL as its relational database.

**Database Name:** `lms`

The database contains the following 10 tables:

1. `users`
2. `courses`
3. `enrollments`
4. `assignments`
5. `submissions`
6. `materials`
7. `quizzes`
8. `quiz_questions`
9. `quiz_attempts`
10. `system_settings`

### Steps to Configure the Database

1. Open MySQL Workbench.
2. Create a database named `lms`.
3. Open the provided `database.sql` file.
4. Execute the SQL script to create the required tables.
5. Configure your MySQL connection details in the project's database connection configuration.

**Note:** The provided SQL file contains the database structure only. It does not include existing application records.

## Installation and Execution

### Prerequisites

- Java Development Kit (JDK)
- MySQL Server
- MySQL Connector/J
- Apache Tomcat 10.1
- Visual Studio Code or another Java IDE

### Steps

1. Clone or download this repository.
2. Open the project folder in Visual Studio Code.
3. Configure the MySQL database using the provided `database.sql` file.
4. Update the database connection credentials.
5. Ensure the MySQL Connector/J library is available to the application.
6. Compile the Java source files and deploy the application to Apache Tomcat.
7. Start the Tomcat server.
8. Open the application in your browser:

```text
http://localhost:8080/lms/
```

## Application Roles

| Role | Main Responsibility |
|---|---|
| Administrator | Platform and user management |
| Instructor | Course and academic content management |
| Student | Learning, enrollment, and assessments |

## Security and Access Control

- Role-based access to application features.
- Password hashing for secure password storage.
- Account activation and deactivation.
- Server-side authentication and session management.
- Database operations using JDBC.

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