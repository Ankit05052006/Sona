package com.sona.assistant

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig

/**
 * On-device keyword spotter for "Hey Sona" and "Sona".
 * Uses the sherpa-onnx English KWS model (GigaSpeech 3.3M, int8, about 5 MB) and a
 * custom keywords file. No audio leaves the phone and no key or network is needed.
 */
object WakeKws {
    private const val TAG = "SonaWakeKws"
    const val DIR = "sona_kws"
    const val SAMPLE_RATE = 16000

    private const val ENCODER = "$DIR/encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    private const val DECODER = "$DIR/decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    private const val JOINER = "$DIR/joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    private const val TOKENS = "$DIR/tokens.txt"
    private const val KEYWORDS = "$DIR/keywords.txt"
    private const val BARGE_KEYWORDS = "$DIR/barge_keywords.txt"

    private val MODEL_FILES = listOf(
        ENCODER.substringAfterLast('/'),
        DECODER.substringAfterLast('/'),
        JOINER.substringAfterLast('/'),
        "tokens.txt",
        "keywords.txt",
        "barge_keywords.txt"
    )

    /** Keyword lines for "HEY SONA" and "SONA", in the model's BPE tokens.
     *  Must stay in step with [KEYWORDS] in app/src/main/assets/sona_kws/keywords.txt. */
    val keywordLines: List<String> = listOf("▁HE Y ▁SO N A", "▁SO N A")

    /** Keyword lines used while Sona speaks. Only the full "Hey Sona" phrase, to avoid echo wakes.
     *  Must stay in step with [BARGE_KEYWORDS] in app/src/main/assets/sona_kws/barge_keywords.txt. */
    val bargeKeywordLines: List<String> = listOf("▁HE Y ▁SO N A")

    /** Builds the spotter from the model files in app assets. */
    fun create(c: Context, bargeOnly: Boolean = false): KeywordSpotter {
        val config = KeywordSpotterConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(encoder = ENCODER, decoder = DECODER, joiner = JOINER),
                tokens = TOKENS,
                numThreads = 1,
                debug = false,
                provider = "cpu",
                modelType = "zipformer2"
            ),
            maxActivePaths = 4,
            keywordsFile = if (bargeOnly) BARGE_KEYWORDS else KEYWORDS,
            keywordsScore = 1.5f,
            keywordsThreshold = 0.25f,
            numTrailingBlanks = 2
        )
        return KeywordSpotter(assetManager = c.assets, config = config)
    }

    const val ERROR_MESSAGE =
        "Hey Sona could not start on this phone. Turn the wake word off and on again in Settings. If it still fails, reinstall the app."

    /** Decide whether to try listening again after a failure. A missing or broken model never retries. */
    fun shouldRetryAfterFailure(
        modelFailed: Boolean,
        modelPresent: Boolean,
        paused: Boolean,
        serviceRunning: Boolean
    ): Boolean = !modelFailed && modelPresent && !paused && serviceRunning

    /** True when the spotter returns one of Sona's wake phrases. */
    fun isWakeResult(keyword: String): Boolean {
        if (keyword.isBlank()) return false
        val clean = keyword.replace('▁', ' ').replace('_', ' ').trim()
        if (WakeWord.isWake(clean)) return true
        // Raw token-by-token output without word spaces, for example "▁HE Y ▁SO N A".
        val joined = clean.split(Regex("\\s+")).joinToString("").lowercase()
        return joined == "heysona" || joined == "sona"
    }

    /** True when all model files are inside the app assets. */
    fun modelPresent(c: Context): Boolean = try {
        val files = c.assets.list(DIR)?.toSet().orEmpty()
        MODEL_FILES.all { it in files }
    } catch (e: Exception) {
        Log.w(TAG, "wake model check failed", e)
        false
    }
}
