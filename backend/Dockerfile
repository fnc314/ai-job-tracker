FROM eclipse-temurin:21-jre-noble

ENV DEBIAN_FRONTEND=noninteractive
ARG TYPST_VERSION=0.13.0

# Use GCE us-east1 Ubuntu mirror for reliable Cloud Build egress; install Typst binary + clean sans-serif fonts
RUN sed -i 's|http://archive.ubuntu.com/ubuntu|http://us-east1.gce.archive.ubuntu.com/ubuntu|g' /etc/apt/sources.list.d/ubuntu.sources && \
    apt-get update && apt-get install -y --no-install-recommends \
    ca-certificates \
    curl \
    fontconfig \
    fonts-dejavu-core \
    fonts-liberation \
    xz-utils \
    && curl -fsSL "https://github.com/typst/typst/releases/download/v${TYPST_VERSION}/typst-x86_64-unknown-linux-musl.tar.xz" \
      | tar -xJ --strip-components=1 -C /usr/local/bin typst-x86_64-unknown-linux-musl/typst \
    && chmod +x /usr/local/bin/typst \
    && fc-cache -f \
    && apt-get purge -y --auto-remove curl xz-utils \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY service/build/install/service /app

ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["/app/bin/service"]
