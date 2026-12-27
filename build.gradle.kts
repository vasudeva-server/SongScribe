import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import net.ltgt.gradle.errorprone.errorprone
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.semver4j.Semver

// generateVersion validates project.version as semver while the build runs, so semver4j
// must be on the build script's own classpath as well as the application's.
buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.semver4j:semver4j:6.0.0")
    }
}

plugins {
    java
    jacoco
    id("net.ltgt.errorprone") version "4.2.0"
    id("info.solidsoft.pitest") version "1.19.0"
}

group = "SongScribe"
version = "2.0.0"

val buildDate: String = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
val generatedSourcesDir = layout.buildDirectory.dir("generated-sources")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

sourceSets {
    main {
        java {
            srcDir(generatedSourcesDir)
        }
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.slf4j:slf4j-api:2.0.17")
    implementation("org.swinglabs:swing-layout:1.0.3")
    implementation("net.java.dev.jna:jna:5.18.1")
    implementation("net.java.dev.jna:jna-platform:5.18.1")
    implementation(project(":lookandfeel"))
    implementation(libs.flatlaf)
    implementation(libs.flatlaf.extras)
    implementation("com.intellij:forms_rt:7.0.3")
    implementation("org.jetbrains:annotations:26.1.0")
    implementation(libs.jspecify)
    compileOnly("com.uber.nullaway:nullaway-annotations:0.12.11")
    compileOnly("com.google.errorprone:error_prone_annotations:2.42.0")
    testCompileOnly("com.google.errorprone:error_prone_annotations:2.42.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("net.engio:mbassador:1.3.2")
    implementation("org.audiveris:proxymusic:4.0.3")
    implementation("org.semver4j:semver4j:6.0.0")
    implementation(project(":checks"))
    annotationProcessor(project(":checks"))

    testImplementation("org.mockito:mockito-core:5.21.0")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("org.junit.platform:junit-platform-launcher:1.11.4")
    testImplementation("org.junit.platform:junit-platform-console:1.11.4")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testImplementation("org.assertj:assertj-swing-junit:3.17.1")
    // Logback is runtimeOnly for the app (which codes against the SLF4J API), but
    // log-capture tests reference logback types directly, so it must also be on
    // the test compile classpath.
    testImplementation("ch.qos.logback:logback-classic:1.5.32")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.32")

    errorprone("com.google.guava:guava:33.5.0-jre")
    errorprone("com.google.errorprone:error_prone_core:2.42.0")
    errorprone("com.uber.nullaway:nullaway:0.12.11")
}

// -- Code generation --

val generateVersion = tasks.register("generateVersion") {
    description = "Generates Version.java from project.version."
    val version = project.version.toString()
    val output = generatedSourcesDir.map { it.file("songscribe/Version.java") }
    inputs.property("version", version)
    outputs.file(output)
    doLast {
        Semver.parse(version)
            ?: throw GradleException("project.version \"$version\" is not a valid semantic version")
        output.get().asFile.writeText(
            """
            // This is an auto generated code. DO NOT MODIFY!
            package songscribe;
            public final class Version {
                public static final String PUBLIC_VERSION = "$version";
                private Version() {}
            }
            """.trimIndent()
        )
    }
}

val codegen = configurations.create("codegen")

dependencies {
    codegen(project(":codegen"))
}

/**
 * A class that the codegen project generates, with one constant for each key of a properties file.
 *
 * @property id the name of its `ConstantClass` in the codegen project
 */
class ConstantClass(val id: String, val qualifiedName: String, propertiesName: String) {
    val simpleName = qualifiedName.substringAfterLast('.')
    val sourcePath = qualifiedName.replace('.', '/') + ".java"
    val properties = file("src/main/resources/songscribe/$propertiesName")
}

val constantClasses = listOf(
    ConstantClass(
        id = "STRINGS",
        qualifiedName = "songscribe.Strings",
        propertiesName = "strings.properties",
    ),
    ConstantClass(
        id = "FLAT_LAF_KEY",
        qualifiedName = "songscribe.ui.FlatLafKey",
        propertiesName = "FlatLaf.properties",
    ),
)

fun JavaExec.runCodegen(program: String) {
    classpath = codegen
    mainClass = "songscribe.codegen.$program"
    systemProperty("java.awt.headless", "true")
}

val generateConstantClasses = constantClasses.map { constantClass ->
    tasks.register<JavaExec>("generate${constantClass.simpleName}") {
        description = "Generates ${constantClass.simpleName}.java from ${constantClass.properties.name}."
        val template = file("scripts/templates/${constantClass.simpleName}.java.template")
        val output = generatedSourcesDir.map { it.file(constantClass.sourcePath) }
        runCodegen("GenerateConstantClass")
        inputs.files(constantClass.properties, template)
        outputs.file(output)
        args(constantClass.id, constantClass.properties, template, output.get().asFile)
    }
}

val checkConstantClasses = constantClasses.map { constantClass ->
    tasks.register<JavaExec>("check${constantClass.simpleName}Use") {
        description = "Fails when the production sources read no constant for a key of ${constantClass.properties.name}."
        val sources = file("src/main/java")
        runCodegen("CheckConstantUse")
        inputs.file(constantClass.properties)
        inputs.dir(sources)
        // The task writes nothing, so Gradle needs this to skip it while its inputs are unchanged.
        outputs.upToDateWhen { true }
        args(constantClass.id, constantClass.simpleName, constantClass.properties, sources)
    }
}

tasks.named("compileJava") {
    dependsOn(generateVersion, generateConstantClasses, checkConstantClasses)
}

// -- Compiler configuration --

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf(
        "-XDcompilePolicy=simple",
        "--should-stop=ifError=FLOW",
        "-XDignore.symbol.file",
        "--add-exports", "java.desktop/com.apple.eawt.event=ALL-UNNAMED",
    ))
    options.errorprone {
        disableAllChecks = true
        error("NullAway")
        error("MissingCasesInEnumSwitch")
        error("MustBeClosedChecker")
        option("NullAway:OnlyNullMarked", "true")
        option("NullAway:JSpecifyMode", "true")
        // Lets NullAway narrow a value to non-null after assertThat(x).isNotNull(),
        // so tests don't need a null check purely to satisfy the checker.
        option("NullAway:HandleTestAssertionLibraries", "true")
        disableWarningsInGeneratedCode = true
    }
}

