FROM jenkins/jenkins:lts-jdk21

USER root

# Install required tools: docker CLI + Chromium for Angular tests + SonarScanner
RUN apt-get update && apt-get install -y lsb-release curl chromium unzip \
    && curl -fsSLo /usr/share/keyrings/docker-archive-keyring.asc \
    https://download.docker.com/linux/debian/gpg \
    && echo "deb [arch=$(dpkg --print-architecture) \
    signed-by=/usr/share/keyrings/docker-archive-keyring.asc] \
    https://download.docker.com/linux/debian \
    $(lsb_release -cs) stable" > /etc/apt/sources.list.d/docker.list \
    && apt-get update && apt-get install -y docker-ce-cli \
    && curl -sSLo /tmp/sonar-scanner.zip https://binaries.sonarsource.com/Distribution/sonar-scanner-cli/sonar-scanner-cli-5.0.1.3006-linux.zip \
    && unzip -q /tmp/sonar-scanner.zip -d /opt/ \
    && rm /tmp/sonar-scanner.zip \
    && ln -s /opt/sonar-scanner-5.0.1.3006-linux/bin/sonar-scanner /usr/local/bin/sonar-scanner \
    && rm -rf /var/lib/apt/lists/*

ENV CHROME_BIN=/usr/bin/chromium

USER jenkins

# Skip setup wizard
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false"

# Install essential plugins
RUN jenkins-plugin-cli --plugins \
    git \
    workflow-aggregator \
    pipeline-stage-view \
    blueocean \
    docker-workflow \
    docker-compose-build-step \
    credentials \
    credentials-binding \
    mailer \
    junit \
    nodejs \
    configuration-as-code \
    job-dsl \
    pipeline-utility-steps \
    timestamper \
    ws-cleanup \
    dark-theme \
    sonar

# Init scripts run on every startup
COPY jenkins-init/create-admin.groovy /usr/share/jenkins/ref/init.groovy.d/create-admin.groovy
COPY jenkins-init/configure-tools.groovy /usr/share/jenkins/ref/init.groovy.d/configure-tools.groovy
