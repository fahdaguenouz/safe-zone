# buy-01 — E-Commerce Microservices Platform & CI/CD Pipeline

This repository contains the source code for the **buy-01** e-commerce platform, built using a **Spring Boot** microservices architecture and an **Angular** frontend. It is fully containerized with Docker and features an automated CI/CD pipeline managed by **Jenkins**.

---

## Architecture

| Component | Technology |
|-----------|-----------|
| **Backend** | Spring Boot 3 (Java 21) — 5 microservices |
| **Frontend** | Angular 19 with Angular Material |
| **Database** | MongoDB (per-service databases) |
| **Message Broker** | Apache Kafka + Zookeeper |
| **Service Discovery** | Netflix Eureka |
| **API Gateway** | Spring Cloud Gateway |
| **Reverse Proxy** | Nginx (HTTPS/SSL termination) |
| **Image Storage** | Cloudinary |
| **Authentication** | JWT (RS256 with RSA key pair) |
| **CI/CD** | Jenkins (Dockerized with Blue Ocean) |

### Microservices

- **discovery-server** — Eureka service registry
- **api-gateway** — Routes requests, handles CORS and JWT validation
- **user-service** — User registration, authentication, profile management
- **product-service** — Product CRUD operations
- **media-service** — Image upload/management via Cloudinary
- **jwt-common** — Shared JWT library used by all services

---

## CI/CD Pipeline Overview

The `Jenkinsfile` defines a fully automated **Declarative Pipeline** with 8 stages that run sequentially from code checkout to production deployment.

### Pipeline Flow Diagram

![Pipeline Flow](docs/pipeline-flow.svg)

### How Builds Are Triggered

![Trigger Flow](docs/trigger-flow.svg)

---

## Pipeline Stages — Detailed Explanation

### Stage 1: Checkout Code

**What it does:** Pulls the latest source code from the GitHub repository.

**Why:** Every pipeline run must start with the most recent version of the code. This ensures that the build, tests, and deployment reflect the latest changes pushed by the developer.

**How:** Uses `checkout scm` which clones the repository and checks out the branch configured in the pipeline job (main branch).

---

### Stage 2: Backend — Build Shared Library (jwt-common)

**What it does:** Compiles and installs the `jwt-common` module into the local Maven repository.

**Why:** `jwt-common` is a shared Java library that provides JWT (JSON Web Token) authentication utilities used by all backend microservices. It must be built **first** because the other services depend on it — without it in the local Maven cache, the microservice builds would fail with a "dependency not found" error.

**How:** Runs `./mvnw clean install -DskipTests` inside `backend/jwt-common/`. The `install` goal places the compiled JAR into Maven's local repository (`~/.m2/repository`), making it available for the other services.

---

### Stage 3: Backend — Build Microservices

**What it does:** Compiles and packages all 5 Spring Boot microservices into runnable JAR files.

**Why:** This stage verifies that the Java code compiles correctly and produces the artifacts needed for deployment. If any service has a compilation error, the pipeline stops here before wasting time on tests.

**Services built (in order):**
1. `discovery-server` — Eureka service registry
2. `api-gateway` — Request routing and JWT validation
3. `user-service` — User management
4. `product-service` — Product catalog
5. `media-service` — Image handling

**How:** Runs `./mvnw clean package -DskipTests` for each service. The `package` goal compiles the code and creates a JAR file in `target/`. Tests are skipped here because they run in the next dedicated stage.

---

### Stage 4: Backend — Run Tests (JUnit)

**What it does:** Executes JUnit unit tests for all backend microservices.

**Why:** Automated testing catches bugs before deployment. The pipeline **halts on test failure** — if any unit test fails, the deployment stage is skipped, preventing broken code from reaching production. Test results are collected as JUnit XML reports and stored in Jenkins for review.

**Services tested:**
- `api-gateway` — Route validation tests
- `user-service` — User service logic tests
- `product-service` — Product CRUD tests
- `media-service` — Image validation and controller tests

**How:** Runs `./mvnw test -Dtest="!*ApplicationTests"` for each service. The `!*ApplicationTests` filter excludes Spring Boot integration tests that require live MongoDB and Kafka connections (those are not available during the CI build). After tests complete, the `junit` post-action collects all XML reports from `backend/*/target/surefire-reports/*.xml`.

---

### Stage 5: Frontend — Build Angular

**What it does:** Installs npm dependencies and compiles the Angular 19 frontend into production-ready static files.

**Why:** This stage verifies that the frontend TypeScript code compiles without errors and produces the optimized bundle that will be served by Nginx in production.

**How:** Runs `npm install` to download all dependencies from `package.json`, then `npm run build` which invokes `ng build` to compile the Angular app. The output goes to `frontend/dist/`.

---

