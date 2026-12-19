package io.github.gigioderico.tribuna.align

/**
 * Constantes fixas do alinhamento (PRD, Algoritmo de alinhamento; TRD Motor de voz §Alinhamento).
 * Não variam por sensibilidade (spec 0002, D12). O peso das palavras comuns é PROVISÓRIO (D10).
 */
object AlignConstants {
    /** Avanço curto: distância até 5 tokens do cursor (TRD §Alinhamento 3). */
    const val SHORT_DISTANCE_TOKENS = 5

    /** Nenhum movimento automático abaixo de highWater − 3 (TRD §Alinhamento 2 e 5; CLAUDE.md regra 6). */
    const val MAX_BACK_FROM_HIGH_WATER = 3

    /** Palavras mantidas para comparar uma sequência na retomada local (TRD §Alinhamento 4). */
    const val RECOVERY_WORDS = 4

    /**
     * Palavras não comuns exigidas entre as [RECOVERY_WORDS] ouvidas para a retomada até W (TRD §Alinhamento 4).
     * PROVISÓRIO (0010): calibrar com voz humana no aparelho.
     */
    const val RECOVERY_DISTINCTIVE_WORDS = 2

    /** Palavras comuns do PRD, na forma normalizada; "é" também conta, porque normaliza para "e" (D10). */
    val COMMON_WORDS: Set<String> = setOf("de", "que", "e", "o", "a")

    /** PROVISÓRIO: decisão do analista para a Etapa 0 (D10), a calibrar na 0005 com o T09 e o L30. */
    const val COMMON_WORD_WEIGHT = 0.5f
}
