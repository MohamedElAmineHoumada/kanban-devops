pipeline {
  agent any
  environment {
    TAG = "${env.BUILD_NUMBER}"
  }
  stages {
    stage('Checkout') {
      steps { checkout scm }
    }
    stage('Tests Maven') {
      steps {
        sh '''
          docker run --rm --volumes-from jenkins \
            -w "$WORKSPACE/backend" \
            maven:3.9-eclipse-temurin-17 mvn -B test
        '''
      }
    }
    stage('Build images') {
      steps {
        sh 'docker build -t kanban-api:$TAG -t kanban-api:latest backend'
        sh 'docker build -t kanban-web:$TAG -t kanban-web:latest frontend'
      }
    }
  }
  post {
    success { echo "Images kanban-api:${TAG} et kanban-web:${TAG} construites" }
  }
}