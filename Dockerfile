# Use the official Clojure image with Lein pre-installed as the base image
FROM clojure:temurin-21-lein-trixie-slim AS builder

# Create and set the working directory
RUN mkdir -p /usr/src/app
WORKDIR /usr/src/app

# Copy the project files into the Docker image
COPY project.clj .

# Resolve dependencies
RUN lein deps

COPY . .

# Build the application
RUN lein uberjar

FROM gcr.io/distroless/java21-debian12

WORKDIR /app
COPY --from=builder /usr/src/app/target/uberjar/clojure-ext-proc-*-standalone.jar app.jar

CMD ["app.jar"]
