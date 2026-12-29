package com.sona.assistant

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig

/** On-device keyword spotter for "Hey Sona", "OK Sona" and "Okay Sona". */
object WakeKws {
    private const val TAG = "SonaWakeKws"
    const val DIR = "sona_kws"
    const val SAMPLE_RATE = 16000

    private const val ENCODER = "$DIR/encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    private const val DECODER = "$DIR/decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    private const val JOINER = "$DIR/joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    private const val TOKENS = "$DIR/tokens.txt"
    private const val KEYWORDS = "$DIR/keywords.txt"
    private const val KEYWORDS_HIGH = "$DIR/keywords_high.txt"
    private const val KEYWORDS_LOW = "$DIR/keywords_low.txt"
    private const val STRICT_KEYWORDS = "$DIR/keywords_strict.txt"
    private const val BARGE_KEYWORDS = "$DIR/barge_keywords.txt"

    private val MODEL_FILES = listOf(
        ENCODER.substringAfterLast('/'),
        DECODER.substringAfterLast('/'),
        JOINER.substringAfterLast('/'),
        "tokens.txt",
        "keywords.txt",
        "keywords_high.txt",
        "keywords_low.txt",
        "keywords_strict.txt",
        "barge_keywords.txt"
    )

    private fun phraseLines(heyThreshold: String, okThreshold: String): List<String> = listOf(
        "▁HE Y ▁SO N A :2.0 #$heyThreshold",
        "▁O K ▁SO N A :2.0 #$okThreshold",
        "▁OKAY ▁SO N A :2.0 #$okThreshold"
    )

    // Trigger thresholds near the model default (0.25). Lower values fire on background voices.
    // High sensitivity fires more easily. Low sensitivity needs a clearer voice.
    val keywordLines: List<String> = phraseLines("0.22", "0.20")
    val highKeywordLines: List<String> = phraseLines("0.16", "0.15")
    val lowKeywordLines: List<String> = phraseLines("0.33", "0.30")
    val strictKeywordLines: List<String> = phraseLines("0.35", "0.32")
    val bargeKeywordLines: List<String> = listOf("▁HE Y ▁SO N A :2.0 #0.35")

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
            else if (Prefs.wakeStrict(c)) STRICT_KEYWORDS
            else when (Prefs.wakeSensitivity(c)) {
                Prefs.SENSITIVITY_HIGH -> KEYWORDS_HIGH
                Prefs.SENSITIVITY_LOW -> KEYWORDS_LOW
                else -> KEYWORDS
            },
            keywordsScore = 1.5f,
            keywordsThreshold = 0.25f,
            numTrailingBlanks = 2
        )
        return KeywordSpotter(assetManager = c.assets, config = config)
    }

    const val ERROR_MESSAGE =
        "Hey Sona could not start on this phone. Turn the wake word off and on again in Settings. If it still fails, reinstall the app."

    fun shouldRetryAfterFailure(
        modelFailed: Boolean,
        modelPresent: Boolean,
        paused: Boolean,
        serviceRunning: Boolean
    ): Boolean = !modelFailed && modelPresent && !paused && serviceRunning

    fun isWakeResult(keyword: String): Boolean {
        if (keyword.isBlank()) return false
        val bare = keyword.substringBefore(':').substringBefore('#')
        val clean = bare.replace('▁', ' ').replace('_', ' ').trim()
        if (WakeWord.isWake(clean)) return true
        val joined = clean.split(Regex("\\s+")).joinToString("").lowercase()
        return joined == "heysona" || joined == "sona" || joined == "oksona" || joined == "okaysona"
    }

    const val TARGET_RMS = 0.06f
    const val MAX_GAIN = 2f
    private const val MIN_SPEECH_RMS = 0.0008f
    private const val NOISE_FLOOR_START = 0.004f
    private const val SPEECH_GATE = 2.0f
    private const val HOLD_FRAMES = 8
    private const val GAIN_UP_ALPHA = 0.5f
    private const val FLOOR_DOWN_ALPHA = 0.5f
    private const val FLOOR_UP_ALPHA = 0.02f

    data class GainState(
        val gain: Float = 1f,
        val noiseFloor: Float = NOISE_FLOOR_START,
        val quietFrames: Int = 0
    )

    fun rms(pcm: ShortArray, count: Int = pcm.size): Float {
        if (count <= 0) return 0f
        var sum = 0.0
        for (i in 0 until count) {
            val v = pcm[i] / 32768.0
            sum += v * v
        }
        return kotlin.math.sqrt(sum / count).toFloat()
    }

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
        val next = if (want <= state.gain) want else state.gain + (want - state.gain) * GAIN_UP_ALPHA
        return GainState(next, newFloor, 0)
    }

    private fun quiet(state: GainState): GainState {
        val frames = state.quietFrames + 1
        return state.copy(quietFrames = frames, gain = if (frames >= HOLD_FRAMES) 1f else state.gain)
    }

    fun amplify(pcm: ShortArray, count: Int, gain: Float, out: FloatArray) {
        for (i in 0 until count) {
            val v = (pcm[i] * gain).coerceIn(-32768f, 32767f)
            out[i] = v / 32768f
        }
    }

    fun modelPresent(c: Context): Boolean = try {
        val files = c.assets.list(DIR)?.toSet().orEmpty()
        MODEL_FILES.all { it in files }
    } catch (e: Exception) {
        Log.w(TAG, "wake model check failed", e)
        false
    }

}
