plugins { id("org.jetbrains.kotlin.jvm") version "2.1.20"; id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"; id("org.jetbrains.compose") version "1.8.0" }
dependencies { implementation(compose.desktop.currentOs); implementation(compose.material3); implementation(compose.materialIconsExtended) }
tasks.register("cp") { doLast { println("CP=" + configurations["runtimeClasspath"].files.joinToString(":")) } }
