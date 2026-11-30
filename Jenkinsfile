pipeline {
    agent any

    triggers {
            pollSCM('H/5 * * * *')
    }

    environment {
        ECR_URI = '504034151385.dkr.ecr.ap-northeast-2.amazonaws.com/server-gateway'
    }

    stages {
        stage('Test') {
            steps {
                sh 'sh ./gradlew --no-daemon test'
            }
        }

        stage('Build image') {
            steps {
                script {
                    def commit = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim()
                    env.IMAGE = "${env.ECR_URI}:${commit}-${env.BUILD_NUMBER}"
                }
                sh 'docker build -t "$IMAGE" .'
            }
        }

        stage('Push to ECR') {
            steps {
                sh '''
                    set -eu
                    registry="${ECR_URI%%/*}"
                    region="$(echo "$registry" | cut -d. -f4)"

                    export DOCKER_CONFIG="$(mktemp -d)"
                    trap 'rm -rf "$DOCKER_CONFIG"' EXIT

                    aws ecr get-login-password --region "$region" |
                        docker login --username AWS --password-stdin "$registry"
                    docker push "$IMAGE"
                '''
            }
        }
    }
}