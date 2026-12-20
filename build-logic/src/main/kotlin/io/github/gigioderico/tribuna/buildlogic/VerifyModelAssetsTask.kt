package io.github.gigioderico.tribuna.buildlogic

import com.android.build.api.variant.BuiltArtifactsLoader
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Confere `assets/model-pt/` do APK da variante contra `app/model-assets.tsv` (0011; TRD §Instalação do modelo).
 * Sem saídas: roda sempre.
 */
abstract class VerifyModelAssetsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apkDirectory: DirectoryProperty

    @get:Internal
    abstract val builtArtifactsLoader: Property<BuiltArtifactsLoader>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val reference: RegularFileProperty

    @TaskAction
    fun verify() {
        val dir = apkDirectory.get()
        val apks = builtArtifactsLoader.get().load(dir)?.elements?.map { File(it.outputFile) }.orEmpty()
        if (apks.isEmpty()) throw GradleException("$name: nenhum APK em ${dir.asFile}")
        val entries = ModelAssetsCheck.parseReference(reference.get().asFile.readText())
        val problems = mutableListOf<String>()
        for (apk in apks) {
            val found = ModelAssetsCheck.check(apk, entries)
            problems += found
            if (found.isEmpty()) {
                logger.lifecycle("$name: ${apk.name} OK, ${entries.size} arquivos de assets/model-pt conferidos (tamanho e sha256)")
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                buildString {
                    appendLine("$name: modelo de voz no APK reprovado (0011; TRD §Instalação do modelo):")
                    problems.forEach { appendLine("  - $it") }
                },
            )
        }
    }
}
