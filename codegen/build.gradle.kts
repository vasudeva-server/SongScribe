plugins {
    java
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
    implementation(project(":lookandfeel"))
    compileOnly(libs.jspecify)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
