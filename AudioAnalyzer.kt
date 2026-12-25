package flux.audio

import android.content.Context
import android.media.*
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.*
import kotlinx.coroutines.*

/** Уровни 0..1 с шагом hopUs: [band][index], band: 0 бас, 1 средние, 2 все. */
class AudioTimeline(private val hopUs: Long, private val levels: Array<FloatArray>) {
    fun level(timeUs: Long, band: Int) = levels[band].getOrElse((timeUs / hopUs).toInt()) { 0f }
}

class AudioAnalyzer(private val context: Context) {
    private val n = 2048

    suspend fun analyze(uri: Uri): AudioTimeline = withContext(Dispatchers.Default) {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(context, uri, null)
            val track = (0 until ex.trackCount).first {
                ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/")
            }
            ex.selectTrack(track)
            var format = ex.getTrackFormat(track)
            val c = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = c
            c.configure(format, null, null, 0); c.start()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val window = FloatArray(n)
            var filled = 0; var total = 0L
            val out = List(3) { ArrayList<Float>() }
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            while (true) {
                ensureActive()
                if (!inputDone) {
                    val i = c.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val size = ex.readSampleData(c.getInputBuffer(i)!!, 0)
                        inputDone = size < 0
                        c.queueInputBuffer(i, 0, max(size, 0), max(ex.sampleTime, 0),
                            if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                        ex.advance()
                    }
                }
                val o = c.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    format = c.outputFormat
                    rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (o >= 0) {
                    val buf = c.getOutputBuffer(o)!!
                    buf.position(info.offset); buf.limit(info.offset + info.size)
                    val pcm = buf.order(ByteOrder.nativeOrder()).asShortBuffer() // PCM 16 бит
                    while (pcm.remaining() >= channels) {
                        var s = 0f
                        repeat(channels) { s += pcm.get() / 32768f }
                        window[filled++] = s / channels
                        total++
                        if (filled == n) {
                            val spec = spectrum(window)
                            out[0].add(energy(spec, rate, 30, 180))
                            out[1].add(energy(spec, rate, 180, 2500))
                            out[2].add(energy(spec, rate, 30, 16000))
                            filled = 0
                        }
                    }
                    c.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            AudioTimeline(n * 1_000_000L / rate, Array(3) { normalize(out[it]) })
        } finally {
            codec?.release(); ex.release()
        }
    }

    private fun energy(s: FloatArray, rate: Int, lo: Int, hi: Int): Float {
        var e = 0f
        val a = max(1, lo * n / rate); val b = min(n / 2 - 1, hi * n / rate)
        for (i in a..b) e += s[i] * s[i]
        return sqrt(e / (b - a + 1))
    }

    // нормировка по пику + мгновенная атака и быстрый спад
    private fun normalize(x: List<Float>): FloatArray {
        val peak = x.maxOrNull()?.takeIf { it > 0f } ?: 1f
        var env = 0f
        return FloatArray(x.size) { env = max(x[it] / peak, env * .6f); env }
    }

    private fun spectrum(x: FloatArray): FloatArray {
        val re = FloatArray(n) { x[it] * (.5f - .5f * cos(2 * PI.toFloat() * it / (n - 1))) }
        val im = FloatArray(n)
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) re[i] = re[j].also { re[j] = re[i] }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            for (i in 0 until n step len) for (k in 0 until len / 2) {
                val wr = cos(ang * k).toFloat(); val wi = sin(ang * k).toFloat()
                val a = i + k; val b = a + len / 2
                val vr = re[b] * wr - im[b] * wi; val vi = re[b] * wi + im[b] * wr
                re[b] = re[a] - vr; im[b] = im[a] - vi
                re[a] += vr; im[a] += vi
            }
            len = len shl 1
        }
        return FloatArray(n / 2) { hypot(re[it], im[it]) }
    }
}
