import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.1.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
    id("org.jetbrains.compose") version "1.8.0"
}

val appVersion = "1.0.0"
/** Google client of the Mac app (type iOS/macOS, bundle com.foldnotes.mac). It is a public id, there is no secret. */
val googleClient = "527770607956-k6idenn0i3lphim29umm98pn3vlanv5g"

// ---- Code shared with the phone ----
// The Android sources are copied, small places that only make sense on a phone are changed and the result is compiled
// against the stand-ins in src/main/kotlin/android and androidx. If the Android code changes so that a change
// no longer fits, the build stops and names it.
val shared = layout.buildDirectory.dir("shared")
val shareAndroid by tasks.registering {
    val from = file("../app/src/main/kotlin")
    val rules = file("changes.txt")
    inputs.dir(from); inputs.file(rules); outputs.dir(shared)
    doLast {
        val out = shared.get().asFile; out.deleteRecursively()
        val skip = setOf("MainActivity.kt", "AppLock.kt", "Audio.kt", "Exporter.kt", "Handwriting.kt", "Media.kt", "Reminders.kt", "DriveSync.kt")
        val texts = from.walkTopDown().filter { it.isFile && it.name !in skip }.associate { it.relativeTo(from).path to it.readText() }.toMutableMap()
        // changes.txt: "@@ File.kt [count]", old text, "=>", new text, "@@ end"
        Regex("@@ (\\S+\\.kt)(?: (\\d+))?\\n(.*?)\\n=>\\n(.*?)\\n?@@ end", RegexOption.DOT_MATCHES_ALL).findAll(rules.readText()).forEach { m ->
            val (name, count, old, new) = m.destructured
            val key = texts.keys.single { it.endsWith("/$name") }
            val n = texts[key]!!.split(old).size - 1
            require(n == (count.toIntOrNull() ?: 1)) { "changes.txt: in $name expected ${count.ifEmpty { "1" }}x but found ${n}x:\n$old" }
            texts[key] = texts[key]!!.replace(old, new)
        }
        texts.forEach { (k, v) -> File(out, k).apply { parentFile.mkdirs() }.writeText(v) }
    }
}

kotlin {
    jvmToolchain(17)
    sourceSets.main { kotlin.srcDir(shareAndroid.map { shared }) }
}

sourceSets.main { resources.srcDir(layout.buildDirectory.dir("fonts")) }
val fonts by tasks.registering(Copy::class) { from("../app/src/main/res/font"); into(layout.buildDirectory.dir("fonts/font")) }
tasks.processResources { dependsOn(fonts) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.1")
    implementation("org.json:json:20240303")
    implementation("org.apache.pdfbox:pdfbox:3.0.4")
    testImplementation("junit:junit:4.13.2")
}

// The logic and sync tests of the phone app must hold on the Mac too.
sourceSets.test { kotlin.srcDir("../app/src/test/kotlin") }

tasks.test { environment("FOLDNOTES_HOME", layout.buildDirectory.dir("testhome").get().asFile.path); jvmArgs("-Djava.awt.headless=true") }

compose.desktop {
    application {
        mainClass = "com.foldnotes.mac.MainKt"
        jvmArgs += listOf(
            "-Xmx1500m", "-Dfoldnotes.version=$appVersion", "-Dfoldnotes.client=$googleClient",
            // Pinching on the trackpad.
            "--add-exports=java.desktop/com.apple.eawt.event=ALL-UNNAMED",
        )
        nativeDistributions {
            targetFormats(TargetFormat.Dmg)
            packageName = "FoldNotes"
            packageVersion = appVersion
            description = "FoldNotes – zápisník"
            modules("java.net.http", "jdk.unsupported", "java.naming", "jdk.crypto.ec", "java.logging", "jdk.accessibility", "jdk.localedata")
            appResourcesRootDir.set(layout.projectDirectory.dir("native"))
            macOS {
                bundleID = "com.foldnotes.mac"
                dockName = "FoldNotes"
                iconFile.set(project.file("icons/foldnotes.icns"))
                infoPlist {
                    extraKeysRawXml = """
                        <key>NSMicrophoneUsageDescription</key><string>Mikrofón sa použije, keď nahrávaš zvuk do poznámky.</string>
                        <key>NSFaceIDUsageDescription</key><string>Odomknutie zamknutých poznámok.</string>
                        <key>CFBundleURLTypes</key><array><dict>
                          <key>CFBundleURLName</key><string>com.foldnotes.mac</string>
                          <key>CFBundleURLSchemes</key><array><string>com.googleusercontent.apps.$googleClient</string></array>
                        </dict></array>
                    """
                }
            }
        }
        buildTypes.release.proguard { isEnabled.set(false) }
    }
}
