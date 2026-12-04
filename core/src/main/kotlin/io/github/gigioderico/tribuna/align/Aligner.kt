package io.github.gigioderico.tribuna.align

import io.github.gigioderico.tribuna.align.AlignConstants.MAX_BACK_FROM_HIGH_WATER
import io.github.gigioderico.tribuna.align.AlignConstants.RECOVERY_WORDS
import io.github.gigioderico.tribuna.align.AlignConstants.SHORT_DISTANCE_TOKENS
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Função pura: recebe o estado e as palavras confirmadas e devolve o novo estado (TRD §Contratos, Aligner).
 * Não conhece Android nem o motor.
 *
 * Invariante: um movimento automático nunca leva o cursor abaixo de highWater − 3.
 * Só reposition move o cursor livremente, e ele redefine cursor e highWater para a nova posição.
 *
 * `words` é a cauda das palavras confirmadas desde o último reposition (ou início da sessão), em ordem,
 * terminando na mais nova; quem chama mantém a cauda e chama advance para cada palavra confirmada nova.
 * Só as últimas max(k, 4) palavras são lidas.
 * O cursor é o índice do último token falado (D2); a leitura começa com reposition(0) (D3).
 */
class Aligner(
    private val tokens: List<Token>,
    private val params: AlignParams,
) {
    private val forms: List<List<List<String>>> =
        tokens.map { token -> token.spoken.map { form -> form.flatMap(Normalizer::words) }.filter { it.isNotEmpty() } }
    private val weights: DoubleArray = DoubleArray(tokens.size) { tokens[it].weight.toDouble() }
    private val sentenceStarts =
        IntArray(tokens.size).apply {
            var start = 0
            tokens.forEachIndexed { index, token ->
                if (token.sentenceStart) start = index
                this[index] = start
            }
        }

    fun advance(
        state: AlignState,
        words: List<String>,
    ): AlignState {
        if (tokens.isEmpty()) return state
        val heard = recentWords(words)
        val from = maxOf(state.cursor - MAX_BACK_FROM_HIGH_WATER, state.highWater - MAX_BACK_FROM_HIGH_WATER, 0)
        val to = minOf(state.cursor + minOf(params.window, SHORT_DISTANCE_TOKENS), tokens.lastIndex)
        val window = from..to
        if (state.missStreak > 0 && heard.isNotEmpty()) return recover(state, window, heard)
        if (heard.size < params.k) return state.copy(lastMove = Move.Stay, score = 0.0) // D5
        val recent = heard.takeLast(params.k)
        val matches = window.map { score(it, recent) }
        val best = closestBestMatch(state.cursor, matches)
        val gap = best.position > state.highWater + 1
        val follows = best.lastWord >= params.shortThreshold && best.similarity >= params.shortThreshold
        val gapConfirmed = !gap || (isStrong(best) && matches.count(::isStrong) == 1 && recent.any(::isDistinctive))
        if (follows && gapConfirmed) {
            return move(state, best, Move.Short)
        }
        return stayLost(state, best.similarity)
    }

    fun reposition(tokenIndex: Int): AlignState {
        // toque, Volume −, arrasto, troca de modo (D4: índice fora da faixa é limitado)
        val index = if (tokens.isEmpty()) 0 else tokenIndex.coerceIn(0, tokens.lastIndex)
        return AlignState(cursor = index, highWater = index, missStreak = 0, lastMove = Move.Reposition, score = 0.0)
    }

    private class Match(
        val position: Int,
        val similarity: Double,
        val lastWord: Double,
    )

    private fun move(
        state: AlignState,
        match: Match,
        move: Move,
    ): AlignState =
        AlignState(
            cursor = match.position,
            highWater = max(state.highWater, match.position),
            missStreak = 0,
            lastMove = if (match.position == state.cursor) Move.Stay else move,
            score = match.similarity,
        )

    private fun stayLost(
        state: AlignState,
        score: Double,
    ): AlignState = state.copy(missStreak = state.missStreak + 1, lastMove = Move.Stay, score = score)

    /** D13: normaliza a fala; [unk] vira a marca que nunca casa. Lê só o fim da cauda. */
    private fun recentWords(words: List<String>): List<String> {
        val needed = maxOf(params.k, RECOVERY_WORDS)
        val out = ArrayDeque<String>()
        var i = words.lastIndex
        while (i >= 0 && out.size < needed) {
            val raw = words[i]
            val normalized =
                if (raw.trim().lowercase(Locale.ROOT) == Similarity.UNKNOWN) listOf(Similarity.UNKNOWN) else Normalizer.words(raw)
            for (x in normalized.indices.reversed()) out.addFirst(normalized[x])
            i--
        }
        return out.toList().takeLast(needed)
    }

    /** TRD §Alinhamento 2: em acompanhamento contínuo, o empate favorece a posição mais próxima. */
    private fun closestBestMatch(
        cursor: Int,
        matches: List<Match>,
    ): Match {
        var best: Match? = null
        for (match in matches) {
            val current = best
            if (current == null ||
                match.similarity > current.similarity + EPSILON ||
                (
                    abs(match.similarity - current.similarity) <= EPSILON &&
                        abs(match.position - cursor) < abs(current.position - cursor)
                )
            ) {
                best = match
            }
        }
        return best ?: Match(cursor, 0.0, 0.0)
    }

    private fun isStrong(match: Match): Boolean = match.similarity >= params.longThreshold && match.lastWord >= params.shortThreshold

    private fun isDistinctive(word: String): Boolean = word !in AlignConstants.COMMON_WORDS && word != Similarity.UNKNOWN

    /** TRD §Alinhamento 4: após uma falha, só aceita uma correspondência local inequívoca na mesma frase. */
    private fun recover(
        state: AlignState,
        window: IntRange,
        heard: List<String>,
    ): AlignState {
        val phrase = sentenceStarts[state.cursor]
        val matches = if (heard.size >= params.k) window.map { score(it, heard) } else emptyList()
        val confident = matches.filter(::isStrong)
        val sequence = confident.singleOrNull()
        if (sequence != null && sentenceStarts[sequence.position] == phrase) {
            val confirmsCursor = heard.size >= RECOVERY_WORDS && sequence.similarity == 1.0
            if (sequence.position != state.cursor || confirmsCursor) return move(state, sequence, Move.Recovery)
        }
        val word = heard.last()
        if (confident.isEmpty() && isDistinctive(word)) {
            val single =
                window.singleOrNull { position ->
                    forms[position].any { it.size == 1 && it.single() == word }
                }
            if (single != null && single > state.highWater && sentenceStarts[single] == phrase) {
                return move(state, Match(single, 1.0, 1.0), Move.Recovery)
            }
        }
        if (heard.size < params.k) return state.copy(lastMove = Move.Stay, score = 0.0)
        val bestSequence = matches.maxOfOrNull { it.similarity } ?: 0.0
        val bestRecent = if (heard.size > params.k) window.maxOfOrNull { score(it, heard.takeLast(params.k)).similarity } else null
        return stayLost(state, max(bestSequence, bestRecent ?: 0.0))
    }

    /**
     * Similaridade média ponderada das palavras ouvidas terminando no token `position` (TRD §Alinhamento 1 e 2).
     * A palavra mais nova casa com a última palavra de uma forma falada do token; as anteriores andam para trás
     * pelo roteiro, e cada token usa a forma que der a maior média. Antes do início do roteiro, cada palavra
     * que sobra conta com similaridade 0 e peso 1. `lastWord` é a similaridade da palavra mais nova (decisão A2).
     */
    private fun score(
        position: Int,
        heard: List<String>,
    ): Match {
        var bestSimilarity = -1.0
        var bestLast = 0.0

        fun walk(
            token: Int,
            newest: Int,
            sum: Double,
            weight: Double,
            last: Double,
        ) {
            if (newest < 0 || token < 0) {
                val total = weight + (newest + 1)
                val similarity = if (total == 0.0) 0.0 else sum / total
                if (similarity > bestSimilarity + EPSILON) {
                    bestSimilarity = similarity
                    bestLast = last
                }
                return
            }
            val w = weights[token]
            for (form in forms[token]) {
                val used = minOf(form.size, newest + 1)
                var s = sum
                var total = weight
                for (x in 0 until used) {
                    s += w * Similarity.of(heard[newest - used + 1 + x], form[form.size - used + x])
                    total += w
                }
                val lastWord = if (token == position) Similarity.of(heard[newest], form.last()) else last
                walk(token - 1, newest - used, s, total, lastWord)
            }
        }

        walk(position, heard.lastIndex, 0.0, 0.0, 0.0)
        return Match(position, bestSimilarity.coerceAtLeast(0.0), bestLast)
    }

    private companion object {
        const val EPSILON = 1e-9
    }
}
