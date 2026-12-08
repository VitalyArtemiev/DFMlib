import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform") version "2.5.0"
    `maven-publish`
}

group = "me.vital"
//GitHub Actions passes the tag or commit as publishVersion, because a version can be published only once
version = (findProperty("publishVersion") as String?) ?: "1.0-SNAPSHOT"

//fork of jqwik at https://github.com/VitalyArtemiev/jqwik without the message for AI agents in the test output
val jqwikVersion = "1.10.3-vital.1"

val packagesUser = (findProperty("gpr.user") as String?) ?: System.getenv("GITHUB_ACTOR")
val packagesKey = (findProperty("gpr.key") as String?) ?: System.getenv("GITHUB_TOKEN")

repositories {
    mavenCentral()
    //the jqwik fork, which is installed into Maven Local with publishToMavenLocal in the fork's directory
    mavenLocal()
    if (packagesUser != null && packagesKey != null) {
        //the jqwik fork from its GitHub Packages registry, which needs a token with read:packages
        maven {
            name = "JqwikForkPackages"
            url = uri("https://maven.pkg.github.com/vitalyartemiev/jqwik")
            credentials {
                username = packagesUser
                password = packagesKey
            }
            content {
                includeGroup("me.vital.jqwik")
            }
        }
    }
}
dependencies {

}

publishing {
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/vitalyartemiev/dfmlib")
            credentials {
                username = System.getenv("GITHUB_ACTOR")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
    }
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
                implementation("me.vital.jqwik:jqwik:${jqwikVersion}")
                implementation("org.assertj:assertj-core:3.19.0")
                implementation(kotlin("test-junit5"))
            }
        }
    }
}