// TitleBarTest waits for macOS to end a change of full screen, which only com.apple.eawt reports.
tasks.named<JavaCompile>("compileTestJava") {
    options.compilerArgs.addAll(listOf("--add-exports", "java.desktop/com.apple.eawt=ALL-UNNAMED"))
}

// -- JAR configuration --

tasks.named<Jar>("jar") {
    archiveFileName = "SongScribe.jar"
    manifest {
        attributes["Main-Class"] = "songscribe.SongScribe"
        attributes["Implementation-Build"] = "${project.version}.$buildDate"
    }
    doFirst {
        manifest.attributes["Class-Path"] = configurations.runtimeClasspath.get()
            .files.joinToString(" ") { "libs/${it.name}" }
    }
}

// -- Test configuration --

val addOpensArgs = listOf(
    "--add-opens", "java.desktop/javax.swing=ALL-UNNAMED",
    "--add-opens", "java.desktop/javax.swing.plaf.basic=ALL-UNNAMED",
    "--add-opens", "java.desktop/java.awt=ALL-UNNAMED",
    "--add-opens", "java.base/java.lang=ALL-UNNAMED",
    "--add-opens", "java.base/java.util=ALL-UNNAMED",
)

interface TestPrefsFiles {
    @get:Inject
    val fs: FileSystemOperations
}

