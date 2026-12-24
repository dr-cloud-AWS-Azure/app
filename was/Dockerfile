# syntax=docker/dockerfile:1

ARG BUILD_DIR=workspace
ARG APP_NAME=petclinic

# ==============================================
# STAGE 01: build (JDK)
# ==============================================
FROM maven:3.9-eclipse-temurin-21 AS build
ARG BUILD_DIR

WORKDIR /${BUILD_DIR}

# [의존성 해결] 의존성 목록(pom.xml)이 바뀔 때만 다시 실행된다
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 mvn -B dependency:go-offline

# [애플리케이션 빌드] 소스가 바뀌면 이 단계부터 다시 실행된다
COPY src ./src/
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package

# ==============================================
# STAGE 02: extract (JRE)
# ==============================================
FROM eclipse-temurin:21-jre AS extract
ARG BUILD_DIR
ARG APP_NAME

WORKDIR /${BUILD_DIR}

# [layered jar 추출] 빌드 스테이지의 jar 파일을 레이어별 디렉터리로 나눈다
COPY --from=build /${BUILD_DIR}/target/${APP_NAME}.jar ./app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination extracted

# ==============================================
# STAGE 03: runtime (JRE)
# ==============================================
FROM eclipse-temurin:21-jre AS runtime
ARG BUILD_DIR
ARG APP_NAME

WORKDIR /${APP_NAME}

# [layered jar 복사] 자주 바뀌지 않는 레이어부터 복사한다
COPY --from=extract /${BUILD_DIR}/extracted/dependencies/ ./
COPY --from=extract /${BUILD_DIR}/extracted/spring-boot-loader/ ./
COPY --from=extract /${BUILD_DIR}/extracted/snapshot-dependencies/ ./
COPY --from=extract /${BUILD_DIR}/extracted/application/ ./

# [JVM 실행 옵션]
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"

# [비root 사용자] 고정 UID · GID 로 사용자를 만든다
RUN groupadd -r -g 10001 petclinic && useradd -r -u 10001 -g petclinic petclinic

# DB 접속 정보(SPRING_DATASOURCE_URL · USERNAME · PASSWORD)는 이미지에 넣지 않는다. 실행할 때 주입한다

USER 10001:10001
EXPOSE 8080

CMD ["java", "-jar", "app.jar"]
