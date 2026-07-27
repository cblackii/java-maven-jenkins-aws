def call(Map config = [:]) {
    def appName = config.appName ?: 'java-maven-app'
    def appDirectory = config.appDirectory ?: 'app'

    pipeline {
        agent any

        options {
            timestamps()
            disableConcurrentBuilds()
            buildDiscarder(logRotator(numToKeepStr: '20'))
        }

        parameters {
            booleanParam(
                name: 'BUILD_DOCKER_IMAGE',
                defaultValue: false,
                description: 'Build the Docker image after the Maven build'
            )
        }

        tools {
            maven 'maven-3.9'
        }

        environment {
            APP_NAME = "${appName}"
            APP_DIRECTORY = "${appDirectory}"
            IMAGE_TAG = "${env.BUILD_NUMBER}"
        }

        stages {
            stage('Checkout') {
                steps {
                    checkout scm
                }
            }

            stage('Verify Environment') {
                steps {
                    sh '''
                        set -eu
                        java -version
                        mvn -version
                    '''
                }
            }

            stage('Build and Test') {
                steps {
                    dir(appDirectory) {
                        sh 'mvn --batch-mode clean verify'
                    }
                }
            }

            stage('Build Docker Image') {
                when {
                    expression {
                        params.BUILD_DOCKER_IMAGE
                    }
                }
                steps {
                    sh '''
                        set -eu
                        docker build \
                          --tag "${APP_NAME}:${IMAGE_TAG}" \
                          --tag "${APP_NAME}:latest" \
                        "${APP_DIRECTORY}"
                    '''
                }
            }

            stage('Smoke Test Docker Image') {
                when {
                    expression {
                        params.BUILD_DOCKER_IMAGE
                    }
                }
                steps {
                    sh '''
                        set -eu

                        test_container="${APP_NAME}-smoke-${BUILD_NUMBER}"

                        cleanup() {
                          docker rm --force "${test_container}" >/dev/null 2>&1 || true
                        }
                        trap cleanup EXIT

                        cleanup
                        docker run \
                          --detach \
                          --name "${test_container}" \
                          "${APP_NAME}:${IMAGE_TAG}"

                        attempt=1
                        while [ "${attempt}" -le 15 ]; do
                          if response="$(
                            docker run \
                              --rm \
                              --network "container:${test_container}" \
                              curlimages/curl:8.12.1 \
                              --fail \
                              --silent \
                              http://127.0.0.1:8080/health 2>/dev/null
                          )"; then
                            printf '%s\\n' "${response}"
                            test "${response}" = '{"status":"UP"}'
                            exit 0
                          fi

                          attempt=$((attempt + 1))
                          sleep 2
                        done

                        echo "Container health check failed." >&2
                        docker logs "${test_container}" >&2
                        exit 1
                    '''
                }
            }
        }

        post {
            always {
                junit allowEmptyResults: true, testResults: "${appDirectory}/target/surefire-reports/*.xml"
                archiveArtifacts allowEmptyArchive: true, artifacts: "${appDirectory}/target/*.jar", fingerprint: true
            }
            success {
                echo "Build completed: ${appName}:${env.BUILD_NUMBER}"
            }
            failure {
                echo "Build failed. Start with the first failed stage above."
            }
        }
    }
}