fun Test.applyCommonTestConfig() {
    useJUnitPlatform()
    // Always re-run when invoked — test.sh is interactive, stale-output skipping is not useful here.
    outputs.upToDateWhen { false }
    jvmArgs(addOpensArgs)
    jvmArgs("--enable-native-access=ALL-UNNAMED", "-XX:+EnableDynamicAgentLoading", "-Xshare:off")
    // PinchZoomGesture references com.apple.eawt.event, which java.desktop does not export.
    // compileJava already passes this; the test JVM needs it too or any test that builds a
    // MainFrame dies with IllegalAccessError while loading the class.
    jvmArgs("--add-exports", "java.desktop/com.apple.eawt.event=ALL-UNNAMED")

    if (System.getProperty("os.name", "").startsWith("Mac")) {
        jvmArgs(
            "-Dapple.laf.useScreenMenuBar=true",
            "-Dapple.awt.application.appearance=system",
        )
    }

    // Every preferences file a test run reads or writes lives in this directory, so no run
    // touches the user's own files. Each run starts with the preferences of
    // src/test/prefs/prefs.json and no others, so no run sees what an earlier run stored.
    val testPrefsDir = layout.buildDirectory.dir("test-prefs").get().asFile
    val testPrefsSeed = project.file("src/test/prefs")
    val testPrefsFiles = project.objects.newInstance<TestPrefsFiles>()
    systemProperty("songscribe.prefsDir", testPrefsDir.absolutePath)
    doFirst {
        testPrefsFiles.fs.sync {
            from(testPrefsSeed)
            into(testPrefsDir)
        }
    }
    systemProperty("e2e.failFast", if (project.hasProperty("noFailFast")) "false" else "true")

    if (project.hasProperty("e2eDebug")) {
        systemProperty("e2e.debug", "true")
    }

    System.getenv("EXTRA_JVM_ARGS")?.takeIf { it.isNotBlank() }?.split(" ")?.let { jvmArgs(it) }
    // Gradle auto-enables JaCoCo on all Test tasks; disable it here so that coverage.sh
    // is the sole agent injector (double agents cause SIGABRT via conflicting ASM transforms).
    configure<JacocoTaskExtension> { isEnabled = false }
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showExceptions = true
        showCauses = true
        showStackTraces = true
    }
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) {}
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent == null) {
                val summary = buildString {
                    append("\nResults: ${result.successfulTestCount} passed")

                    if (result.failedTestCount > 0) {
                        append(", ${result.failedTestCount} FAILED")
                    }

                    if (result.skippedTestCount > 0) {
                        append(", ${result.skippedTestCount} skipped")
                    }
                }

                println(summary)
            }
        }
        override fun beforeTest(testDescriptor: TestDescriptor) {}
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
    })
}

tasks.named<Test>("test") {
    applyCommonTestConfig()
    exclude("**/e2e/**")

    // The whole unit suite runs in one long-lived JVM, so memory retained across the ~400
    // classes (Swing objects, mocks, bus subscribers) accumulates and, near the end,
    // exhausts the default heap. Give the JVM enough headroom for the full suite. A single
    // JVM (rather than forkEvery) is deliberate: the suite has cross-class initialization
    // order dependencies that fresh forks would break.
    maxHeapSize = "1g"
    // Unit tests run headlessly — suppress Dock icon and foreground activation.
    if (System.getProperty("os.name", "").startsWith("Mac")) {
        jvmArgs("-Dapple.awt.UIElement=true")
    }
}

val e2eTest = tasks.register<Test>("e2eTest") {
    description = "Runs e2e tests"
    group = "verification"
    applyCommonTestConfig()
    jvmArgs("--add-exports", "java.desktop/com.apple.eawt=ALL-UNNAMED")
    include("**/e2e/**")
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath

    // Methods run in random order so that a test depending on another's leftover state fails.
    // -Pe2eSeed=<n> repeats the order of an earlier run.
    val methodOrderSeed = (project.findProperty("e2eSeed") as String?)?.toLong() ?: kotlin.random.Random.nextLong()
    systemProperty("junit.jupiter.testmethod.order.default", "org.junit.jupiter.api.MethodOrderer\$Random")
    systemProperty("junit.jupiter.execution.order.random.seed", methodOrderSeed.toString())
    doFirst {
        println("e2e method order seed: $methodOrderSeed")
    }
}

// -- PIT mutation testing --