### Stage 6: Frontend — Run Tests (Jasmine/Karma)

**What it does:** Runs Angular unit tests using the Jasmine test framework with the Karma test runner.

**Why:** Frontend unit tests verify that Angular components, services, and logic work correctly. This complements the backend tests to ensure full-stack code quality.

**How:** Runs `npx ng test --watch=false --browsers=ChromeHeadlessNoSandbox`. The `--watch=false` flag runs tests once and exits (instead of watching for file changes). `ChromeHeadlessNoSandbox` is a custom Karma launcher that runs Chromium without a GUI, suitable for the CI environment inside Docker.


---

### Stage 7: Deploy

**What it does:** Deploys the entire application stack using Docker Compose, then verifies all services are running.

**Why:** This is the final goal — deliver the working application to production. The deploy stage uses the same `docker-compose.app.yml` that defines the full stack (MongoDB, Kafka, Zookeeper, all microservices, Nginx). Nginx serves the Angular app built in stage 5 at **https://localhost:4200** and the API at **https://localhost**.

**How it works step by step:**

1. **Inject secrets** — Uses `withCredentials` to load the `.env` file (stored as Jenkins credential `buy01-env`) containing database passwords, API keys, and JWT keys
2. **Tear down old deployment** — Runs `docker compose down` to stop any previous version
3. **Optional cache clear** — If the `CLEAR_CACHE` parameter is enabled, prunes Docker images and build cache
4. **Deploy** — Runs `docker compose up --build -d` to build and start all containers
5. **Wait** — Pauses 30 seconds for services to initialize
6. **Health check** — Verifies that all 8 critical containers are running (discovery, gateway, user, product, media, mongodb, kafka, nginx) and that the frontend page loads
7. **Rollback on failure** — If any step fails, runs `docker compose down` to tear down the broken deployment and marks the build as failed

---

### Post-Pipeline: Discord Notifications

**What it does:** Sends a message to a Discord channel reporting whether the build succeeded or failed.

**Why:** The subject requires notifications to inform team members of build status. Discord webhooks provide instant notifications without needing an SMTP server.

**How:** Uses `withCredentials` to load the Discord webhook URL (stored as Jenkins credential `discord-webhook-url`), then sends a POST request with a JSON payload containing the build result and build number.

---

## Triggers — How Builds Start Automatically

The pipeline has two trigger mechanisms:

1. **GitHub Webhook (`githubPush()`)** — Instant trigger. When you `git push`, GitHub sends a POST request to Jenkins via ngrok. The build starts within seconds.

2. **SCM Polling (`pollSCM('H/5 * * * *')`)** — Backup trigger. Jenkins checks the GitHub repository every 5 minutes for new commits. This catches any pushes that the webhook might miss.

---

## Security

- **Dashboard Authorization**: Anonymous access is disabled. Only authenticated users can view pipelines, trigger builds, or access credentials
- **Secrets Management**: All sensitive data (API keys, passwords, webhook URLs) is stored in Jenkins Credentials — never hardcoded in the `Jenkinsfile`
- **Environment Variables**: The `.env` file is injected at runtime via the `buy01-env` Secret File credential
- **HTTPS**: Nginx handles SSL termination with self-signed certificates

---

## Parameterized Builds (Bonus)

When clicking **Build with Parameters** in Jenkins:

| Parameter | Type | Options | Description |
|-----------|------|---------|-------------|
| `DEPLOY_ENV` | Choice | production, staging, development | Target deployment environment |
| `CLEAR_CACHE` | Boolean | true/false | Prune Docker cache before building |

---

## Prerequisites

- **Docker** and **Docker Compose** installed
- **Git** installed
- **Node.js** (for local frontend development)
- A **Discord server** with a webhook URL (for notifications)
- A **GitHub account** with this repository

---

## Quick Start

### 1. Clone the Repository

```bash
git clone https://github.com/fahdaguenouz/mr-jenk.git
cd mr-jenk
```

### 2. Set Up Environment Variables

Create a `.env` file in the project root with the following variables:

```env
DB_USER=admin
DB_PASSWORD=adminpassword
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_API_KEY=your_api_key
CLOUDINARY_API_SECRET=your_api_secret
JWT_PRIVATE_KEY=your_rsa_private_key_base64
JWT_PUBLIC_KEY=your_rsa_public_key_base64
```

### 3. Generate SSL Certificates

```bash
mkdir -p certs
openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
  -keyout certs/key.pem -out certs/cert.pem \
  -subj "/CN=localhost"
```

### 4. Start Jenkins

```bash
docker compose up -d --build
```

Jenkins will be available at **http://localhost:9090**

### 5. Start the Application

Build the frontend first, because Nginx serves the built files:

```bash
(cd frontend && npm install && npm run build)
docker compose -f docker-compose.app.yml -p buy01 --env-file .env up -d --build
```

