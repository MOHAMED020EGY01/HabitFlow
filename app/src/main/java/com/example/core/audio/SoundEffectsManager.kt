package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.R

object SoundEffectsManager {
    private var soundPool: SoundPool? = null
    private var applauseSoundId: Int = 0
    private var isSoundPoolLoaded = false

    fun init(context: Context) {
        if (soundPool != null) return

        try {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            soundPool = SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(audioAttributes)
                .build()

            soundPool?.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0 && sampleId == applauseSoundId) {
                    isSoundPoolLoaded = true
                }
            }

            applauseSoundId = soundPool?.load(context, R.raw.applause, 1) ?: 0
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Plays the applause sound effect.
     * Uses SoundPool if loaded, or MediaPlayer fallback, or AudioTrack clap synthesizer fallback.
     */
    fun playApplause(context: Context) {
        init(context)

        // Try SoundPool first
        if (isSoundPoolLoaded && applauseSoundId != 0) {
            soundPool?.play(applauseSoundId, 1.0f, 1.0f, 1, 0, 1.0f)
            return
        }

        // MediaPlayer fallback
        try {
            val mp = MediaPlayer.create(context, R.raw.applause)
            if (mp != null) {
                mp.setOnCompletionListener { player ->
                    player.release()
                }
                mp.start()
                return
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Final fallback: Synthetic AudioTrack cheer clap
        playSyntheticClap()
    }

    private fun playSyntheticClap() {
        Thread {
            try {
                val sampleRate = 44100
                val durationSec = 1.0
                val numSamples = (sampleRate * durationSec).toInt()
                val buffer = ShortArray(numSamples)
                val rand = java.util.Random()
                
                var t = 0.05
                val clapTimes = mutableListOf<Double>()
                while (t < durationSec - 0.1) {
                    clapTimes.add(t)
                    t += 0.02 + rand.nextDouble() * 0.04
                }

                for (i in 0 until numSamples) {
                    val sec = i.toDouble() / sampleRate
                    var sampleVal = 0.0
                    for (ct in clapTimes) {
                        val dt = sec - ct
                        if (dt in 0.0..0.06) {
                            val env = Math.exp(-dt * 65.0)
                            val noise = rand.nextDouble() * 2.0 - 1.0
                            sampleVal += noise * env * 0.3
                        }
                    }
                    val shortVal = (Math.max(-1.0, Math.min(1.0, sampleVal * 1.5)) * 28000).toInt().toShort()
                    buffer[i] = shortVal
                }

                val minBufSize = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(Math.max(minBufSize, buffer.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(buffer, 0, buffer.size)
                audioTrack.play()
                
                Thread.sleep(1100)
                audioTrack.stop()
                audioTrack.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun release() {
        try {
            soundPool?.release()
            soundPool = null
            isSoundPoolLoaded = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
