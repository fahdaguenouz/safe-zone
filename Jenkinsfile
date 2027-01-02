pipeline {
    agent any

    parameters {
        choice(
            name: 'DEPLOY_ENV',
            choices: ['production', 'staging', 'development'],
            description: 'Select the target deployment environment'
        )
        booleanParam(
            name: 'CLEAR_CACHE',
            defaultValue: false,
            description: 'Check this to aggressively prune Docker cache before building'
        )
    }

    triggers {
        githubPush()
        pollSCM('H/5 * * * *')
        cron('H 12 * * 1')
    }

    tools {
        jdk 'JDK-21'
        nodejs 'NodeJS-22'
    }

    environment {
        COMPOSE_PROJECT_NAME = 'buy01'
        ENV_CREDENTIALS_ID = 'buy01-env'
        NODE_OPTIONS = '--max-old-space-size=1024'
        SONAR_SCANNER_JAVA_OPTS = '-Xmx512m'
        JACOCO = 'org.jacoco:jacoco-maven-plugin:0.8.13'
    }

    stages {
        stage('Checkout Code') {
            steps {
                checkout scm
                echo '✅ Source code fetched successfully!'
            }
        }

        stage('Backend: Build Shared Library') {
            steps {
                dir('backend/jwt-common') {
                    echo '⚙️ Building jwt-common shared library...'
                    sh 'chmod +x mvnw'
                    sh './mvnw clean install -DskipTests'
                }
            }
        }

        stage('Backend: Build Microservices') {
            steps {
                script {
                    def services = ["discovery-server", "api-gateway", "user-service", "product-service", "media-service"]

                    for (String service : services) {
                        echo "⚙️ Processing backend/${service}..."

                        dir("backend/${service}") {
                            sh 'chmod +x mvnw'
                            sh './mvnw clean package -DskipTests'
                        }
                    }
                }
            }
        }

        stage('Backend: Run Tests') {
            steps {
                script {
                    def services = ["api-gateway", "user-service", "product-service", "media-service"]

                    for (String service : services) {
                        echo "🧪 Testing backend/${service}..."

                        dir("backend/${service}") {
                            sh './mvnw ${JACOCO}:prepare-agent test ${JACOCO}:report -Dtest="!*ApplicationTests"'
                        }
                    }
                }
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'backend/*/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Frontend: Build Angular') {
            steps {
                dir('frontend') {
                    echo '📦 Building Angular Frontend...'
                    sh 'npm install'
                    sh 'npm run build'
                }
            }
        }

        stage('Frontend: Run Tests') {
            steps {
                dir('frontend') {
                    echo '🧪 Running Angular unit tests...'
                    sh 'npx ng test --watch=false --code-coverage --browsers=ChromeHeadlessNoSandbox'
                    // Karma writes paths relative to frontend/, SonarQube reads them from the repo root
                    sh "sed -i 's#^SF:#SF:frontend/#' coverage/frontend/lcov.info"
                }
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'frontend/test-results/*.xml'
                }
            }
        }

        stage('SonarQube: Analysis & Quality Gate') {
            steps {
                withSonarQubeEnv('SonarQube') {
                    echo '🔍 Analyzing backend and frontend, then waiting for the Quality Gate...'
                    sh 'sonar-scanner -Dsonar.qualitygate.wait=true -Dsonar.qualitygate.timeout=600'
                }
            }
        }

        stage('Deploy') {
            // The weekly scheduled run only tests and scans
            when { not { triggeredBy 'TimerTrigger' } }
            steps {
                script {
                    echo "🚀 Starting ${params.DEPLOY_ENV} deployment via Docker Compose..."

                    withCredentials([file(credentialsId: "${ENV_CREDENTIALS_ID}", variable: 'ENV_FILE')]) {
                        try {
                            sh '''
                                set +x
                                docker compose version
                                docker compose -f docker-compose.app.yml -p "$COMPOSE_PROJECT_NAME" --env-file "$ENV_FILE" down --remove-orphans || true
                                for c in buy01-mongodb buy01-zookeeper buy01-kafka buy01-discovery-service buy01-api-gateway-service buy01-user-service buy01-product-service buy01-media-service buy01-nginx; do
                                    docker rm -f "$c" 2>/dev/null || true
                                done
                            '''

                            if (params.CLEAR_CACHE) {
                                echo '🧹 CLEAR_CACHE enabled: pruning Docker build cache...'
                                sh '''
                                    set +e
                                    docker builder prune -af
                                    docker image prune -af
                                    docker container prune -f
                                    set -e
                                '''
                            }

                            sh '''
                                set +x
                                # One image at a time: building all of them together exhausts the RAM
                                for s in discovery-service api-gateway user-service product-service media-service nginx; do
                                    docker compose -f docker-compose.app.yml -p "$COMPOSE_PROJECT_NAME" --env-file "$ENV_FILE" build "$s"
                                done
                                docker compose -f docker-compose.app.yml -p "$COMPOSE_PROJECT_NAME" --env-file "$ENV_FILE" up -d
                            '''

                            echo '⏳ Waiting for services to initialize...'
                            sleep(time: 30, unit: 'SECONDS')

                            sh '''
                                docker ps --format '{{.Names}}' | grep '^buy01-discovery-service$'
                                docker ps --format '{{.Names}}' | grep '^buy01-api-gateway-service$'
                                docker ps --format '{{.Names}}' | grep '^buy01-user-service$'
                                docker ps --format '{{.Names}}' | grep '^buy01-product-service$'
                                docker ps --format '{{.Names}}' | grep '^buy01-media-service$'
                                docker ps --format '{{.Names}}' | grep '^buy01-mongodb$'
                                docker ps --format '{{.Names}}' | grep '^buy01-kafka$'
                                docker ps --format '{{.Names}}' | grep '^buy01-nginx$'
                                # The frontend must really answer, not only have a running container
                                docker exec buy01-nginx curl -fsSk https://localhost:4200/ | grep -q '<app-root'
                            '''

                            echo '✅ Deployment Successful and Healthy!'
                        } catch (Exception e) {
                            echo '🚨 DEPLOYMENT OR HEALTH CHECK FAILED! INITIATING ROLLBACK...'

                            sh '''
                                set +x
                                docker compose -f docker-compose.app.yml -p "$COMPOSE_PROJECT_NAME" --env-file "$ENV_FILE" down || true
                            '''

                            error('Deployment failed and was rolled back.')
                        }
                    }
                }
            }
        }
    }

    post {
        success {
            echo '🎉 SUCCESS: All microservices and frontend built and deployed perfectly!'

            script {
                try {
                    withCredentials([string(credentialsId: 'discord-webhook-url', variable: 'DISCORD_WEBHOOK')]) {
                        sh '''
                            set +x
                            curl -s -H "Content-Type: application/json" \
                            -X POST \
                            -d '{"content": "✅ **SUCCESS:** buy-01 Pipeline Build #'"$BUILD_NUMBER"' completed successfully! 🎉"}' \
                            "$DISCORD_WEBHOOK" || true
                        '''
                    }
                } catch (Exception e) {
                    echo "Discord notification skipped: ${e.message}"
                }
            }
        }

        failure {
            echo '❌ FAILURE: A build or deployment failed. Check the Jenkins console output.'

            script {
                try {
                    withCredentials([string(credentialsId: 'discord-webhook-url', variable: 'DISCORD_WEBHOOK')]) {
                        sh '''
                            set +x
                            curl -s -H "Content-Type: application/json" \
                            -X POST \
                            -d '{"content": "🚨 **FAILED:** buy-01 Pipeline Build #'"$BUILD_NUMBER"' failed. Check Jenkins logs."}' \
                            "$DISCORD_WEBHOOK" || true
                        '''
                    }
                } catch (Exception e) {
                    echo "Discord notification skipped: ${e.message}"
                }
            }
        }
    }
}
