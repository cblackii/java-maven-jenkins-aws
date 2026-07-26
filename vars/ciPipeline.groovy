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
