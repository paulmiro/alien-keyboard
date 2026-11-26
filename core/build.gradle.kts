import java.io.ByteArrayOutputStream
import javax.inject.Inject

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}

val xingyuDir = rootProject.layout.projectDirectory.dir("third_party/xingyu")

tasks.test {
    systemProperty("xingyu.dir", xingyuDir.asFile.absolutePath)
    systemProperty("test.out", layout.buildDirectory.dir("test-out").get().asFile.absolutePath)
    inputs.dir(xingyuDir.dir("source"))
}

/** Checks that the Xingyu submodule's files still have the paths and formats this project reads. */
val verifyXingyu by tasks.registering(JavaExec::class) {
    group = "xingyu"
    description = "Verifies that the Xingyu data in third_party/xingyu can still be read correctly."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("de.paulmiro.alienkeyboard.core.tools.XingyuToolKt")
    args("verify", xingyuDir.asFile.absolutePath)
    inputs.dir(xingyuDir.dir("source"))
    outputs.upToDateWhen { false }
}

/**
 * Moves the Xingyu submodule to the newest upstream commit, verifies it and rolls back to the
 * previous commit if the data can no longer be read.
 */
abstract class UpdateXingyu @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputDirectory
    abstract val submoduleDir: DirectoryProperty

    @get:Classpath
    abstract val toolClasspath: ConfigurableFileCollection

    private fun git(vararg args: String): String {
        val out = ByteArrayOutputStream()
        exec.exec {
            workingDir = submoduleDir.get().asFile
            commandLine("git", *args)
            standardOutput = out
        }
        return out.toString().trim()
    }

    @TaskAction
    fun update() {
        val old = git("rev-parse", "HEAD")
        git("fetch", "origin")
        val branch = git("rev-parse", "--abbrev-ref", "origin/HEAD").removePrefix("origin/")
        git("checkout", "--detach", "origin/$branch")
        val new = git("rev-parse", "HEAD")
        if (new == old) {
            logger.lifecycle("Xingyu is already at the newest commit ($old).")
            return
        }
        logger.lifecycle("Xingyu: $old -> $new, verifying…")
        val result = exec.javaexec {
            classpath = toolClasspath
            mainClass.set("de.paulmiro.alienkeyboard.core.tools.XingyuToolKt")
            args("diff", submoduleDir.get().asFile.absolutePath, old)
            isIgnoreExitValue = true
        }
        if (result.exitValue != 0) {
            git("checkout", "--detach", old)
            throw GradleException("The new Xingyu data failed verification; the submodule was reset to $old.")
        }
        logger.lifecycle("Verified. Commit the submodule bump with: git add third_party/xingyu")
    }
}

tasks.register<UpdateXingyu>("updateXingyu") {
    group = "xingyu"
    description = "Updates the Xingyu submodule to upstream and verifies the data (rolls back on failure)."
    submoduleDir.set(xingyuDir)
    toolClasspath.from(sourceSets.main.get().runtimeClasspath)
    outputs.upToDateWhen { false }
}
