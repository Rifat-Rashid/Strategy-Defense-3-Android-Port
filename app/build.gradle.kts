plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.tower.defense"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.tower.defense.r"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0-beta.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    lint {
        // lint must stay clean: any new warning fails the build (CI runs lintDebug)
        warningsAsErrors = true
        abortOnError = true
        // "a newer version is available" checks query the network and turn red whenever anything is
        // released; Dependabot opens update PRs instead
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        getByName("main") {
            assets.directories.add("src/main/assets")
            jniLibs.directories.add(layout.buildDirectory.dir("generated/gdxNatives").get().asFile.path)
        }
    }
}

// libGDX native .so files are shipped as classifier jars (flat, no ABI folder); one configuration per ABI
// so each can be extracted into <jniLibs>/<abi>/.
val abis = listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
val nativesConfigs = abis.associateWith { abi -> configurations.create("natives-$abi") }

dependencies {
    implementation(libs.gdx)
    implementation(libs.gdx.backend.android)
    implementation(libs.gdx.freetype)

    for (abi in abis) {
        add("natives-$abi", variantOf(libs.gdx.platform) { classifier("natives-$abi") })
        add("natives-$abi", variantOf(libs.gdx.freetype.platform) { classifier("natives-$abi") })
    }

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}

val copyGdxNatives = tasks.register<Sync>("copyGdxNatives") {
    into(layout.buildDirectory.dir("generated/gdxNatives"))
    for ((abi, cfg) in nativesConfigs) {
        from(cfg.incoming.files.elements.map { files -> files.map { zipTree(it.asFile) } }) {
            include("**/*.so")
            into(abi)
        }
    }
    includeEmptyDirs = false
}

tasks.named("preBuild") { dependsOn(copyGdxNatives) }

// Unit tests: -Pgolden.update=true regenerates src/test/resources/golden/battle.txt (see BattleGoldenTest)
tasks.withType<Test>().configureEach {
    systemProperty("golden.update", providers.gradleProperty("golden.update").getOrElse("false"))
    // the simulation tests read the generated game data (skipped when it is absent): rerun when it changes
    inputs.files(fileTree("src/main/assets/data")).withPropertyName("gameData").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(fileTree("src/test/resources/golden")).withPropertyName("golden").withPathSensitivity(PathSensitivity.RELATIVE)
}

// All javac lint checks; warnings fail the build so new ones cannot creep in.
// ("options" is excluded: it only reports JDK/target-version notices from the toolchain.)
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options", "-Werror"))
}
