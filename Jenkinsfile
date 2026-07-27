library(
    identifier: 'java-maven-shared-library@main',
    retriever: modernSCM([
        $class: 'GitSCMSource',
        remote: 'https://github.com/cblackii/java-maven-jenkins-aws.git',
        credentialsId: 'github-credentials'
    ])
)

ciPipeline(
    appName: 'java-maven-app',
    appDirectory: 'app'
)
