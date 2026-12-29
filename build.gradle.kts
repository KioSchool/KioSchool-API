import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("org.springframework.boot") version "3.1.5"
    id("io.spring.dependency-management") version "1.1.3"
    id("org.jetbrains.kotlin.plugin.jpa") version "1.5.21"
    kotlin("jvm") version "1.9.22"
    kotlin("plugin.spring") version "1.9.22"
    kotlin("kapt") version "1.7.20"
    id("org.jetbrains.kotlinx.kover") version "0.7.6"
}

allOpen {
    annotations(
        "jakarta.persistence.Entity",
        "jakarta.persistence.MappedSuperclass",
        "jakarta.persistence.Embeddable",
        "org.springframework.stereotype.Component",
        "org.springframework.transaction.annotation.Transactional",
        "org.springframework.cache.annotation.Cacheable",
        "org.springframework.validation.annotation.Validated"
    )
}


group = "com.kioschool"

java {
    sourceCompatibility = JavaVersion.VERSION_17
}

kotlin {
    // Gradle을 어떤 자바로 띄우든(IntelliJ 17, 터미널 21) 컴파일은 늘 17로 한다.
    // 없으면 둘이 번갈아 빌드할 때마다 바뀐 코드가 없어도 전체를 다시 컴파일한다
    jvmToolchain(17)
}

dependencyManagement {
    imports {
        // GCP 복구 (오라클 전환 후 Cloud Logging 연동)
        mavenBom("com.google.cloud:spring-cloud-gcp-dependencies:4.8.4")
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // GCP Cloud Logging 복구
    implementation("com.google.cloud:spring-cloud-gcp-starter-logging")
    implementation("com.google.cloud:spring-cloud-gcp-starter-trace")
    implementation("com.google.cloud:spring-cloud-gcp-starter-metrics")
    implementation("io.micrometer:micrometer-registry-prometheus")
    implementation("net.ttddyy.observation:datasource-micrometer-spring-boot:1.0.3")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-aop")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor")
    implementation("net.logstash.logback:logstash-logback-encoder:7.4")
    implementation("io.awspring.cloud:spring-cloud-starter-aws:2.4.2")
    implementation("com.amazonaws:aws-java-sdk-s3:1.12.595")
    implementation("io.jsonwebtoken:jjwt-api:0.11.5")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-hibernate5-jakarta")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
    implementation("org.liquibase:liquibase-core:4.24.0")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.2.0")
    implementation("io.github.openfeign.querydsl:querydsl-jpa:6.10.1")
    implementation("org.jsoup:jsoup:1.17.2")
    implementation("com.squareup.okhttp3:okhttp:4.10.0")
    // 메뉴 이름을 종류로 묶을 때 Claude를 부른다
    implementation("com.anthropic:anthropic-java:3.24.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-jackson:2.9.0")
    kapt("io.github.openfeign.querydsl:querydsl-apt:6.10.1:jakarta")
    kapt("jakarta.annotation:jakarta.annotation-api")
    kapt("jakarta.persistence:jakarta.persistence-api")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.11.5")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.11.5")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("io.kotest:kotest-runner-junit5-jvm:5.8.0")
    testImplementation("io.kotest:kotest-assertions-core-jvm:5.8.0")
    testImplementation("io.kotest:kotest-assertions-json-jvm:5.8.0")
    testImplementation("io.mockk:mockk:1.13.9")
    testImplementation("com.h2database:h2")
    implementation("com.sksamuel.scrimage:scrimage-core:4.3.0")
    implementation("com.sksamuel.scrimage:scrimage-webp:4.3.0")
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        freeCompilerArgs += "-Xjsr305=strict"
        jvmTarget = "17"
    }
}

// 테스트 코드에는 QueryDSL이 만들 코드가 없어서 생성 단계를 건너뛴다
tasks.matching { it.name == "kaptGenerateStubsTestKotlin" || it.name == "kaptTestKotlin" }.configureEach {
    enabled = false
}

tasks.withType<Test> {
    useJUnitPlatform()
    // Kotest가 시작할 때 클래스패스 전체를 훑지 않게 한다. 전역 설정(AbstractProjectConfig)이나 @AutoScan을 쓰게 되면 지운다
    systemProperty("kotest.framework.classpath.scanning.config.disable", "true")
    systemProperty("kotest.framework.classpath.scanning.autoscan.disable", "true")
    // GitHub Actions처럼 코어가 적은 곳에서는 JIT 최적화를 가볍게 하는 편이 빠르다
    if (System.getenv("CI") != null) jvmArgs("-XX:TieredStopAtLevel=1")

    afterTest(KotlinClosure2<TestDescriptor, TestResult, Unit>({ desc, result ->
        logger.quiet("[${desc.name}] with result: ${result.resultType}")
    }))
}