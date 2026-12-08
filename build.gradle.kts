import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform") version "2.5.0"
    `maven-publish`
}

group = "me.vital"
version = "1.0-SNAPSHOT"

val jqwikVersion = "1.10.2"

repositories {
    mavenCentral()
}

dependencies {

}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_14)
        }
        testRuns["test"].executionTask.configure {
            useJUnitPlatform {
                includeEngines("junit-jupiter", "jqwik")
            }
        }
    }
    js {
        browser {
            testTask {
                useKarma {
                    useChromeHeadless()
                }
            }
        }
    }
    val hostOs = System.getProperty("os.name")
    val isMingwX64 = hostOs.startsWith("Windows")
    val nativeTarget = when {
        // macosX64 is deprecated and no longer compiles since Kotlin 2.5.0
        hostOs == "Mac OS X" -> macosArm64("native")
        hostOs == "Linux" -> linuxX64("native")
        isMingwX64 -> mingwX64("native")
        else -> throw GradleException("Host OS is not supported in Kotlin/Native.")
    }

    sourceSets {
        named("commonTest") {
            dependencies {
                implementation(kotlin("test"))
            }
        }
        named("jvmMain") {
            dependencies {
                implementation(kotlin("stdlib")) //this prevents code inspection bugs
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(kotlin("stdlib")) //this prevents code inspection bugs
                implementation("org.junit.jupiter:junit-jupiter:5.14.5")
                implementation("net.jqwik:jqwik:${jqwikVersion}")
                implementation("org.assertj:assertj-core:3.19.0")
                implementation(kotlin("test-junit5"))
            }
        }
    }
}
