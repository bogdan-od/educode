<img width="100%" src="https://capsule-render.vercel.app/api?type=waving&color=gradient&customColorList=12,14,18,20,24&height=200&section=header&text=Educode&fontSize=80&fontAlignY=35&animation=twinkling&fontColor=fff&desc=Programming%20Learning%20Platform&descAlignY=55&descSize=20"/>

<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://readme-typing-svg.demolab.com/?font=Fira+Code&weight=600&size=32&duration=3000&pause=1000&color=6366F1&center=true&vCenter=true&multiline=false&width=600&lines=%F0%9F%8E%AC+%D0%92%D0%86%D0%94%D0%95%D0%9E%D0%97%D0%92%D0%86%D0%A2+%D0%9F%D0%A0%D0%9E+%D0%9F%D0%A0%D0%9E%D0%84%D0%9A%D0%A2">
  <img alt="Typing SVG" src="https://readme-typing-svg.demolab.com/?font=Fira+Code&weight=600&size=32&duration=3000&pause=1000&color=6366F1&center=true&vCenter=true&multiline=false&width=600&lines=%F0%9F%8E%AC+%D0%92%D0%86%D0%94%D0%95%D0%9E%D0%97%D0%92%D0%86%D0%A2+%D0%9F%D0%A0%D0%9E+%D0%9F%D0%A0%D0%9E%D0%84%D0%9A%D0%A2">
</picture>

<a href="https://youtube.com/watch?v=hBAqlYzG_B8">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://img.youtube.com/vi/hBAqlYzG_B8/maxresdefault.jpg">
    <img src="https://img.youtube.com/vi/hBAqlYzG_B8/maxresdefault.jpg" 
         alt="EduCode Demo" 
         width="700"
         style="border-radius: 12px;"/>
  </picture>
</a>

<br>

<a href="https://youtube.com/watch?v=hBAqlYzG_B8">
  <img src="https://img.shields.io/badge/▶_Дивитися_на_YouTube-D44E4E?style=for-the-badge&logo=youtube&logoColor=white&labelColor=282828" height="45"/>
</a>

<br><br>

<table>
<tr>
<td align="center" width="140">
  <img src="https://skillicons.dev/icons?i=docker" width="48"/><br>
  <sub><b>Isolated</b></sub><br>
  <sub>Docker Containers</sub>
</td>
<td align="center" width="140">
  <img src="https://skillicons.dev/icons?i=java" width="48"/><br>
  <sub><b>Java</b></sub><br>
  <sub>Java Spring</sub>
</td>
<td align="center" width="140">
  <img src="https://skillicons.dev/icons?i=vue" width="48"/><br>
  <sub><b>Modern UI</b></sub><br>
  <sub>Vue + Monaco</sub>
</td>
<td align="center" width="140">
  <img src="https://skillicons.dev/icons?i=mysql" width="48"/><br>
  <sub><b>Scalable</b></sub><br>
  <sub>MySQL</sub>
</td>
<td align="center" width="140">
  <img src="https://skillicons.dev/icons?i=linux" width="48"/><br>
  <sub><b>Safety</b></sub><br>
  <sub>Linux</sub>
</td>
</tr>
</table>
<br>
<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif">
<br>

</div>

## Overview

The code was written in 2024-2025. Bugs found later were fixed in December 2026.

Educode is a web-based platform for learning programming through practical challenges. It features secure code execution in isolated Docker containers, flexible task verification systems, and hierarchical access control for educational organizations.

**Note:** Some implementation details have been removed or simplified in this public version.

## Features

### Backend (Java Spring)
- **Secure Code Execution**: 
  - Isolated Docker containers with strict security policies
  - Supports 22 programming language variants
  - Memory, CPU, and I/O limits
  - Network isolation and restricted syscalls
- **Task Verification**:
  - Static checking (exact/normalized output matching)
  - Dynamic checkers (custom evaluation programs)
  - Interactive problems (real-time communication via FIFOs)
- **Authentication & Authorization**:
  - JWT-based access/refresh token system
  - Token rotation with session tracking
  - Context-aware role-based access control (RBAC)
- **Hierarchical Organization**:
  - TreeNode structure (organizations → courses → groups)
  - Role inheritance and permissions
  - Flexible invitation system
- **Database**: MySQL with JPA/Hibernate

### Frontend (Vue.js)
- **Responsive Design**: Optimized for mobile, tablet, and desktop
- **User Dashboard**: Tasks, solutions, progress tracking
- **Task Management**:
  - Rich HTML editor for descriptions
  - Test case configuration
  - Support for static, dynamic, and interactive tasks
- **Group & Homework System**: Scoped task visibility
- **Dynamic Themes**: Light, dark, and system-based

### Infrastructure
- **Docker**: 22 unified execution environments with standardized entrypoints
- **Queue System**: Manages parallel execution limits and load balancing
- **Real-time Logging**: Structured log collection for task execution

## Tech Stack

**Backend:**
- Java Spring Boot
- Spring Data JPA
- MySQL
- JWT Authentication

**Frontend:**
- Vue.js 3
- Vuex (State Management)
- Vue Router
- Axios

