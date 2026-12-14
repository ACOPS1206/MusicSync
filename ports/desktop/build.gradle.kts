import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
plugins { kotlin("jvm"); id("org.jetbrains.compose"); id("org.jetbrains.kotlin.plugin.compose") }
kotlin { jvmToolchain(17); sourceSets.main { kotlin.srcDir("../ui") } }
dependencies {
    implementation(project(":core"))
    testImplementation(kotlin("test"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0-alpha04")
    implementation("net.java.dev.jna:jna:5.17.0")
}
// Convert the original artwork to launcher formats using the JDK (no external tools).
val launcherDir = layout.buildDirectory.dir("generated/launcherIcons").get().asFile
val launcherSource = file("src/main/resources/musicsync-icon.png")
val linuxIcon = launcherDir.resolve("MusicSync.png")
val windowsIcon = launcherDir.resolve("MusicSync.ico")
if (!linuxIcon.isFile || !windowsIcon.isFile ||
    linuxIcon.lastModified() < launcherSource.lastModified() ||
    windowsIcon.lastModified() < launcherSource.lastModified()) {
    launcherDir.mkdirs()
    val source = requireNotNull(ImageIO.read(launcherSource))
    val image = BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB)
    val graphics = image.createGraphics()
    try {
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        graphics.drawImage(source, 0, 0, 256, 256, null)
    } finally { graphics.dispose() }
    check(ImageIO.write(image, "png", linuxIcon))
    val png = linuxIcon.readBytes()
    // ICO directory entry: 0 width/height represents 256 pixels.
    val header = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
    header.putShort(0.toShort()).putShort(1.toShort()).putShort(1.toShort())
    repeat(4) { header.put(0.toByte()) }
    header.putShort(1.toShort()).putShort(32.toShort()).putInt(png.size).putInt(22)
    windowsIcon.writeBytes(header.array() + png)
}

compose.desktop {
    application {
        mainClass = "dev.musicsync.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Rpm)
            packageName = "MusicSync"
            packageVersion = "0.9.3"
            description = "MusicSync LAN synchronized speakers"
            vendor = "ACOPS1206"
            modules("java.desktop", "java.logging", "java.naming", "jdk.crypto.ec", "jdk.unsupported")
            windows { iconFile.set(windowsIcon); menu = true; shortcut = true; upgradeUuid = "b8e8ad20-b1b4-4d22-815f-4a77fe2eb230" }
            linux { iconFile.set(linuxIcon) }
        }
    }
}
tasks.register<JavaExec>("interop") {
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("dev.musicsync.desktop.InteropKt")
    args(providers.gradleProperty("interopPort").orElse("49555").get())
}

tasks.test { useJUnitPlatform() }
