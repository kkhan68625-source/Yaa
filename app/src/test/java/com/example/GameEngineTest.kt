package com.example

import com.example.audio.CartoonPlaylistSequencer
import com.example.audio.SoundEffect
import com.example.data.GameSettings
import com.example.data.InMemoryGameSettingsStore
import com.example.game.AnimalType
import com.example.game.BoyExpression
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.LevelGenerator
import com.example.game.WorldTheme
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

  @Test
  fun `game automatically transitions from loading to auto-play without user input`() {
    val engine = GameEngine(random = Random(42))
    assertEquals(GamePhase.LOADING, engine.getSnapshot().phase)
    assertTrue(engine.getSnapshot().autoPlayEnabled)
    assertTrue(engine.getSnapshot().musicEnabled)
    assertTrue(engine.getSnapshot().sfxEnabled)

    // Advance 1.4 seconds without any user interaction
    repeat(90) { engine.step(0.016f) }
    val snap = engine.getSnapshot()
    assertEquals(GamePhase.PLAYING, snap.phase)
    assertTrue("Boy should advance automatically", snap.boy.x > 16f)
  }

  @Test
  fun `auto play runs endlessly across multiple levels, collects coins, and triggers synchronized SFX`() {
    val sounds = mutableListOf<SoundEffect>()
    val worlds = mutableListOf<WorldTheme>()
    val engine =
      GameEngine(
        random = Random(123),
        onSoundEffect = { sounds.add(it) },
        onWorldChanged = { worlds.add(it) },
      )

    var maxLevel = 1
    var sawLevelClear = false
    repeat(7500) {
      val snap = engine.step(0.016f)
      if (snap.levelNumber > maxLevel) maxLevel = snap.levelNumber
      if (snap.phase == GamePhase.LEVEL_CLEAR) sawLevelClear = true
    }

    val finalSnap = engine.getSnapshot()
    assertTrue("Should observe level clear celebration", sawLevelClear)
    assertTrue("Should auto-advance through multiple levels (reached $maxLevel)", maxLevel >= 4)
    assertTrue("Should collect many coins and rewards (${finalSnap.coinsCollected})", finalSnap.coinsCollected >= 15)
    assertTrue("Should emit running footstep SFX", sounds.contains(SoundEffect.STEP))
    assertTrue("Should emit jump SFX", sounds.contains(SoundEffect.JUMP))
    assertTrue("Should emit coin SFX", sounds.contains(SoundEffect.COIN))
    assertTrue("Should emit level clear SFX", sounds.contains(SoundEffect.LEVEL_CLEAR))
    assertTrue("Should emit world change SFX", sounds.contains(SoundEffect.WORLD_CHANGE))
    assertTrue("Should visit multiple worlds ($worlds)", worlds.distinct().size >= 3)
  }

  @Test
  fun `world generator picks randomly across all 6 cartoon worlds without repeating back-to-back`() {
    var prev: WorldTheme? = null
    val visited = mutableSetOf<WorldTheme>()
    for (seed in 1..60) {
      val next = LevelGenerator.pickNextWorld(prev, Random(seed * 31))
      assertNotEquals(prev, next)
      visited.add(next)
      prev = next
    }
    assertEquals(
      setOf(
        WorldTheme.JUNGLE,
        WorldTheme.VILLAGE,
        WorldTheme.PLAYGROUND,
        WorldTheme.CANDY,
        WorldTheme.RAINBOW,
        WorldTheme.FANTASY,
      ),
      visited,
    )
  }

  @Test
  fun `auto recovery restarts seamlessly if manual mode falls or fails`() {
    val engine = GameEngine(random = Random(99))
    repeat(90) { engine.step(0.016f) }
    assertEquals(GamePhase.PLAYING, engine.getSnapshot().phase)

    engine.setSettings(
      autoPlay = false,
      musicEnabled = true,
      sfxEnabled = true,
      musicVolume = 0.75f,
      fullScreen = true,
    )

    var sawRecovering = false
    var resumedPlayingAfterRecovery = false
    repeat(3000) {
      val snap = engine.step(0.016f)
      if (snap.phase == GamePhase.RECOVERING) sawRecovering = true
      if (sawRecovering && snap.phase == GamePhase.PLAYING) {
        resumedPlayingAfterRecovery = true
      }
    }

    assertTrue("Should enter RECOVERING automatically on fail/pit", sawRecovering)
    assertTrue("Should automatically resume PLAYING after recovery", resumedPlayingAfterRecovery)
  }

  @Test
  fun `settings store persists auto play, music, sfx, volume, and full screen preferences`() = runTest {
    val store = InMemoryGameSettingsStore(GameSettings())
    val initial = store.settingsFlow.first()
    assertTrue(initial.autoPlayEnabled)
    assertTrue(initial.musicEnabled)
    assertTrue(initial.sfxEnabled)
    assertEquals(0.75f, initial.musicVolume, 0.001f)
    assertTrue(initial.fullScreenEnabled)

    store.setAutoPlayEnabled(false)
    store.setMusicEnabled(false)
    store.setSfxEnabled(false)
    store.setMusicVolume(0.35f)
    store.setFullScreenEnabled(false)

    val updated = store.settingsFlow.first()
    assertFalse(updated.autoPlayEnabled)
    assertFalse(updated.musicEnabled)
    assertFalse(updated.sfxEnabled)
    assertEquals(0.35f, updated.musicVolume, 0.001f)
    assertFalse(updated.fullScreenEnabled)
  }

  @Test
  fun `continuous playlist advances through all tracks with zero gaps and repeats forever`() {
    val playlist = CartoonPlaylistSequencer.defaultPlaylist()
    val sequencer = CartoonPlaylistSequencer(tracks = playlist)
    val playedTrackIds = mutableListOf<String>()

    // Step through 2 full loops of the entire playlist
    val totalSteps = playlist.size * CartoonPlaylistSequencer.STEPS_PER_TRACK * 2
    repeat(totalSteps) {
      val (track, pcm) = sequencer.nextStepPcm(volume = 0.75f)
      assertTrue("PCM step must never be empty", pcm.isNotEmpty())
      if (playedTrackIds.lastOrNull() != track.id) {
        playedTrackIds.add(track.id)
      }
    }

    assertEquals(playlist.size * 2, sequencer.getCompletedTrackCount())
    assertEquals(playlist.size * 2, playedTrackIds.size)
    assertEquals(playlist.first().id, sequencer.currentTrack().id)
  }

  @Test
  fun `playlist recovers automatically when a track fails to synthesize`() {
    val playlist = CartoonPlaylistSequencer.defaultPlaylist()
    val brokenId = playlist[1].id
    val sequencer =
      CartoonPlaylistSequencer(
        tracks = playlist,
        stepSynthesizer = { track, step, vol ->
          if (track.id == brokenId) error("Simulated track decode error")
          CartoonPlaylistSequencer.defaultSynthesizeStep(track, step, vol)
        },
      )

    val seenIds = mutableSetOf<String>()
    repeat(playlist.size * CartoonPlaylistSequencer.STEPS_PER_TRACK) {
      val (track, pcm) = sequencer.nextStepPcm(volume = 0.8f)
      assertTrue(pcm.isNotEmpty())
      seenIds.add(track.id)
    }

    assertFalse("Broken track should be skipped automatically", seenIds.contains(brokenId))
    assertTrue("All other tracks should play cleanly", seenIds.size == playlist.size - 1)
  }

  @Test
  fun `music volume scales output amplitude smoothly from silent to full`() {
    val track = CartoonPlaylistSequencer.defaultPlaylist().first()
    val silent = CartoonPlaylistSequencer.defaultSynthesizeStep(track, 0, 0f)
    val quiet = CartoonPlaylistSequencer.defaultSynthesizeStep(track, 0, 0.25f)
    val loud = CartoonPlaylistSequencer.defaultSynthesizeStep(track, 0, 0.85f)

    val silentPeak = silent.maxOf { abs(it.toInt()) }
    val quietPeak = quiet.maxOf { abs(it.toInt()) }
    val loudPeak = loud.maxOf { abs(it.toInt()) }

    assertEquals(0, silentPeak)
    assertTrue("Quiet volume should still produce audio ($quietPeak)", quietPeak > 100)
    assertTrue("Loud volume ($loudPeak) should exceed quiet ($quietPeak)", loudPeak > quietPeak * 2)
  }

  @Test
  fun `multi-seed stress test clears levels reliably without getting stuck`() {
    for (seed in listOf(1, 7, 42, 2026, 9999)) {
      val engine = GameEngine(random = Random(seed))
      var maxLevel = 1
      repeat(5000) {
        val snap = engine.step(0.016f)
        if (snap.levelNumber > maxLevel) maxLevel = snap.levelNumber
      }
      assertTrue("Seed $seed should advance past level 2 (reached $maxLevel)", maxLevel >= 3)
    }
  }

  @Test
  fun `little boy dances, expresses emotions, and plays with all 5 animals automatically`() {
    val sounds = mutableListOf<SoundEffect>()
    val engine = GameEngine(random = Random(77), onSoundEffect = { sounds.add(it) })
    val seenExpressions = mutableSetOf<BoyExpression>()
    val seenFriendAnimals = mutableSetOf<AnimalType>()
    var dancedDuringLevelClear = false

    repeat(7500) {
      val snap = engine.step(0.016f)
      seenExpressions.add(snap.boy.expression)
      if (snap.phase == GamePhase.LEVEL_CLEAR && snap.boy.expression == BoyExpression.DANCE) {
        dancedDuringLevelClear = true
      }
      snap.friendNpcs.forEach { seenFriendAnimals.add(it.type) }
      seenFriendAnimals.add(snap.buddyOne.type)
      seenFriendAnimals.add(snap.buddyTwo.type)
    }

    val finalSnap = engine.getSnapshot()
    assertTrue("Boy should wave or laugh during play ($seenExpressions)", seenExpressions.size >= 3)
    assertTrue("Boy should dance on level clear", dancedDuringLevelClear)
    assertTrue("Boy should play with animal friends (${finalSnap.animalPlayCount})", finalSnap.animalPlayCount >= 3)
    assertTrue("Animal play interactions should trigger reward SFX", sounds.contains(SoundEffect.REWARD))
    assertEquals(
      "All 5 requested animals should appear",
      setOf(
        AnimalType.PANDA,
        AnimalType.MONKEY,
        AnimalType.ELEPHANT,
        AnimalType.RABBIT,
        AnimalType.LION,
      ),
      seenFriendAnimals,
    )
  }
}