**Infrastructure:**
- Docker (Alpine-based images)
- Named Pipes (FIFO) for interactive tasks
- Queue-based execution management

## Project Structure
```
educode/
├── backend/          # Java Spring Boot API
│   ├── src/
│   ├── pom.xml
│   └── ...
├── frontend/         # Vue.js application
│   ├── src/
│   ├── package.json
│   └── ...
└── docker-images/    # Container configurations
    ├── Dockerfile*
    ├── build_images.sh
    └── entrypoint.sh
```

## Installation

### Prerequisites
- JDK 21
- Node.js 22 (with npm)
- MySQL 8.0+
- Docker 20.10+

### 1. Clone the Repository
```bash
git clone https://github.com/bogdan-od/educode.git
cd educode
```

### 2. Backend Setup

**Configure the database and JWT signing key.** Create the `educode` MySQL database and a dedicated account with access to it. Set the following environment variables without committing the values:

- `MYSQL_HOST` (defaults to `localhost`).
- `DB_USERNAME` and `DB_PASSWORD` (required).
- `JWT_SECRET` (required). Use at least 32 random bytes encoded as Base64. For local development, `openssl rand -base64 32` can generate a key. Keep the same key across restarts if existing sessions should remain valid.
- `CORS_ALLOWED_ORIGINS` is an optional comma-separated list of frontend origins. It defaults to `http://localhost:9000,http://127.0.0.1:9000`.

**Build and Run:**
```bash
cd backend
./mvnw test
./mvnw spring-boot:run
```

The API will be available at `http://localhost:8080`

### 3. Frontend Setup

**Configure API URL:**
Edit `frontend/.env`:
```
VUE_APP_API_URL=http://localhost:8080/api
```

**Install Dependencies and Run:**
```bash
cd frontend
npm ci
npm run serve
```

The frontend will be available at `http://localhost:9000`

### 4. Docker Setup

**Build the runner images.** From the repository root, use `cd docker-images && bash build_images.sh` to build all 22 images, or build only Python with `docker build -f docker-images/DockerfilePython -t python-compiler:3.11 docker-images`.

The API expects an operator-provided seccomp profile at `/etc/seccomp/docker_minimal.json`. You can set `DOCKER_SECCOMP_PROFILE` to another host path. The public snapshot does not include this policy. Use a dedicated runner host.

**Mount a bounded tmpfs for runner workspaces.** Code runs and checker builds write only to a dedicated tmpfs, `/run/educode-runner` by default; without it the API refuses to run code. The API and the Docker daemon must see the mount at the same absolute path. Replace `educode:educode` with the user that runs the API:
```sh
sudo install -d -m 0755 /run/educode-runner
sudo mount -t tmpfs -o size=512m,nr_inodes=8192,mode=0755,nosuid,nodev,noexec tmpfs /run/educode-runner
sudo chown educode:educode /run/educode-runner
```
`DOCKER_WORKSPACE` and `DOCKER_WORKSPACE_MAX_BYTES` change the path and the largest accepted mount size.

## Usage

1. Navigate to `http://localhost:9000`
2. Register a new account or log in
3. Create or join a TreeNode (organization/course/group)
4. Browse available tasks or create new ones
5. Submit solutions and receive instant feedback

## Important Notes

### Limited Implementation

This public repository contains architectural code and interfaces, but certain production components are not fully implemented:

- Advanced sandbox security mechanisms
- Complete queue balancing algorithms
- Full interactive task execution engine
- Production-grade resource monitoring

Methods related to these features may throw `UnsupportedOperationException` or contain simplified logic.

### Monorepo Structure

This repository aggregates code from multiple private repositories:
- `educode-backend` (private)
- `educode-frontend` (private)
- `educode-docker` (private)

Code is filtered and synchronized periodically. Some implementation details are intentionally omitted. **The version in this repository may lag behind active development.**

## Security Features

- Docker containers run with `--network none`
- seccomp and AppArmor profiles (basic implementation included)
- JWT token validation and secure session management
- Input sanitization and validation
- Rate limiting and resource quotas

## Database Schema

The platform uses a hierarchical data model:
- **TreeNode**: Organizations, courses, groups
- **TreeNodeMember**: User membership with contextual roles
- **Task (Node)**: Programming challenges
- **Homework**: Task assignments scoped to groups
- **Checker**: Custom evaluation programs
- **Decision**: Solution submissions and verdicts

## License

Copyright (c) 2025

This code is provided as-is for reference purposes.

**RESTRICTIONS:**
- Not licensed for commercial use
- No warranty or support provided
- Redistribution requires explicit permission

## Contributing

This is a snapshot repository. Contributions are not accepted in this public version.

For inquiries or access to complete implementation: **[bogdan040275@ukr.net]**

---

## ⚠️ Important Notice

**This is a monorepo that aggregates filtered code from private repositories. The code version may lag behind the actual development in private repos.**

**Це монорепозиторій, який агрегує відфільтрований код з приватних репозиторіїв. Версія коду може відставати від актуального коду в приватних репозиторіях.**

For access to the complete implementation, please contact: **[bogdan040275@ukr.net]**

---

**Built for educational excellence** 🎓💻
