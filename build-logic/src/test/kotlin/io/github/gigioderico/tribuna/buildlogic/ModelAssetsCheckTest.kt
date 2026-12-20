package io.github.gigioderico.tribuna.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModelAssetsCheckTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val content = ByteArray(64) { it.toByte() }

    private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun entry(
        path: String,
        bytes: ByteArray = content,
    ) = ModelAssetsCheck.Entry(path, bytes.size.toLong(), sha(bytes))

    private fun apk(vararg entries: Pair<String, ByteArray>): File {
        val file = tmp.newFile("app.apk")
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun assertRejected(
        text: String,
        line: Int,
    ) {
        try {
            ModelAssetsCheck.parseReference(text)
            fail("esperava IllegalArgumentException para: $text")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message, e.message!!.contains("linha $line"))
        }
    }

    private val hash64 = "a".repeat(64)

    @Test
    fun todosOsArquivosConferem_semProblemas() {
        val file = apk("assets/model-pt/a" to content, "assets/model-pt/ivector/b" to content)
        val ref = listOf(entry("model-pt/a"), entry("model-pt/ivector/b"))
        assertEquals(emptyList<String>(), ModelAssetsCheck.check(file, ref))
    }

    @Test
    fun ponteiroLfs_citaArquivoTamanhoEncontradoEEsperado() {
        val pointer =
            (
                "version https://git-lfs.github.com/spec/v1\n" +
                    "oid sha256:3e10e43ec01cf8d968bcc24c626a2eae2bfa77863bee82f36a554854afa1f147\n" +
                    "size 13549849\n"
            ).toByteArray()
        assertEquals(133, pointer.size)
        val file = apk("assets/model-pt/final.mdl" to pointer)
        val ref =
            listOf(
                ModelAssetsCheck.Entry(
                    "model-pt/final.mdl",
                    13549849L,
                    "3e10e43ec01cf8d968bcc24c626a2eae2bfa77863bee82f36a554854afa1f147",
                ),
            )
        val problems = ModelAssetsCheck.check(file, ref)
        assertEquals(1, problems.size)
        assertTrue(problems[0], "final.mdl" in problems[0] && "133" in problems[0] && "13549849" in problems[0])
        assertTrue(problems[0], "ponteiro do Git LFS" in problems[0])
    }

    @Test
    fun arquivoFaltando_reprova() {
        val file = apk("assets/model-pt/a" to content)
        val problems = ModelAssetsCheck.check(file, listOf(entry("model-pt/a"), entry("model-pt/README")))
        assertEquals(1, problems.size)
        assertTrue(problems[0], "README" in problems[0] && "falta" in problems[0])
    }

    @Test
    fun tamanhoDiferente_reprova() {
        val shorter = content.copyOf(content.size - 1)
        val file = apk("assets/model-pt/a" to shorter)
        val problems = ModelAssetsCheck.check(file, listOf(entry("model-pt/a")))
        assertEquals(1, problems.size)
        assertTrue(problems[0], "63" in problems[0] && "64" in problems[0])
    }

    @Test
    fun mesmoTamanhoHashDiferente_reprova() {
        val changed = content.copyOf().also { it[0] = 99 }
        val file = apk("assets/model-pt/a" to changed)
        val problems = ModelAssetsCheck.check(file, listOf(entry("model-pt/a")))
        assertEquals(1, problems.size)
        assertTrue(problems[0], "sha256" in problems[0])
    }

    @Test
    fun arquivoForaDaReferencia_reprova() {
        val file = apk("assets/model-pt/a" to content, "assets/model-pt/extra.bin" to content)
        val problems = ModelAssetsCheck.check(file, listOf(entry("model-pt/a")))
        assertEquals(1, problems.size)
        assertTrue(problems[0], "extra.bin" in problems[0] && "não está na referência" in problems[0])
    }

    @Test
    fun apkSemModelo_reprovaTodos() {
        val file = apk("classes.dex" to ByteArray(8))
        val ref = listOf(entry("model-pt/a"), entry("model-pt/b"), entry("model-pt/ivector/c"))
        val problems = ModelAssetsCheck.check(file, ref)
        assertEquals(3, problems.size)
        assertTrue(problems.all { "falta" in it })
    }

    @Test
    fun arquivosForaDeModelPt_ignorados() {
        val file = apk("assets/model-pt/a" to content, "assets/outro.txt" to content, "res/x" to content)
        assertEquals(emptyList<String>(), ModelAssetsCheck.check(file, listOf(entry("model-pt/a"))))
    }

    @Test
    fun parseReference_ignoraComentariosELinhasVazias() {
        val text = "# comentario\n\nmodel-pt/a\t10\t$hash64\n   \n# outro\nmodel-pt/b\t0\t$hash64\n"
        val parsed = ModelAssetsCheck.parseReference(text)
        assertEquals(
            listOf(ModelAssetsCheck.Entry("model-pt/a", 10L, hash64), ModelAssetsCheck.Entry("model-pt/b", 0L, hash64)),
            parsed,
        )
    }

    @Test
    fun parseReference_rejeitaLinhaMalformada() {
        assertRejected("# c\nmodel-pt/a\t10\n", 2)
        assertRejected("model-pt/a\t10\t$hash64\nmodel-pt/b\tdez\t$hash64\n", 2)
        assertRejected("model-pt/a\t10\t${"a".repeat(63)}\n", 1)
        assertRejected("model-pt/a\t10\t${"A".repeat(64)}\n", 1)
        assertRejected("model-pt/a\t-1\t$hash64\n", 1)
        assertRejected("model-pt/a\t10\t$hash64\n\nmodel-pt/a\t11\t$hash64\n", 3)
    }

    @Test
    fun parseReference_rejeitaReferenciaVazia() {
        try {
            ModelAssetsCheck.parseReference("# so comentario\n\n")
            fail("esperava IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun referenciaDoApp_temOs15ArquivosDoSpec() {
        val dir = File(System.getProperty("user.dir"))
        val file = listOf(File(dir, "../app/model-assets.tsv"), File(dir, "app/model-assets.tsv")).first { it.exists() }
        val sizes = ModelAssetsCheck.parseReference(file.readText()).associate { it.path to it.size }
        assertEquals(15, sizes.size)
        assertEquals(13549849L, sizes["model-pt/final.mdl"])
        assertEquals(16007119L, sizes["model-pt/Gr.fst"])
        assertEquals(15510922L, sizes["model-pt/HCLr.fst"])
        assertEquals(29L, sizes["model-pt/README"])
        assertEquals(54L, sizes["model-pt/disambig_tid.int"])
        assertEquals(168048L, sizes["model-pt/ivector/final.dubm"])
    }
}
