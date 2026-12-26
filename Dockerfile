# 1단계: jar를 라이브러리와 우리 코드로 나눈다.
# 라이브러리(약 154MB)는 거의 안 바뀌므로 따로 두면 배포마다 우리 코드(약 7MB)만 올리고 받는다.
# 결과가 CPU와 상관없는 파일이라 빌드하는 쪽 CPU로 돌린다(다른 CPU용 이미지를 만들 때도 에뮬레이터가 필요 없다)
FROM --platform=$BUILDPLATFORM amazoncorretto:17 AS extract
ARG JAR_FILE=build/libs/KioSchool-API.jar
WORKDIR /extract
COPY ${JAR_FILE} app.jar
RUN java -Djarmode=layertools -jar app.jar extract

# 2단계: 자주 안 바뀌는 것부터 쌓는다
FROM amazoncorretto:17
WORKDIR /application
COPY --from=extract /extract/dependencies/ ./
COPY --from=extract /extract/spring-boot-loader/ ./
COPY --from=extract /extract/snapshot-dependencies/ ./
COPY --from=extract /extract/application/ ./
ENTRYPOINT ["java", "org.springframework.boot.loader.JarLauncher"]
