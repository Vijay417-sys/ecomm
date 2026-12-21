pipeline {
  agent any
  options {
    disableConcurrentBuilds()
    skipDefaultCheckout()
    timeout(time: 45, unit: 'MINUTES')
    buildDiscarder(logRotator(numToKeepStr: '15'))
  }
  triggers { pollSCM('H/5 * * * *') }
  parameters {
    booleanParam(name: 'DEPLOY_STAGING', defaultValue: false,
      description: 'Publish this build to the AWS staging service and bucket')
  }
  environment {
    AWS_REGION = 'ap-south-1'
    AWS_DEFAULT_REGION = 'ap-south-1'
    AWS_PAGER = ''
    REGISTRY = '546788838555.dkr.ecr.ap-south-1.amazonaws.com'
    SITE = 'https://1pqwopgl46.execute-api.ap-south-1.amazonaws.com/staging'
    CLUSTER = 'ecomm-staging-cluster'
    SERVICE = 'ecomm-backend-service'
    BUCKET = 's3://ecomm-staging-frontend-546788838555'
  }
  stages {
    stage('Checkout') {
      steps {
        deleteDir()
        checkout scm
        script {
          env.IMAGE = env.REGISTRY + '/ecomm-backend:' + sh(
            script: 'git rev-parse HEAD', returnStdout: true
          ).trim() + '-' + env.BUILD_NUMBER
        }
      }
    }
    stage('React lint and build') {
      steps {
        dir('test-ecomm') {
          sh '''set -eu
            npm ci --include=dev
            npm run lint
            VITE_API_URL=/staging npm run build -- --base=/staging/
            grep -q '/staging/assets/' dist/index.html
          '''
        }
      }
    }
    stage('Maven verify and Docker build') {
      steps {
        sh 'docker build --platform linux/amd64 --tag "$IMAGE" ecomm-backend'
      }
    }
    stage('Deploy staging') {
      when { expression { params.DEPLOY_STAGING } }
      steps {
        sh 'bash ci/deploy-staging.sh'
      }
    }
  }
  post {
    always {
      script {
        if (env.IMAGE) {
          sh 'docker image rm "$IMAGE" || true'
        }
      }
    }
  }
}
