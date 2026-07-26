def call(Closure configuration = {}) {
    def config = [
        appName: 'java-maven-app'
    ]

    configuration.resolveStrategy = Closure.DELEGATE_FIRST
    configuration.delegate = config
    configuration()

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
            maven 'Maven'
        }

        environment {
            APP_NAME = "${config.appName}"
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
                    sh 'mvn --batch-mode clean verify'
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
                          .
                    '''
                }
            }
        }

        post {
            always {
                junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml'
                archiveArtifacts allowEmptyArchive: true, artifacts: 'target/*.jar', fingerprint: true
            }
            success {
                echo "Build completed: ${config.appName}:${env.BUILD_NUMBER}"
            }
            failure {
                echo "Build failed. Start with the first failed stage above."
            }
        }
    }
}
