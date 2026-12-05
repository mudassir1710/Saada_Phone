package com.saadaphone.app.audio

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Writes standard 16-bit mono PCM WAV files for local confirmation and test audio storage.
 */
object WavFileHelper {

    fun writePcm16MonoWav(file: File, samples: ShortArray, sampleRateHz: Int = 16_000) {
        file.parentFile?.mkdirs()
        val dataSize = samples.size * 2
        val totalFileSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalFileSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(1) // Mono
            putInt(sampleRateHz)
            putInt(sampleRateHz * 2) // ByteRate = SampleRate * NumChannels * BitsPerSample/8
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            pcmBytes.putShort(s)
        }

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBytes.array())
            out.flush()
        }
    }

    fun readPcm16MonoWav(file: File): ShortArray? {
        if (!file.exists() || file.length() < 44) return null
        val bytes = file.readBytes()
        if (bytes.size < 44) return null
        val dataBytes = bytes.size - 44
        val count = dataBytes / 2
        val buf = ByteBuffer.wrap(bytes, 44, count * 2).order(ByteOrder.LITTLE_ENDIAN)
        return ShortArray(count) { buf.short }
    }
}
