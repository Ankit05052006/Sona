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
    private const val STRICT_KEYWORDS = "$DIR/keywords_strict.txt"
    private const val BARGE_KEYWORDS = "$DIR/barge_keywords.txt"

    private val MODEL_FILES = listOf(
        ENCODER.substringAfterLast('/'),
        DECODER.substringAfterLast('/'),
        JOINER.substringAfterLast('/'),
        "tokens.txt",
        "keywords.txt",
        "barge_keywords.txt"
    )

    /** Keyword lines for "HEY SONA", "SONA", "OK SONA", and "OKAY SONA", in BPE tokens.
     *  Each line ends with ":boost #threshold". A higher boost and a lower threshold make
     *  quiet speech easier to catch.
     *  Must stay in step with [KEYWORDS] in app/src/main/assets/sona_kws/keywords.txt. */
    val keywordLines: List<String> = listOf(
        "▁HE Y ▁SO N A :2.0 #0.15",
        "▁SO N A :2.0 #0.15",
        "▁O K ▁SO N A :2.0 #0.15",
        "▁OKAY ▁SO N A :2.0 #0.15"
    )

    /** Keyword lines used while Sona speaks. Only the full "Hey Sona" phrase, to avoid echo wakes.
     *  Must stay in step with [BARGE_KEYWORDS] in app/src/main/assets/sona_kws/barge_keywords.txt. */
    val bargeKeywordLines: List<String> = listOf("▁HE Y ▁SO N A :2.0 #0.15")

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
            keywordsFile = if (bargeOnly) BARGE_KEYWORDS
            else if (Prefs.wakeStrict(c)) STRICT_KEYWORDS else KEYWORDS,
            keywordsScore = 2.0f,
            keywordsThreshold = 0.15f,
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
        // Drop the optional ":boost #threshold" part that can come back with the keyword.
        val bare = keyword.substringBefore(':').substringBefore('#')
        val clean = bare.replace('▁', ' ').replace('_', ' ').trim()
        if (WakeWord.isWake(clean)) return true
        // Raw token-by-token output without word spaces, for example "▁HE Y ▁SO N A".
        val joined = clean.split(Regex("\\s+")).joinToString("").lowercase()
        return joined == "heysona" || joined == "sona" || joined == "oksona" || joined == "okaysona"
    }

    // Noise-aware gain for quiet voices. The spotter hears very quiet speech weakly, so quiet
    // speech is lifted toward a target level. Background noise below the gate is never raised,
    // a loud chunk drops the gain at once, and a short gap between words holds the gain.
    const val TARGET_RMS = 0.06f
    const val MAX_GAIN = 4f
    private const val MIN_SPEECH_RMS = 0.006f
    private const val NOISE_FLOOR_START = 0.004f
    /** A chunk must be this many times above the noise floor to count as speech. */
    private const val SPEECH_GATE = 3.0f
    /** 6 frames = 600 ms gap hold between words. */
    private const val HOLD_FRAMES = 6
    private const val GAIN_UP_ALPHA = 0.35f
    private const val FLOOR_DOWN_ALPHA = 0.5f
    private const val FLOOR_UP_ALPHA = 0.02f

    /** Gain and noise floor for one listening session. */
    data class GainState(
        val gain: Float = 1f,
        val noiseFloor: Float = NOISE_FLOOR_START,
        val quietFrames: Int = 0
    )

    /** Root mean square level of 16-bit samples, in the range 0 to 1. */
    fun rms(pcm: ShortArray, count: Int = pcm.size): Float {
        if (count <= 0) return 0f
        var sum = 0.0
        for (i in 0 until count) {
            val v = pcm[i] / 32768.0
            sum += v * v
        }
        return kotlin.math.sqrt(sum / count).toFloat()
    }

    /** Next gain state from one 100 ms chunk. Noise is left alone; loud speech keeps gain 1. */
    fun nextGain(state: GainState, level: Float): GainState {
        if (level <= 0f) return quiet(state)
        val floor = state.noiseFloor
        val newFloor = if (level < floor) {
            floor + (level - floor) * FLOOR_DOWN_ALPHA
        } else {
            floor + (level - floor) * FLOOR_UP_ALPHA
        }
        val gate = maxOf(MIN_SPEECH_RMS, floor * SPEECH_GATE)
        if (level < gate) return quiet(state.copy(noiseFloor = newFloor))
        val want = (TARGET_RMS / level).coerceIn(1f, MAX_GAIN)
        // Go up slowly so a sudden noise burst is not lifted. Go down at once to avoid clipping.
        val next = if (want <= state.gain) want else state.gain + (want - state.gain) * GAIN_UP_ALPHA
        return GainState(next, newFloor, 0)
    }

    private fun quiet(state: GainState): GainState {
        val frames = state.quietFrames + 1
        return state.copy(quietFrames = frames, gain = if (frames >= HOLD_FRAMES) 1f else state.gain)
    }

    /** Copies samples to floats with the gain applied, clamped so nothing clips. */
    fun amplify(pcm: ShortArray, count: Int, gain: Float, out: FloatArray) {
        for (i in 0 until count) {
            val v = (pcm[i] * gain).coerceIn(-32768f, 32767f)
            out[i] = v / 32768f
        }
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
