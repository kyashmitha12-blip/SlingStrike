plugins {
    java
    id("org.teavm") version "0.17.1"
}

group = "com.ar.slingshot"
version = "1.0.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
    options.encoding = "UTF-8"
}

dependencies {
    teavm("org.teavm:teavm-jso:0.17.1")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

tasks.test {
    useJUnitPlatform()
}

teavm.js {
    mainClass = "com.ar.slingshot.web.SlingStrikeBrowserApp"
    entryPointName = "slingStrikeStart"
    targetFileName = "slingstrike.js"
    outputDir = layout.projectDirectory.dir("../website/generated")
}

tasks.named("build") {
    dependsOn("generateJavaScript")
}
