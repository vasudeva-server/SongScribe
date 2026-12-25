plugins {
    `java-library`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    api(libs.flatlaf)
    compileOnly(libs.jspecify)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
