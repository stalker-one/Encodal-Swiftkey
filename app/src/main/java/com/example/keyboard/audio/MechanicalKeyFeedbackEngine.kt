package com.example.keyboard.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class KeySoundProfile(val id: String, val label: String, val description: String) {
    THOCKY("thocky", "Thocky", "Deep cushioned mechanical thock"),
    CLICKY("clicky", "Clicky", "Crisp tactile switch click"),
    SOFT("soft", "Soft", "Quiet muted laptop tap");

    companion object {
        fun fromId(id: String?): KeySoundProfile {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: THOCKY
        }
    }
}

enum class KeySoundType {
    LETTER,
    SPACEBAR,
    BACKSPACE,
    ENTER,
    MODIFIER,
    LONG_PRESS
}

/**
 * Low-latency mechanical keypress sound synthesizer (via SoundPool + generated WAV bursts)
 * and differentiated tactile haptic feedback controller.
 */
class MechanicalKeyFeedbackEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val vibrator: Vibrator? = resolveVibrator(appContext)

    private val soundPool: SoundPool? = runCatching {
        SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
    }.getOrNull()

    private val loadedSounds = HashMap<Pair<KeySoundProfile, KeySoundType>, Int>()
    private val soundReady = HashSet<Int>()

    @Volatile
    private var preparedProfile: KeySoundProfile? = null

    init {
        soundPool?.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(soundReady) { soundReady.add(sampleId) }
            }
        }
    }

    suspend fun prepareProfile(profile: KeySoundProfile) = withContext(Dispatchers.IO) {
        if (soundPool == null || preparedProfile == profile) return@withContext
        val dir = File(appContext.cacheDir, "mech_keys_${profile.id}").apply { mkdirs() }
        KeySoundType.entries.forEach { type ->
            val key = profile to type
            if (loadedSounds.containsKey(key)) return@forEach
            val file = File(dir, "${type.name.lowercase()}.wav")
            if (!file.exists() || file.length() < 44L) {
                val wavBytes = synthesizeKeyWavBytes(profile, type)
                runCatching {
                    FileOutputStream(file).use { it.write(wavBytes) }
                }
            }
            if (file.exists()) {
                val id = runCatching { soundPool.load(file.absolutePath, 1) }.getOrDefault(0)
                if (id != 0) {
                    synchronized(loadedSounds) { loadedSounds[key] = id }
                }
            }
        }
        preparedProfile = profile
    }

    fun playFeedback(
        view: View,
        hapticEnabled: Boolean,
        hapticIntensityLevel: Int,
        soundEnabled: Boolean,
        soundVolume: Float,
        soundProfile: KeySoundProfile,
        type: KeySoundType = KeySoundType.LETTER
    ) {
        if (hapticEnabled) {
            performTactileHaptic(view, hapticIntensityLevel, type)
        }
        if (soundEnabled) {
            playMechanicalSound(view, soundVolume, soundProfile, type)
        }
    }

    private fun performTactileHaptic(view: View, intensityLevel: Int, type: KeySoundType) {
        val level = intensityLevel.coerceIn(1, 3)
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            val handled = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val effectId = when {
                        type == KeySoundType.LONG_PRESS -> VibrationEffect.EFFECT_HEAVY_CLICK
                        type == KeySoundType.ENTER || type == KeySoundType.SPACEBAR -> when (level) {
                            1 -> VibrationEffect.EFFECT_TICK
                            3 -> VibrationEffect.EFFECT_HEAVY_CLICK
                            else -> VibrationEffect.EFFECT_CLICK
                        }
                        level == 1 -> VibrationEffect.EFFECT_TICK
                        level == 3 -> VibrationEffect.EFFECT_HEAVY_CLICK
                        else -> VibrationEffect.EFFECT_CLICK
                    }
                    vib.vibrate(VibrationEffect.createPredefined(effectId))
                    true
                } else {
                    val durationMs = when (type) {
                        KeySoundType.SPACEBAR, KeySoundType.ENTER -> (8L + level * 6L)
                        KeySoundType.LONG_PRESS -> (12L + level * 6L)
                        KeySoundType.MODIFIER, KeySoundType.BACKSPACE -> (5L + level * 4L)
                        KeySoundType.LETTER -> (6L + level * 5L)
                    }
                    val amplitude = when (level) {
                        1 -> 85
                        2 -> 155
                        else -> 235
                    }
                    vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
                    true
                }
            }.getOrDefault(false)
            if (handled) return
        }

        val constant = when {
            type == KeySoundType.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            level == 1 -> HapticFeedbackConstants.CLOCK_TICK
            level == 3 -> HapticFeedbackConstants.VIRTUAL_KEY
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(constant)
    }

    private fun playMechanicalSound(
        view: View,
        volume: Float,
        profile: KeySoundProfile,
        type: KeySoundType
    ) {
        val clampedVol = volume.coerceIn(0.05f, 1.0f)
        val typeGain = when (type) {
            KeySoundType.SPACEBAR -> 1.0f
            KeySoundType.ENTER -> 0.96f
            KeySoundType.BACKSPACE -> 0.85f
            KeySoundType.MODIFIER -> 0.78f
            KeySoundType.LONG_PRESS -> 0.72f
            KeySoundType.LETTER -> 0.88f
        }
        val pool = soundPool
        val sampleId = synchronized(loadedSounds) { loadedSounds[profile to type] ?: 0 }
        val isReady = sampleId != 0 && synchronized(soundReady) { sampleId in soundReady }

        if (pool != null && isReady) {
            val pitchJitter = if (type == KeySoundType.LETTER) {
                0.96f + Random.nextFloat() * 0.08f
            } else {
                1.0f
            }
            val finalVol = (clampedVol * typeGain).coerceIn(0.05f, 1.0f)
            pool.play(sampleId, finalVol, finalVol, 1, 0, pitchJitter)
            return
        }

        // Graceful fallback before SoundPool finishes initial async load
        val am = audioManager
        if (am != null) {
            val effect = when (type) {
                KeySoundType.BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
                KeySoundType.SPACEBAR -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeySoundType.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            runCatching { am.playSoundEffect(effect, clampedVol * typeGain) }
        } else {
            view.playSoundEffect(SoundEffectConstants.CLICK)
        }
    }

    fun release() {
        runCatching { soundPool?.release() }
    }

    companion object {
        private const val SAMPLE_RATE = 22050

        private fun resolveVibrator(context: Context): Vibrator? {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }

        /**
         * Generates a short, realistic multi-layer mechanical switch WAV burst
         * (transient click + damped body resonance + subtle noise burst).
         */
        fun synthesizeKeyWavBytes(profile: KeySoundProfile, type: KeySoundType): ByteArray {
            val durationMs = when (type) {
                KeySoundType.SPACEBAR -> 34
                KeySoundType.ENTER -> 26
                KeySoundType.BACKSPACE -> 20
                KeySoundType.MODIFIER -> 14
                KeySoundType.LONG_PRESS -> 16
                KeySoundType.LETTER -> 18
            }
            val numSamples = (SAMPLE_RATE * durationMs) / 1000
            val samples = ShortArray(numSamples)

            val baseBodyHz = when (profile) {
                KeySoundProfile.THOCKY -> when (type) {
                    KeySoundType.SPACEBAR -> 115.0
                    KeySoundType.ENTER -> 150.0
                    KeySoundType.BACKSPACE -> 165.0
                    KeySoundType.MODIFIER -> 210.0
                    else -> 185.0
                }
                KeySoundProfile.CLICKY -> when (type) {
                    KeySoundType.SPACEBAR -> 180.0
                    KeySoundType.ENTER -> 240.0
                    KeySoundType.BACKSPACE -> 270.0
                    else -> 320.0
                }
                KeySoundProfile.SOFT -> when (type) {
                    KeySoundType.SPACEBAR -> 130.0
                    KeySoundType.ENTER -> 165.0
                    else -> 200.0
                }
            }

            val clickHz = when (profile) {
                KeySoundProfile.THOCKY -> 1450.0
                KeySoundProfile.CLICKY -> 3100.0
                KeySoundProfile.SOFT -> 950.0
            }

            val clickMix = when (profile) {
                KeySoundProfile.THOCKY -> 0.42
                KeySoundProfile.CLICKY -> 0.72
                KeySoundProfile.SOFT -> 0.18
            }

            val noiseMix = when (profile) {
                KeySoundProfile.THOCKY -> 0.24
                KeySoundProfile.CLICKY -> 0.34
                KeySoundProfile.SOFT -> 0.14
            }

            val decayRate = when (profile) {
                KeySoundProfile.THOCKY -> 170.0
                KeySoundProfile.CLICKY -> 240.0
                KeySoundProfile.SOFT -> 210.0
            }

            val rng = Random(profile.ordinal * 100 + type.ordinal)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / SAMPLE_RATE.toDouble()
                val attack = (i / 10.0).coerceAtMost(1.0)
                val bodyEnv = exp(-t * decayRate)
                val clickEnv = exp(-t * 920.0)
                val secondBumpEnv = if (type == KeySoundType.ENTER && t > 0.008) {
                    exp(-(t - 0.008) * 650.0) * 0.5
                } else 0.0

                val body = sin(2.0 * PI * baseBodyHz * t) * bodyEnv
                val overtone = sin(2.0 * PI * (baseBodyHz * 2.15) * t) * exp(-t * decayRate * 1.9) * 0.28
                val click = sin(2.0 * PI * clickHz * t) * (clickEnv + secondBumpEnv) * clickMix
                val noise = (rng.nextDouble() * 2.0 - 1.0) * clickEnv * noiseMix

                val raw = (body * 0.65 + overtone + click + noise) * attack * 0.85
                val clamped = raw.coerceIn(-1.0, 1.0)
                samples[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
            }
            return encodePcm16Wav(samples, SAMPLE_RATE)
        }

        private fun encodePcm16Wav(samples: ShortArray, sampleRate: Int): ByteArray {
            val dataSize = samples.size * 2
            val out = ByteArrayOutputStream(44 + dataSize)
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(36 + dataSize)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16) // PCM chunk size
            header.putShort(1) // AudioFormat = PCM
            header.putShort(1) // Mono
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2) // ByteRate
            header.putShort(2) // BlockAlign
            header.putShort(16) // BitsPerSample
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataSize)
            out.write(header.array())

            val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            samples.forEach { pcm.putShort(it) }
            out.write(pcm.array())
            return out.toByteArray()
        }
    }
}
