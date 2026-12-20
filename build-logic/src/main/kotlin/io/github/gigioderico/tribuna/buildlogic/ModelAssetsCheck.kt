package io.github.gigioderico.tribuna.buildlogic

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Confere os arquivos de `assets/model-pt/` de um APK contra uma referência (caminho, bytes, sha256) (0011;
 * TRD §Instalação do modelo). Pega ponteiro do Git LFS, arquivo faltando, truncado, trocado ou fora da referência.
 * Kotlin puro: testado na JVM sem Gradle.
 */
object ModelAssetsCheck {
    const val LFS_POINTER_PREFIX = "version https://git-lfs"
    const val APK_ASSETS_ROOT = "assets/"

    private val sha256Regex = Regex("[0-9a-f]{64}")

    data class Entry(
        val path: String,
        val size: Long,
        val sha256: String,
    )

    /** Linhas `caminho<TAB>bytes<TAB>sha256`; ignora vazias e as iniciadas por `#`. */
    fun parseReference(text: String): List<Entry> {
        val entries = mutableListOf<Entry>()
        text.lines().forEachIndexed { index, raw ->
            val number = index + 1
            val line = raw.trimEnd('\r')
            if (line.isBlank() || line.startsWith("#")) return@forEachIndexed
            val cols = line.split('\t')
            require(cols.size == 3) { "linha $number: esperava 3 colunas separadas por TAB, achou ${cols.size}" }
            val size = cols[1].toLongOrNull()
            require(size != null && size >= 0) { "linha $number: bytes inválido '${cols[1]}'" }
            require(sha256Regex.matches(cols[2])) { "linha $number: sha256 deve ter 64 hex minúsculos" }
            require(cols[0].isNotEmpty()) { "linha $number: caminho vazio" }
            require(entries.none { it.path == cols[0] }) { "linha $number: caminho repetido '${cols[0]}'" }
            entries += Entry(cols[0], size, cols[2])
        }
        require(entries.isNotEmpty()) { "referência sem nenhuma entrada" }
        return entries
    }

    /** Problemas encontrados; lista vazia = OK. Não confia em `ZipEntry.size`: conta os bytes lidos. */
    fun check(
        apk: File,
        reference: List<Entry>,
        assetsRoot: String = APK_ASSETS_ROOT,
    ): List<String> {
        val problems = mutableListOf<String>()
        val covered = reference.map { it.path.substringBefore('/') + "/" }.toSet()
        ZipFile(apk).use { zip ->
            for (ref in reference) {
                val entry = zip.getEntry(assetsRoot + ref.path)
                if (entry == null) {
                    problems += "${apk.name}: falta $assetsRoot${ref.path} (esperado ${ref.size} bytes)"
                    continue
                }
                var size = 0L
                var head = ByteArray(0)
                val digest = MessageDigest.getInstance("SHA-256")
                zip.getInputStream(entry).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        if (size == 0L) head = buffer.copyOf(minOf(n, LFS_POINTER_PREFIX.length))
                        size += n
                        digest.update(buffer, 0, n)
                    }
                }
                val where = "$assetsRoot${ref.path}"
                when {
                    size != ref.size && String(head, Charsets.ISO_8859_1).startsWith(LFS_POINTER_PREFIX) ->
                        problems += "${apk.name}: $where é um ponteiro do Git LFS: tamanho $size, esperado ${ref.size}"
                    size != ref.size -> problems += "${apk.name}: $where tem tamanho $size, esperado ${ref.size}"
                    else -> {
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        if (actual != ref.sha256) problems += "${apk.name}: $where tem sha256 $actual, esperado ${ref.sha256}"
                    }
                }
            }
            val known = reference.map { assetsRoot + it.path }.toSet()
            for (e in zip.entries()) {
                if (e.isDirectory || e.name in known) continue
                if (covered.any { e.name.startsWith(assetsRoot + it) }) {
                    problems += "${apk.name}: ${e.name} não está na referência"
                }
            }
        }
        return problems
    }
}
