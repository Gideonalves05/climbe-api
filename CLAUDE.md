# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Run the application (starts MySQL via Docker Compose automatically)
./mvnw spring-boot:run

# Build
./mvnw clean package

# Run all tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=ClassName

# Run a single test method
./mvnw test -Dtest=ClassName#methodName
```

## Stack

- **Java 21**, **Spring Boot 4.0.6**, Maven
- **Spring MVC** (`spring-boot-starter-webmvc`) for REST endpoints
- **Spring Security + OAuth2 Client** for authentication
- **MySQL** (Docker Compose, port 3306) — started automatically by `spring-boot-docker-compose` when running locally
- **SpringDoc OpenAPI 3.0.2** — Swagger UI available at `/swagger-ui.html` when running

## Architecture

Base package: `com.climbe.api`

The project is a REST API scaffold. No controllers, services, or repositories exist yet — the application boots and loads the Spring context, but has no implemented endpoints.

Spring Boot's Docker Compose integration (`spring-boot-docker-compose`) automatically starts/stops the MySQL container defined in `compose.yaml` during `spring-boot:run`. The database is named `mydatabase`, user `myuser`.

Security is configured via Spring Security with OAuth2 client support. Any new security configuration should be added as a `SecurityFilterChain` bean (Spring Boot 4.x uses component-based security config, not `WebSecurityConfigurerAdapter`).