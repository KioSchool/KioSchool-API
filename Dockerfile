FROM amazoncorretto:17
ARG JAR_FILE=build/libs/KioSchool-API.jar
COPY ${JAR_FILE} app.jar
# jar를 풀어서 실행하지 않는다 — 리소스 경로가 BOOT-INF/classes/db/changelog/…로 바뀌어
# Liquibase가 이미 적용한 변경을 새것으로 보고 다시 실행하다가 앱이 뜨지 않는다 (2026-12-26 dev)
ENTRYPOINT ["java","-jar","/app.jar"]
