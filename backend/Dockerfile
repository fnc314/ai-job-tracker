FROM eclipse-temurin:21-jre-noble

ENV DEBIAN_FRONTEND=noninteractive

# Use GCE us-east1 Ubuntu mirror for reliable Cloud Build egress and install lightweight TeX Live
RUN sed -i 's|http://archive.ubuntu.com/ubuntu|http://us-east1.gce.archive.ubuntu.com/ubuntu|g' /etc/apt/sources.list.d/ubuntu.sources && \
    apt-get update && apt-get install -y --no-install-recommends \
    texlive-latex-base \
    texlive-latex-extra \
    texlive-fonts-recommended \
    texlive-xetex \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY service/build/install/service /app

ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["/app/bin/service"]
