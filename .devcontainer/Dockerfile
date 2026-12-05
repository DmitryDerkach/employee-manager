# 2026: GitHub Codespaces image: JDK 17 (compiles the Java 8 code with release 8 semantics of the pom) + Chromium
# for the Selenide UI tests.
FROM mcr.microsoft.com/devcontainers/java:1-17-bookworm
# The image lists the Yarn apt repository without its signing key (NO_PUBKEY 62D54FD4003F6525): every
# "apt-get update" fails, and so does the docker-in-docker feature. Yarn is not needed - remove its repository.
RUN rm -f /etc/apt/sources.list.d/yarn.list \
    && apt-get update \
    && apt-get install -y --no-install-recommends chromium chromium-driver \
    && rm -rf /var/lib/apt/lists/*
# run.sh passes these to Selenide (-Dselenide.browserBinary, -Dwebdriver.chrome.driver)
ENV CHROME_BIN=/usr/bin/chromium \
    CHROMEDRIVER=/usr/bin/chromedriver
