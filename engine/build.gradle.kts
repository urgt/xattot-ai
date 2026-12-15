import javax.inject.Inject

plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "uz.gapir.engine"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    ndkVersion = "30.0.16248370"
    buildToolsVersion = "37.0.0"
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core"))
    implementation(libs.coroutines.android)
}

abstract class CargoBuild : DefaultTask() {
    @get:Inject
    abstract val exec: ExecOperations

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Internal
    abstract val crate: DirectoryProperty

    @get:Internal
    abstract val ndk: DirectoryProperty

    @get:Internal
    abstract val targetDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun build() {
        val targets = mapOf(
            "arm64-v8a" to ("aarch64-linux-android" to "aarch64-linux-android"),
            "armeabi-v7a" to ("armv7-linux-androideabi" to "armv7a-linux-androideabi"),
            "x86_64" to ("x86_64-linux-android" to "x86_64-linux-android"),
        )
        val bin = ndk.get().asFile.resolve("toolchains/llvm/prebuilt").listFiles()!!.single().resolve("bin")
        val home = System.getProperty("user.home")
        val cargo = File(home, ".cargo/bin/cargo").takeIf { it.canExecute() }?.path ?: "cargo"
        for ((abi, target) in targets) {
            val (triple, clang) = target
            val env = triple.uppercase().replace('-', '_')
            exec.exec {
                workingDir = crate.get().asFile
                environment("CARGO_TARGET_${env}_LINKER", bin.resolve("${clang}26-clang").path)
                if (abi == "armeabi-v7a") {
                    // tinyasr's 32-bit ARM kernels are NEON inline assembly
                    environment("CARGO_TARGET_${env}_RUSTFLAGS", "-C target-feature=+neon")
                }
                commandLine(cargo, "build", "--release", "--locked", "--target", triple, "--target-dir", targetDir.get().asFile.path)
            }
            val lib = targetDir.get().asFile.resolve("$triple/release/libgapir_asr.so")
            lib.copyTo(outputDir.get().asFile.resolve("$abi/libgapir_asr.so"), overwrite = true)
        }
    }
}

val cargoBuild = tasks.register<CargoBuild>("cargoBuild") {
    crate = layout.projectDirectory.dir("rust")
    sources.from(fileTree("rust") { exclude("target/**") })
    ndk = androidComponents.sdkComponents.ndkDirectory
    targetDir = layout.buildDirectory.dir("cargo")
    outputDir = layout.buildDirectory.dir("rustJniLibs")
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(cargoBuild, CargoBuild::outputDir)
    }
}