The frontend is available at **https://localhost:4200** and the API at **https://localhost**.

### 6. Update the Frontend After a Change

```bash
(cd frontend && npm run build)
docker compose -f docker-compose.app.yml -p buy01 --env-file .env up -d --build --no-deps nginx
```

### 7. Expose Jenkins with ngrok (for GitHub Webhooks)

```bash
ngrok http 9090
```

Copy the public URL and add `/github-webhook/` at the end when configuring the GitHub webhook.

---

## Jenkins Setup & Configuration

### Access Jenkins

- **URL**: http://localhost:9090
- **Username**: `admin`
- **Password**: `admin`

The setup wizard is disabled. Jenkins comes pre-configured with:
- JDK 21, Node.js 22, Docker CLI, Chromium
- Blue Ocean, Git, Pipeline, JUnit, NodeJS, Credentials, Dark Theme plugins

### Credentials, SonarQube and Pipeline Job

`jenkins-init/jenkins.yaml` creates all of these when Jenkins starts. The secrets come from `.env`, which is never committed:

| Jenkins item | Source in `.env` |
|---|---|
| Credential `buy01-env` | the whole `.env` file |
| Credential `discord-webhook-url` | `DISCORD_WEBHOOK_URL` |
| Credential `sonar-token` | `SONAR_TOKEN` |
| SonarQube server `SonarQube` | uses `sonar-token` |
| Job `buy01-pipeline` | this repository, branch `main` |

After changing `.env`, run `docker compose up -d --force-recreate jenkins`.

### Set Up SonarQube

The backend and frontend are analyzed as one project, `buy-01` (see `sonar-project.properties`).

1. Open http://localhost:9000 and log in
2. Create a **local project** with the key `buy-01`
3. Set the project to **Private** (Project Settings -> Permissions)
4. Generate a token in **My Account** -> **Security** and save it as `SONAR_TOKEN` in `.env`
5. Recreate Jenkins with the command above

The pipeline fails before deployment when the Quality Gate fails. The `buy-01` gate adds these overall conditions to the default "Sonar way" conditions on new code: security, reliability and maintainability rated A, and at least 25% coverage.

A scheduled build tests and scans the project every Monday without deploying it.

### Code Review

Changes to `main` go through a pull request that another team member approves.

### Test Reports

Each Jenkins build has a **Test Result** page with the backend (JUnit) and frontend (Karma) tests.

### Memory Limits

Every container has a `mem_limit`, and Jenkins builds the Docker images one at a time. Containers do not start at boot, so start them with `docker compose up -d` and the command from step 5.

### Set Up GitHub Webhook

Since Jenkins runs locally, use **ngrok** to expose it to GitHub:

1. Start ngrok: `ngrok http 9090`
2. Go to **GitHub repo** -> **Settings** -> **Webhooks** -> **Add webhook**
3. **Payload URL**: `https://YOUR_NGROK_URL/github-webhook/`
4. **Content type**: `application/json`
5. **Events**: Select **Just the push event**
6. Click **Add webhook**

Now every `git push` will instantly trigger the Jenkins pipeline.

---

## Project Structure

```
mr-jenk/
├── backend/
│   ├── jwt-common/          # Shared JWT library (RS256)
│   ├── discovery-server/    # Eureka service registry
│   ├── api-gateway/         # Spring Cloud Gateway
│   ├── user-service/        # User management
│   ├── product-service/     # Product management
│   └── media-service/       # Image management (Cloudinary)
├── frontend/                # Angular 19 app
├── certs/                   # SSL certificates
├── jenkins-init/            # Groovy init scripts (admin user, tools config)
├── Dockerfile               # Jenkins image (JDK 21 + Docker CLI + Chromium)
├── docker-compose.yml       # Jenkins container
├── docker-compose.app.yml   # Application services
├── Jenkinsfile              # CI/CD pipeline definition
├── nginx.conf               # Reverse proxy config
└── .env                     # Environment variables (not committed)
```

---

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Jenkins shows 404 on root | Remove `--prefix` from `JENKINS_OPTS` in docker-compose.yml |
| `jwt-common` not found during build | Ensure the "Build Shared Library" stage runs before microservices |
| Frontend tests fail with "Chrome not found" | Verify `CHROME_BIN=/usr/bin/chromium` is set in the Dockerfile |
| Webhook returns 403 | Use ngrok instead of localtunnel (splash page blocks webhooks) |
| Docker permission denied in deploy | Add `group_add: ["DOCKER_GID"]` in docker-compose.yml |
| Kafka `NodeExistsException` | Restart zookeeper first, then kafka |
| Backend tests fail with connection errors | Tests exclude `*ApplicationTests` to avoid needing live MongoDB/Kafka |