val defaultPitestTargets = listOf(
    "songscribe.dom.*",
    "songscribe.font.*",
    "songscribe.io.*",
    "songscribe.layout.*",
    "songscribe.midi.*",
    "songscribe.prefs.*",
    "songscribe.smufl.*",
    "songscribe.util.*",
)

// Allow mutation-test.sh to narrow targets at runtime:
//   ./gradlew pitest -PpitestTarget=songscribe.util.* -PpitestTargetTests=songscribe.util.*
val pitestTarget = project.findProperty("pitestTarget") as String?
val pitestTargetTests = project.findProperty("pitestTargetTests") as String?

pitest {
    pitestVersion.set("1.24.0")
    junit5PluginVersion.set("1.2.3")
    targetClasses.set(pitestTarget?.split(",") ?: defaultPitestTargets)
    targetTests.set(pitestTargetTests?.split(",") ?: listOf("songscribe.*"))
    excludedClasses.set(listOf("songscribe.Strings", "songscribe.Version", "songscribe.ui.FlatLafKey"))
    // e2e tests are excluded because they require a live UI.
    // GraphicUtilsClampTest: clampToScreen queries live screen devices even in headless mode.
    excludedTestClasses.set(listOf(
        "songscribe.e2e.*",
        "songscribe.util.GraphicUtilsClampTest",
    ))
    outputFormats.set(setOf("HTML", "XML"))
    timestampedReports.set(false)
    threads.set(Runtime.getRuntime().availableProcessors())
    // Child minion JVMs that run the tests need the same flags as the test task.
    // PIT requires single-token form (--add-opens=m/p=ALL-UNNAMED) for its --jvmArgs list.
    jvmArgs.addAll(listOf(
        "-Djava.awt.headless=true",
        "--add-opens=java.desktop/javax.swing=ALL-UNNAMED",
        "--add-opens=java.desktop/javax.swing.plaf.basic=ALL-UNNAMED",
        "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
        "--enable-native-access=ALL-UNNAMED",
        "-XX:+EnableDynamicAgentLoading",
        "-Xshare:off",
        "-Dapple.laf.useScreenMenuBar=true",
        "-Dapple.awt.application.appearance=system",
    ))
}

// -- Classpath printing for scripts --

tasks.register("printClasspath") {
    description = "Prints the runtime classpath for the main source set"
    doLast {
        print(sourceSets["main"].runtimeClasspath.asPath)
    }
}

// Reports whether this daemon's JVM is headless. Test workers are forked by the daemon
// and inherit its login session, so the daemon's value equals the workers' — test.sh
// uses it to detect and restart a stale headless daemon. See scripts/test.sh.
tasks.register("daemonHeadless") {
    description = "Reports whether this daemon's JVM is headless"
    doLast {
        val headless = Class.forName("java.awt.GraphicsEnvironment").getMethod("isHeadless").invoke(null)
        logger.quiet(headless.toString())
    }
}

// -- JaCoCo coverage --

jacoco {
    toolVersion = "0.8.14"
}

tasks.named<JacocoReport>("jacocoTestReport") {
    // coverage.sh injects the agent manually and appends all runs to *.exec files here.
    executionData.setFrom(fileTree(layout.buildDirectory.dir("jacoco")) {
        include("*.exec")
    })
    reports {
        xml.required = true
        html.required = true
        csv.required = false
    }
    classDirectories.setFrom(
        fileTree(layout.buildDirectory.dir("classes/java/main")) {
            exclude(
                "songscribe/Strings.class",
                "songscribe/**/*Test.class"
            )
        }
    )
}

tasks.register("printJacocoAgentPath") {
    description = "Print Jacoco agent path"
    doLast {
        val wrapperJar = configurations["jacocoAgent"].singleFile
        val extractDir = layout.buildDirectory.dir("jacoco").get().asFile
        extractDir.mkdirs()
        val agentJar = File(extractDir, "${wrapperJar.nameWithoutExtension}-agent.jar")

        if (!agentJar.exists()) {
            zipTree(wrapperJar).matching { include("jacocoagent.jar") }.singleFile.copyTo(agentJar)
        }

        print(agentJar.absolutePath)
    }
}
