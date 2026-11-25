plugins { alias(libs.plugins.buscore.jvm.library) }

// Architecture tests over the whole project's sources (mobile CLAUDE.md §3).
dependencies { testImplementation(libs.konsist) }

tasks.withType<Test>().configureEach {
    // Konsist reads sources from disk; re-run when any module changes.
    inputs.files(
        fileTree(rootDir) {
            include("**/src/**/*.kt")
            exclude("**/build/**")
        },
    )
}
