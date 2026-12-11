package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import com.example.game.WorldTheme
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SoundEffect {
  STEP,
  JUMP,
  DOUBLE_JUMP,
  COIN,
  REWARD,
  SPRING,
  RESCUE,
  OOPS,
  LEVEL_CLEAR,
  WORLD_CHANGE,
}

data class MusicTrack(
  val id: String,
  val title: String,
  val rootMidiOffset: Int,
  val stepDurationSec: Double,
  val melodySteps: IntArray,
  val bassSteps: IntArray,
  val sparkleHarmony: Boolean,
)

/**
 * Pure Kotlin playlist synthesizer and mixer for Fun Kids World.
 * - Plays an endless, gapless playlist of original playful children's instrumental tracks
 * - Auto-recovers from track synthesis errors, AudioTrack underruns, and audio focus changes
 * - Prevents overlapping music tracks via a single-stream mutex and bounded SFX concurrency
 */
class CartoonPlaylistSequencer(
  private val tracks: List<MusicTrack> = defaultPlaylist(),
  private val stepSynthesizer: (MusicTrack, Int, Float) -> ShortArray = ::defaultSynthesizeStep,
) {
  companion object {
    const val SAMPLE_RATE = 22050
    const val STEPS_PER_TRACK = 64 // ~10–12s per joyful loop before advancing seamlessly

    fun defaultPlaylist(): List<MusicTrack> =
      listOf(
        MusicTrack(
          id = "sunny_meadow_hop",
          title = "Sunny Meadow Hop",
          rootMidiOffset = 0, // C Major
          stepDurationSec = 0.175,
          melodySteps =
            intArrayOf(
              0, 4, 7, 12, 9, 7, 4, 7,
              5, 9, 12, 14, 12, 9, 7, 4,
              0, 7, 12, 16, 14, 12, 9, 7,
              5, 7, 9, 12, 14, 12, 7, 12,
            ),
          bassSteps =
            intArrayOf(
              0, -1, 7, -1, 0, -1, 7, -1,
              5, -1, 12, -1, 5, -1, 7, -1,
              0, -1, 7, -1, 4, -1, 11, -1,
              5, -1, 7, -1, 0, -1, 7, -1,
            ),
          sparkleHarmony = true,
        ),
        MusicTrack(
          id = "bouncy_candy_parade",
          title = "Bouncy Candy Parade",
          rootMidiOffset = 5, // F Major
          stepDurationSec = 0.165,
          melodySteps =
            intArrayOf(
              0, 2, 4, 7, 9, 7, 4, 2,
              0, 4, 7, 12, 11, 9, 7, 4,
              5, 7, 9, 12, 14, 12, 9, 7,
              4, 7, 9, 11, 12, -1, 12, -1,
            ),
          bassSteps =
            intArrayOf(
              0, -1, 4, -1, 7, -1, 4, -1,
              0, -1, 7, -1, 5, -1, 2, -1,
              5, -1, 9, -1, 12, -1, 9, -1,
              7, -1, 2, -1, 0, -1, 7, -1,
            ),
          sparkleHarmony = false,
        ),
        MusicTrack(
          id = "jungle_bongo_boogie",
          title = "Jungle Bongo Boogie",
          rootMidiOffset = 7, // G Major
          stepDurationSec = 0.17,
          melodySteps =
            intArrayOf(
              0, 4, 7, 4, 9, 7, 4, 0,
              2, 5, 9, 5, 11, 9, 7, 4,
              0, 7, 12, 7, 14, 12, 9, 7,
              5, 4, 2, 4, 0, -1, 7, -1,
            ),
          bassSteps =
            intArrayOf(
              0, 0, 7, -1, 0, 0, 7, -1,
              2, -1, 7, -1, 5, -1, 7, -1,
              0, 0, 7, -1, 4, -1, 9, -1,
              5, -1, 7, -1, 0, -1, 0, -1,
            ),
          sparkleHarmony = true,
        ),
        MusicTrack(
          id = "rainbow_xylophone_sky",
          title = "Rainbow Xylophone Sky",
          rootMidiOffset = 2, // D Major
          stepDurationSec = 0.18,
          melodySteps =
            intArrayOf(
              12, 9, 7, 4, 7, 9, 12, -1,
              14, 12, 9, 7, 9, 11, 12, -1,
              16, 14, 12, 9, 7, 9, 12, 14,
              12, 9, 7, 4, 2, 4, 0, -1,
            ),
          bassSteps =
            intArrayOf(
              0, -1, 7, -1, 4, -1, 9, -1,
              5, -1, 12, -1, 7, -1, 11, -1,
              0, -1, 7, -1, 5, -1, 9, -1,
              7, -1, 2, -1, 0, -1, 7, -1,
            ),
          sparkleHarmony = true,
        ),
        MusicTrack(
          id = "starlight_animal_dance",
          title = "Starlight Animal Dance",
          rootMidiOffset = 4, // E Major
          stepDurationSec = 0.175,
          melodySteps =
            intArrayOf(
              0, 7, 4, 7, 9, 12, 9, 7,
              5, 9, 12, 9, 7, 4, 2, 4,
              0, 4, 7, 11, 12, 14, 12, 9,
              7, 5, 4, 2, 0, -1, 12, -1,
            ),
          bassSteps =
            intArrayOf(
              0, -1, 7, -1, 4, -1, 7, -1,
              5, -1, 9, -1, 7, -1, 2, -1,
              0, -1, 4, -1, 9, -1, 5, -1,
              7, -1, 2, -1, 0, -1, 7, -1,
            ),
          sparkleHarmony = false,
        ),
      )

    fun defaultSynthesizeStep(
      track: MusicTrack,
      stepIndex: Int,
      volume: Float,
    ): ShortArray {
      val clampedVol = volume.coerceIn(0f, 1f).toDouble()
      val count = (SAMPLE_RATE * track.stepDurationSec).toInt().coerceAtLeast(1)
      val out = ShortArray(count)
      if (clampedVol <= 0.001) return out

      val mIdx = stepIndex % track.melodySteps.size
      val bIdx = stepIndex % track.bassSteps.size

      val melRaw = track.melodySteps[mIdx]
      val bassRaw = track.bassSteps[bIdx]

      val melFreq =
        if (melRaw >= 0) 261.63 * 2.0.pow((melRaw + track.rootMidiOffset) / 12.0) else 0.0
      val bassFreq =
        if (bassRaw >= 0) 130.81 * 2.0.pow((bassRaw + track.rootMidiOffset) / 12.0) else 0.0
      val harmonyFreq =
        if (track.sparkleHarmony && melRaw >= 0 && stepIndex % 2 == 0) {
          261.63 * 2.0.pow((melRaw + 4 + track.rootMidiOffset) / 12.0)
        } else {
          0.0
        }

      // Gentle playful woodblock pulse on off-beats for cartoon bounce
      val hasTick = stepIndex % 4 == 2

      for (i in 0 until count) {
        val t = i.toDouble() / SAMPLE_RATE
        var mix = 0.0

        if (melFreq > 0.0) {
          val melEnv = exp(-12.5 * t) * (1.0 - exp(-240.0 * t))
          val fundamental = sin(2.0 * PI * melFreq * t)
          val harmonic = 0.22 * sin(2.0 * PI * melFreq * 2.0 * t)
          mix += (fundamental + harmonic) * melEnv * 0.16
        }

        if (harmonyFreq > 0.0) {
          val harmEnv = exp(-16.0 * t) * (1.0 - exp(-200.0 * t))
          mix += sin(2.0 * PI * harmonyFreq * t) * harmEnv * 0.055
        }

        if (bassFreq > 0.0) {
          val bassEnv = exp(-8.5 * t) * (1.0 - exp(-180.0 * t))
          mix += sin(2.0 * PI * bassFreq * t) * bassEnv * 0.12
        }

        if (hasTick) {
          val tickEnv = exp(-48.0 * t) * (1.0 - exp(-400.0 * t))
          mix += sin(2.0 * PI * 920.0 * t) * tickEnv * 0.035
        }

        val scaled = (mix * clampedVol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767)
        out[i] = scaled.toShort()
      }
      return out
    }
  }

  private var currentTrackIndex = 0
  private var currentStepInTrack = 0
  private var completedTracksCount = 0

  fun currentTrack(): MusicTrack = tracks[currentTrackIndex]

  fun getCompletedTrackCount(): Int = completedTracksCount

  fun getCurrentTrackIndex(): Int = currentTrackIndex

  fun getCurrentStepInTrack(): Int = currentStepInTrack

  /**
   * Produces the next seamless PCM chunk in the continuous playlist.
   * If a track fails to synthesize, automatically skips to the next healthy track with zero gaps.
   */
  fun nextStepPcm(volume: Float): Pair<MusicTrack, ShortArray> {
    var attempts = 0
    while (attempts < tracks.size) {
      val track = tracks[currentTrackIndex]
      try {
        val pcm = stepSynthesizer(track, currentStepInTrack, volume)
        currentStepInTrack += 1
        if (currentStepInTrack >= STEPS_PER_TRACK) {
          currentStepInTrack = 0
          currentTrackIndex = (currentTrackIndex + 1) % tracks.size
          completedTracksCount += 1
        }
        return track to pcm
      } catch (_: Throwable) {
        // Recover by advancing immediately to the next track in the playlist
        currentStepInTrack = 0
        currentTrackIndex = (currentTrackIndex + 1) % tracks.size
        attempts += 1
      }
    }
    // Ultimate silent fallback frame if all synthesizers failed
    return tracks[currentTrackIndex] to ShortArray(SAMPLE_RATE / 8)
  }

  fun skipToNextTrack(): MusicTrack {
    currentStepInTrack = 0
    currentTrackIndex = (currentTrackIndex + 1) % tracks.size
    return tracks[currentTrackIndex]
  }
}

