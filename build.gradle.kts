import net.ltgt.gradle.errorprone.errorprone
import net.ltgt.gradle.errorprone.CheckSeverity

val mockitoAgent = configurations.create("mockitoAgent")

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.liquibase:liquibase-core:5.0.5")
    }
}

plugins {
    java
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.liquibase)
    alias(libs.plugins.freefair.lombok)
    alias(libs.plugins.errorprone)
    alias(libs.plugins.spotless)
    alias(libs.plugins.pitest)
}

group = "com.karolsol"
val basePackage = "com.karolsol.nabu"
version = "0.0.1-SNAPSHOT"

val mapstructVersion = "1.6.3"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.modulith:spring-modulith-bom:2.2.0")
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-hateoas")
    implementation("org.springframework.boot:spring-boot-starter-liquibase")
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.modulith:spring-modulith-starter-core")
    implementation(libs.springdoc.openapi.webmvc.ui)
    implementation(libs.mapstruct)

    implementation(libs.jspecify)

    errorprone(libs.errorprone.core)
    errorprone(libs.nullaway)

    runtimeOnly("org.postgresql:postgresql")

    annotationProcessor(libs.lombok.mapstruct.binding)
    annotationProcessor(libs.mapstruct.processor)

    testAnnotationProcessor(libs.lombok.mapstruct.binding)
    testAnnotationProcessor(libs.mapstruct.processor)

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
    testImplementation(libs.archunit.junit5)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    developmentOnly("org.springframework.boot:spring-boot-devtools")

    mockitoAgent("org.mockito:mockito-core") { isTransitive = false }

    val liquibaseRuntime = configurations.getByName("liquibaseRuntime")
    liquibaseRuntime(libs.picocli)
    liquibaseRuntime(libs.liquibase.hibernate)
    liquibaseRuntime(sourceSets.main.get().output)
}

liquibase {
    activities.register("main") {
        arguments = mapOf(
            "changelogFile" to "src/main/resources/db/changelog/db.changelog-master.yaml",
            "url" to "jdbc:postgresql://localhost:5432/nabu",
            "username" to "admin",
            "password" to "password",
            "driver" to "org.postgresql.Driver",
            "referenceUrl" to "hibernate:spring:com.karolsol.nabu?dialect=org.hibernate.dialect.PostgreSQLDialect",
            "referenceDriver" to "liquibase.ext.hibernate.database.connection.HibernateDriver"
        )
    }
    runList = "main"
}

spotless {
    java {
        googleJavaFormat("1.30.0")
        removeUnusedImports()
        target("src/**/*.java")
    }
}

pitest {
    addJUnitPlatformLauncher.set(false)
    junit5PluginVersion.set(libs.versions.pitest.junit5)
    val module = project.findProperty("pitModule")
    targetClasses.set(setOf(if (module != null) "$basePackage.$module.*" else "$basePackage.*"))

    excludedTestClasses.set(setOf("*ModularityTests", "*ModulithTests"))
    excludedClasses.set(setOf("*Application", "*Config", "*Configuration", "*Dto", "*MapperImpl", "*Entity"))
    avoidCallsTo.set(setOf("org.slf4j"))

    threads.set(Runtime.getRuntime().availableProcessors())
    enableDefaultIncrementalAnalysis.set(true)
    timestampedReports.set(false)
    outputFormats.set(setOf("HTML"))
    mutationThreshold.set(70)
}

configurations.named("liquibaseRuntime") {
    extendsFrom(configurations.runtimeClasspath.get())
}

tasks.withType<Test> {
    useJUnitPlatform()
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-javaagent:${mockitoAgent.asPath}")
    })
}

tasks.withType<JavaCompile> {
    options.compilerArgs.addAll(
        listOf(
	       // Add @Component to generated mappers without adding componentModel = "spring" in every mapper
            "-Amapstruct.defaultComponentModel=spring",
            // Fail compilation if a mapping is missing
            "-Amapstruct.unmappedTargetPolicy=ERROR"
        )
    )

    // Fail compliation on all javac warning
    options.compilerArgs.add("-Werror")

    options.errorprone {
        check("NullAway", CheckSeverity.ERROR)
        option("NullAway:AnnotatedPackages", "com.karolsol")
        option("NullAway:JSpecifyMode", "true")

        // Ignore generated code (MapStruct, Lombok, etc.) to avoid false positives
        disableWarningsInGeneratedCode = true
        excludedPaths = ".*/build/generated/.*"
    }
}

// Disable NullAway for test code, as it is not necessary to enforce nullability checks in tests, and it don't like mockito-generated code
tasks.named<JavaCompile>("compileTestJava") {
    options.errorprone.disable("NullAway")
}

