pipeline {
    agent any

    options { disableConcurrentBuilds() }

    triggers {
                githubPush()
            }

    environment {
        ECR_URI = '504034151385.dkr.ecr.ap-northeast-2.amazonaws.com/server-gateway'
    }

    stages {
        stage('Test') {
            steps {
                sh '''
                    set -eu
                    set +x
                    export JWT_SECRET="$(openssl rand -base64 32)"
                    sh ./gradlew --no-daemon test
                '''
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

        stage('Update dev image tag') {
            steps {
                dir('infra-repo') {
                                    git branch: 'main',
                                        credentialsId: 'github-infra-write',
                                        poll: false,
                                        changelog: false,
                                        url: 'https://github.com/Hyundai-Parts-Integrated-ERP/infra.git'

                                    withCredentials([gitUsernamePassword(
                                        credentialsId: 'github-infra-write',
                                        gitToolName: 'Default'
                                    )]) {
                                        sh '''
                                            set -eu
                                            tag="${IMAGE##*:}"
                                            file="helm/server-gateway/values-dev.yaml"
                                            git ls-files --error-unmatch "$file" > /dev/null
                                            TAG="$tag" yq -i '.image.tag = strenv(TAG) | .image.tag style="double"' "$file"
                                            git add "$file"

                                            if git diff --cached --quiet; then exit 0; fi

                                            git config --local user.name "Jenkins"
                                            git config --local user.email "jenkins@users.noreply.github.com"
                                            git commit -m "chore: Gateway 개발 이미지 태그를 $tag 로 갱신"

                                            git pull --rebase origin main
                                            git push origin HEAD:main
                                        '''
                                    }
                                }
            }

        }
    }
}