/**
 * Full-featured audio engine managing:
 * - Continuous gapless looping playlist of original kid-friendly cartoon tracks
 * - Synchronized funny cartoon SFX mixed softly alongside music
 * - Independent Music ON/OFF, SFX ON/OFF, and Music Volume (0f..1f) controls
 * - Single-stream mutex + AudioFocus + automatic error/underrun recovery
 */
class CartoonSoundEngine(
  context: Context? = null,
) {
  companion object {
    private const val TAG = "CartoonSoundEngine"
    private const val SAMPLE_RATE = CartoonPlaylistSequencer.SAMPLE_RATE
  }

  private val scope =
    CoroutineScope(
      SupervisorJob() +
        Dispatchers.Default +
        CoroutineExceptionHandler { _, throwable ->
          Log.w(TAG, "Audio engine recovered from transient error: ${throwable.message}")
        }
    )

  private val sequencer = CartoonPlaylistSequencer()
  private val streamMutex = Mutex()
  private val sfxPermits = Semaphore(4)
  private val activeStreamGeneration = AtomicInteger(0)

  private val musicEnabled = AtomicBoolean(true)
  private val sfxEnabled = AtomicBoolean(true)
  private val activeInForeground = AtomicBoolean(true)
  private val audioFocusGranted = AtomicBoolean(true)
  private val musicVolume = AtomicReference(0.75f)
  @Volatile private var currentWorld: WorldTheme = WorldTheme.JUNGLE

  private val _currentTrackTitle = MutableStateFlow(sequencer.currentTrack().title)
  val currentTrackTitle: StateFlow<String> = _currentTrackTitle.asStateFlow()

  private var musicJob: Job? = null
  private val audioManager: AudioManager? =
    context?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private var focusRequest: AudioFocusRequest? = null

  private val focusListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      when (focusChange) {
        AudioManager.AUDIOFOCUS_GAIN,
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
          audioFocusGranted.set(true)
          ensureMusicRunning()
        }
        AudioManager.AUDIOFOCUS_LOSS,
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
          audioFocusGranted.set(false)
        }
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
          // Keep playing softly during transient notifications
          audioFocusGranted.set(true)
        }
      }
    }

  // Pre-synthesized short PCM buffers mixed softly so SFX never overpower music
  private val sfxCache: Map<SoundEffect, ShortArray> by lazy {
    mapOf(
      SoundEffect.STEP to synthesizeStepTick(0.045, 0.08),
      SoundEffect.JUMP to synthesizeSlide(310.0, 680.0, 0.13, 0.22),
      SoundEffect.DOUBLE_JUMP to synthesizeChirp(520.0, 960.0, 0.13, 0.21),
      SoundEffect.COIN to synthesizeTwoTone(987.77, 1318.51, 0.05, 0.10, 0.22),
      SoundEffect.REWARD to synthesizeArpeggio(listOf(523.25, 659.25, 783.99, 1046.50), 0.05, 0.22),
      SoundEffect.SPRING to synthesizeWobbleSpring(0.26, 0.24),
      SoundEffect.RESCUE to synthesizeArpeggio(listOf(440.0, 587.33, 880.0, 1174.66), 0.06, 0.24),
      SoundEffect.OOPS to synthesizeSlide(600.0, 210.0, 0.24, 0.22),
      SoundEffect.LEVEL_CLEAR to
        synthesizeArpeggio(listOf(523.25, 659.25, 783.99, 1046.50, 783.99, 1046.50), 0.08, 0.26),
      SoundEffect.WORLD_CHANGE to
        synthesizeArpeggio(listOf(392.0, 523.25, 659.25, 783.99), 0.055, 0.20),
    )
  }

  fun startMusic() {
    requestAudioFocus()
    ensureMusicRunning()
  }

  private fun ensureMusicRunning() {
    if (musicJob?.isActive == true) return
    val myGeneration = activeStreamGeneration.incrementAndGet()
    musicJob =
      scope.launch {
        streamMutex.withLock {
          while (isActive && activeStreamGeneration.get() == myGeneration) {
            var track: AudioTrack? = null
            try {
              if (!shouldPlayMusic()) {
                delay(120)
                continue
              }

              val minBuf =
                AudioTrack.getMinBufferSize(
                  SAMPLE_RATE,
                  AudioFormat.CHANNEL_OUT_MONO,
                  AudioFormat.ENCODING_PCM_16BIT,
                )
              if (minBuf <= 0) {
                delay(400)
                continue
              }

              val bufferBytes = maxOf(minBuf * 2, SAMPLE_RATE / 2)
              track =
                AudioTrack.Builder()
                  .setAudioAttributes(
                    AudioAttributes.Builder()
                      .setUsage(AudioAttributes.USAGE_GAME)
                      .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                      .build()
                  )
                  .setAudioFormat(
                    AudioFormat.Builder()
                      .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                      .setSampleRate(SAMPLE_RATE)
                      .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                      .build()
                  )
                  .setBufferSizeInBytes(bufferBytes)
                  .setTransferMode(AudioTrack.MODE_STREAM)
                  .build()

              track.play()

              while (
                isActive &&
                  activeStreamGeneration.get() == myGeneration &&
                  shouldPlayMusic()
              ) {
                // Verify AudioTrack did not unexpectedly stop
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                  track.play()
                }
                val (activeTrack, barPcm) = sequencer.nextStepPcm(musicVolume.get())
                if (_currentTrackTitle.value != activeTrack.title) {
                  _currentTrackTitle.value = activeTrack.title
                }
                val written = track.write(barPcm, 0, barPcm.size)
                if (written < 0) {
                  // Recover stream on write error and advance cleanly
                  Log.w(TAG, "AudioTrack write returned $written, recovering stream...")
                  break
                }
              }
            } catch (t: Throwable) {
              Log.w(TAG, "Music stream auto-recovering: ${t.message}")
              sequencer.skipToNextTrack()
              delay(250)
            } finally {
              try {
                track?.pause()
                track?.flush()
                track?.release()
              } catch (_: Throwable) {}
            }
          }
        }
      }
  }

  private fun shouldPlayMusic(): Boolean =
    musicEnabled.get() &&
      activeInForeground.get() &&
      audioFocusGranted.get() &&
      musicVolume.get() > 0.005f

  fun setMusicEnabled(enabled: Boolean) {
    musicEnabled.set(enabled)
    if (enabled && activeInForeground.get()) {
      requestAudioFocus()
      ensureMusicRunning()
    }
  }

  fun setSfxEnabled(enabled: Boolean) {
    sfxEnabled.set(enabled)
  }

  fun setMusicVolume(volume: Float) {
    musicVolume.set(volume.coerceIn(0f, 1f))
    if (musicVolume.get() > 0.005f && musicEnabled.get() && activeInForeground.get()) {
      ensureMusicRunning()
    }
  }

  fun setForegroundActive(active: Boolean) {
    activeInForeground.set(active)
    if (active) {
      requestAudioFocus()
      ensureMusicRunning()
    }
  }

  fun setWorldTheme(world: WorldTheme) {
    currentWorld = world
  }

  fun playEffect(effect: SoundEffect) {
    if (!sfxEnabled.get() || !activeInForeground.get()) return
    if (!sfxPermits.tryAcquire()) return

    scope.launch {
      var track: AudioTrack? = null
      try {
        val samples = sfxCache[effect] ?: return@launch
        val byteCount = samples.size * 2
        track =
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setBufferSizeInBytes(byteCount)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        delay(((samples.size * 1000L) / SAMPLE_RATE) + 35L)
      } catch (_: Throwable) {
        // Ignore gracefully on environments without audio sink
      } finally {
        try {
          track?.stop()
          track?.release()
        } catch (_: Throwable) {}
        sfxPermits.release()
      }
    }
  }

  private fun requestAudioFocus() {
    val am = audioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val req =
          focusRequest
            ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
              .setAudioAttributes(
                AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_GAME)
                  .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                  .build()
              )
              .setAcceptsDelayedFocusGain(true)
              .setOnAudioFocusChangeListener(focusListener)
              .build()
              .also { focusRequest = it }
        val res = am.requestAudioFocus(req)
        audioFocusGranted.set(res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
      } else {
        @Suppress("DEPRECATION")
        val res =
          am.requestAudioFocus(
            focusListener,
            AudioManager.STREAM_MUSIC,
            AudioManager.AUDIOFOCUS_GAIN,
          )
        audioFocusGranted.set(res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
      }
    } catch (_: Throwable) {
      audioFocusGranted.set(true)
    }
  }

  private fun abandonAudioFocus() {
    val am = audioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        focusRequest?.let { am.abandonAudioFocusRequest(it) }
      } else {
        @Suppress("DEPRECATION")
        am.abandonAudioFocus(focusListener)
      }
    } catch (_: Throwable) {}
  }

  fun release() {
    activeStreamGeneration.incrementAndGet()
    musicJob?.cancel()
    abandonAudioFocus()
    scope.cancel()
  }

  private fun synthesizeStepTick(durationSec: Double, volume: Double): ShortArray {
    val count = (SAMPLE_RATE * durationSec).toInt()
    val out = ShortArray(count)
    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val env = exp(-75.0 * t) * (1.0 - exp(-350.0 * t))
      val wave = sin(2.0 * PI * 420.0 * t)
      out[i] = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthesizeSlide(
    startFreq: Double,
    endFreq: Double,
    durationSec: Double,
    volume: Double,
  ): ShortArray {
    val count = (SAMPLE_RATE * durationSec).toInt()
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val progress = i.toDouble() / count
      val freq = startFreq + (endFreq - startFreq) * progress
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val env = (1.0 - progress) * (1.0 - exp(-60.0 * (i.toDouble() / SAMPLE_RATE)))
      out[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthesizeChirp(
    f1: Double,
    f2: Double,
    durationSec: Double,
    volume: Double,
  ): ShortArray {
    val count = (SAMPLE_RATE * durationSec).toInt()
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val p = i.toDouble() / count
      val freq = if (p < 0.45) f1 else f2
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val env = 1.0 - p * 0.85
      out[i] =
        ((sin(phase) * 0.8 + sin(phase * 2.0) * 0.2) * env * volume * Short.MAX_VALUE)
          .toInt()
          .coerceIn(-32767, 32767)
          .toShort()
    }
    return out
  }

  private fun synthesizeTwoTone(
    f1: Double,
    f2: Double,
    d1: Double,
    d2: Double,
    volume: Double,
  ): ShortArray {
    val c1 = (SAMPLE_RATE * d1).toInt()
    val c2 = (SAMPLE_RATE * d2).toInt()
    val out = ShortArray(c1 + c2)
    for (i in 0 until c1) {
      val t = i.toDouble() / SAMPLE_RATE
      val env = exp(-8.0 * t)
      out[i] = (sin(2.0 * PI * f1 * t) * env * volume * Short.MAX_VALUE).toInt().toShort()
    }
    for (i in 0 until c2) {
      val t = i.toDouble() / SAMPLE_RATE
      val env = exp(-12.0 * t)
      out[c1 + i] = (sin(2.0 * PI * f2 * t) * env * volume * Short.MAX_VALUE).toInt().toShort()
    }
    return out
  }

  private fun synthesizeArpeggio(
    notes: List<Double>,
    noteDurationSec: Double,
    volume: Double,
  ): ShortArray {
    val perNote = (SAMPLE_RATE * noteDurationSec).toInt()
    val out = ShortArray(perNote * notes.size)
    notes.forEachIndexed { idx, freq ->
      val offset = idx * perNote
      for (i in 0 until perNote) {
        val t = i.toDouble() / SAMPLE_RATE
        val env = exp(-10.0 * t) * (1.0 - exp(-200.0 * t))
        val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * freq * 2.0 * t)
        out[offset + i] =
          (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
      }
    }
    return out
  }

  private fun synthesizeWobbleSpring(durationSec: Double, volume: Double): ShortArray {
    val count = (SAMPLE_RATE * durationSec).toInt()
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val p = i.toDouble() / count
      val freq = 340.0 + 380.0 * p + 120.0 * sin(2.0 * PI * 24.0 * t)
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val env = 1.0 - p * 0.75
      out[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }
}
