# Java Maven App with a Jenkins Shared Library

This repository is a small monorepo containing:

1. a Java 17/Maven application under `app/`; and
2. a Jenkins Shared Library containing a reusable Declarative Pipeline.

There is no `script.groovy`, no `load` step, and no separate shared-library
branch. Jenkins loads `vars/ciPipeline.groovy` from the same `main` branch that
contains the application. Keeping the application under `app/` is important:
Jenkins reserves a Shared Library's root-level `src/` directory for library
classes.

## Repository layout

```text
.
├── Jenkinsfile
├── vars/
│   └── ciPipeline.groovy
├── app/
│   ├── src/
│   ├── pom.xml
│   └── Dockerfile
└── README.md
```

## 1. Test locally

Requirements: Java 17 and Maven 3.9 or newer.

```bash
cd app
mvn clean verify
java -jar target/java-maven-app-1.0.0.jar
```

In another terminal:

```bash
curl http://localhost:8080/health
```

Expected response:

```json
{"status":"UP"}
```

## 2. Create the GitHub repository

Create one empty repository with these settings:

- **Owner:** `cblackii`
- **Repository name:** `java-maven-jenkins-aws`
- **Visibility:** Public
- **Initialize this repository:** leave README, `.gitignore`, and license unchecked.

This working directory is already a Git repository. After authenticating GitHub
CLI, create and push the remote with:

```bash
gh repo create java-maven-jenkins-aws --source=. --public --remote=origin --push
```

Use the normal clone URL ending in `.git`. Never use a GitHub `/tree/...` URL.

## 3. Configure Jenkins once

Install these Jenkins plugins:

- Pipeline
- Pipeline: Declarative
- Pipeline: Groovy Libraries
- Git
- JUnit

Then open **Manage Jenkins → Tools**:

- Add Maven.
- Set its name to exactly `maven-3.9`.
- Select a Maven 3.9 release or use an existing Maven installation.
- Ensure the Jenkins agent has Java 17.

No Global Trusted Pipeline Library configuration is required. `Jenkinsfile`
loads the library directly with Jenkins' Modern SCM retriever and the Jenkins
credential ID `github-credentials`. This keeps the project portable between
Jenkins controllers that provide a credential with that ID.

## 4. Create the Jenkins job

Create a **Pipeline** job:

- **Definition:** Pipeline script from SCM
- **SCM:** Git
- **Repository URL:** the same repository clone URL
- **Credentials:** `github-credentials`
- **Branch specifier:** `*/main`
- **Script path:** `Jenkinsfile`

Save the job and select **Build Now**.

The first run checks out the repository, verifies Java and Maven, runs the unit
test, creates the JAR, archives it, and publishes the JUnit result.

## 5. Optional Docker build

Docker is off by default so the first Jenkins build does not fail on an agent
that lacks Docker. To enable it:

1. Install Docker on the Jenkins agent.
2. Give the Jenkins agent permission to use the Docker daemon.
3. Run **Build with Parameters**.
4. Check `BUILD_DOCKER_IMAGE`.

When Docker is enabled, Jenkins builds the image and then starts a temporary
container. A pinned curl container calls `/health` from the application's
network namespace. Jenkins requires the exact `{"status":"UP"}` response and
always removes the temporary application container afterward.

Local Docker test:

```bash
cd app
mvn clean verify
docker build -t java-maven-app:local .
docker run --rm -p 8080:8080 java-maven-app:local
```

## Moving into the AWS module

Keep `Jenkinsfile` unchanged. Add AWS-related options and stages to
`vars/ciPipeline.groovy`, such as:

- authenticate to Amazon ECR;
- tag and push the image;
- update ECS, EKS, or an EC2 deployment.

Store AWS credentials in Jenkins Credentials. Do not put access keys in this
repository or in the Jenkinsfile.
