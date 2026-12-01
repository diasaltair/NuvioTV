package com.nuvio.tv.core.player

import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.DefaultAllocator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BitrateAwareLoadControlTest {

    private val mb = 1024L * 1024L
    private val playerId = PlayerId("test")
    private val allocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE)

    private fun params(bufferedMs: Long, speed: Float = 1f, rebuffering: Boolean = false) = LoadControl.Parameters(
        playerId, Timeline.EMPTY, MediaPeriodId(Any()), 0L, bufferedMs * 1000L, speed,
        true, rebuffering, C.TIME_UNSET, C.TIME_UNSET
    )

    private fun loadControl(budgetMb: Long = 20) = BitrateAwareLoadControl(
        minBufferMs = 15_000,
        maxBufferMs = 45_000,
        bufferForPlaybackMs = 5_000,
        bufferForPlaybackAfterRebufferMs = 3_000,
        prioritizeTimeOverSizeThresholds = true,
        backBufferDurationMs = 0,
        retainBackBufferFromKeyframe = true,
        budgetBytes = budgetMb * mb,
        allocator = allocator,
    ).also {
        it.onPrepared(playerId)
        it.onTracksSelected(params(0), TrackGroupArray.EMPTY, arrayOf<ExoTrackSelection?>())
    }

    private fun fillMb(count: Long) =
        repeat((count * mb / C.DEFAULT_BUFFER_SEGMENT_SIZE).toInt()) { allocator.allocate() }

    @Test
    fun `a heavy film's first start waits for six seconds, later starts do not`() {
        val lc = loadControl()
        lc.startCushion.arm(heavy = true)
        assertFalse(lc.shouldStartPlayback(params(bufferedMs = 5_500)))
        assertTrue(lc.shouldStartPlayback(params(bufferedMs = 6_000)))
        assertTrue(lc.shouldStartPlayback(params(bufferedMs = 5_000)))
    }

    @Test
    fun `a heavy film starts on a full budget before six seconds`() {
        val lc = loadControl()
        lc.startCushion.arm(heavy = true)
        fillMb(20)
        assertTrue(lc.shouldStartPlayback(params(bufferedMs = 5_500)))
    }

    @Test
    fun `a rebuffer before the first start keeps the user's setting`() {
        val lc = loadControl()
        lc.startCushion.arm(heavy = true)
        assertTrue(lc.shouldStartPlayback(params(bufferedMs = 3_000, rebuffering = true)))
    }

    @Test
    fun `time comes first a little past the budget`() {
        val lc = loadControl()
        fillMb(22)
        assertTrue(lc.shouldContinueLoading(params(bufferedMs = 10_000)))
    }

    @Test
    fun `loading stops a quarter past the budget once playback can start`() {
        val lc = loadControl()
        fillMb(26)
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 6_000)))
        assertTrue(lc.shouldStartPlayback(params(bufferedMs = 6_000, speed = 2f)))
    }

    @Test
    fun `loading goes on past the ceiling while too little is buffered to play`() {
        val lc = loadControl()
        fillMb(26)
        assertTrue(lc.shouldContinueLoading(params(bufferedMs = 2_000)))
    }

    @Test
    fun `a lowered budget lowers the ceiling`() {
        val lc = loadControl(budgetMb = 40)
        fillMb(26)
        assertTrue(lc.shouldContinueLoading(params(bufferedMs = 6_000)))
        lc.setBudgetBytesOverride(20 * mb)
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 6_000)))
    }

    @Test
    fun `the ceiling stays below the allocator's 2 GiB int limit on 8 GB boxes`() {
        val intLimit = Int.MAX_VALUE.toLong()
        val lc = loadControl(budgetMb = 2000)
        assertEquals(2000 * mb, lc.ceilingBytes())
        assertTrue(lc.ceilingBytes() < intLimit)
        lc.setBudgetBytesOverride(2500 * mb)
        assertEquals(2000 * mb, lc.ceilingBytes())
        lc.setBudgetBytesOverride(1000 * mb)
        assertEquals(1250 * mb, lc.ceilingBytes())
    }

    @Test
    fun `loading starts again a little below the maximum instead of at the minimum`() {
        val lc = loadControl()
        fillMb(5)
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 46_000)))
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 43_000)))
        assertTrue(lc.shouldContinueLoading(params(bufferedMs = 41_000)))
    }

    @Test
    fun `topping up waits for a piece of room below the budget`() {
        val lc = loadControl()
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 46_000)))
        fillMb(19)
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 30_000)))
    }

    private fun reservable(targetMb: Long = 20) = ReservableLoadControl(
        allocator = allocator,
        minBufferMs = 15_000,
        maxBufferMs = 45_000,
        bufferForPlaybackMs = 5_000,
        bufferForPlaybackAfterRebufferMs = 3_000,
        targetBufferBytes = (targetMb * mb).toInt(),
        prioritizeTimeOverSizeThresholds = false,
        backBufferDurationMs = 0,
        retainBackBufferFromKeyframe = true,
    ).also {
        it.onPrepared(playerId)
        it.onTracksSelected(params(0), TrackGroupArray.EMPTY, arrayOf<ExoTrackSelection?>())
    }

    @Test
    fun `native memory tops up too and a pressure cap still holds it back`() {
        val lc = reservable()
        fillMb(5)
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 46_000)))
        assertTrue(lc.shouldContinueLoading(params(bufferedMs = 41_000)))
        lc.setPressureCapBytes(6 * mb)
        assertFalse(lc.shouldContinueLoading(params(bufferedMs = 41_000)))
        assertEquals(42_000, lc.topUp.resumeBelowMs)
    }

    @Test
    fun `stopping the player frees the idle buffer unless the teardown takes it over`() {
        val own = DefaultAllocator(false, C.DEFAULT_BUFFER_SEGMENT_SIZE)
        fun control() = BitrateAwareLoadControl(
            minBufferMs = 15_000,
            maxBufferMs = 45_000,
            bufferForPlaybackMs = 5_000,
            bufferForPlaybackAfterRebufferMs = 3_000,
            prioritizeTimeOverSizeThresholds = true,
            backBufferDurationMs = 0,
            retainBackBufferFromKeyframe = true,
            budgetBytes = 20 * mb,
            allocator = own,
        ).also {
            it.onPrepared(playerId)
            it.onTracksSelected(params(0), TrackGroupArray.EMPTY, arrayOf<ExoTrackSelection?>())
        }
        fun fillAndEmpty() = List(16) { own.allocate() }.forEach(own::release)

        val first = control()
        fillAndEmpty()
        first.onStopped(playerId)
        assertEquals(0, own.availableBytes)

        val second = control()
        fillAndEmpty()
        second.stopTrim.deferred = true
        second.onStopped(playerId)
        second.onReleased(playerId)
        assertEquals(16 * C.DEFAULT_BUFFER_SEGMENT_SIZE, own.availableBytes)
    }

    @Test
    fun `byte budget stops loading and starts high bitrate playback below time thresholds`() {
        for (rebuffering in listOf(false, true)) {
            withPreparedLoadControl(budgetSegments = 2) { control ->
                val params = loadingParameters(bufferedDurationUs = 1_000_000L, rebuffering = rebuffering)
                val first = control.allocator.allocate()
                try {
                    assertTrue(control.shouldContinueLoading(params))
                    assertFalse(control.shouldStartPlayback(params))
                    val second = control.allocator.allocate()
                    try {
                        // Scale only the byte allocation: 1s of media is below the 15s minimum
                        // and both the 5s startup and 10s rebuffer thresholds used by this fixture.
                        assertFalse(control.shouldContinueLoading(params))
                        assertTrue(control.shouldStartPlayback(params))
                    } finally {
                        control.allocator.release(second)
                    }
                } finally {
                    control.allocator.release(first)
                }
            }
        }
    }

    @Test
    fun `loading resumes after budget is freed and time thresholds still allow ordinary playback`() {
        withPreparedLoadControl(budgetSegments = 1) { control ->
            val belowMinimum = loadingParameters(bufferedDurationUs = 1_000_000L)
            val allocation = control.allocator.allocate()
            try {
                assertFalse(control.shouldContinueLoading(belowMinimum))
                assertTrue(control.shouldStartPlayback(belowMinimum))
            } finally {
                control.allocator.release(allocation)
            }
            assertTrue(control.shouldContinueLoading(belowMinimum))
            assertFalse(control.shouldStartPlayback(belowMinimum))
            assertTrue(control.shouldStartPlayback(loadingParameters(bufferedDurationUs = 5_000_000L)))
            assertFalse(control.shouldStartPlayback(loadingParameters(bufferedDurationUs = 5_000_000L, rebuffering = true)))
            assertTrue(control.shouldStartPlayback(loadingParameters(bufferedDurationUs = 10_000_000L, rebuffering = true)))
        }
    }

    @Test
    fun `lowering an active budget stops loading without blocking rebuffer recovery`() {
        withPreparedLoadControl(budgetSegments = 2) { control ->
            val params = loadingParameters(bufferedDurationUs = 1_000_000L, rebuffering = true)
            val allocation = control.allocator.allocate()
            try {
                assertTrue(control.shouldContinueLoading(params))
                assertFalse(control.shouldStartPlayback(params))
                control.setBudgetBytesOverride(C.DEFAULT_BUFFER_SEGMENT_SIZE.toLong())
                assertFalse(control.shouldContinueLoading(params))
                assertTrue(control.shouldStartPlayback(params))
            } finally {
                control.allocator.release(allocation)
            }
        }
    }

    @Test
    fun `automatic target reduction stops allocation and still starts at 2x below rebuffer threshold`() {
        var now = 0L
        var freeHeap = 100L * MIB
        val adaptiveLimit = AdaptiveVodBufferLimit({ now }) {
            AdaptiveVodBufferLimit.MemorySample(128L * MIB, 128L * MIB - freeHeap, null, 0L, false)
        }
        withPreparedLoadControl(
            budgetSegments = 40 * MIB / C.DEFAULT_BUFFER_SEGMENT_SIZE,
            adaptiveLimit = adaptiveLimit
        ) { control ->
            val params = loadingParameters(1_000_000L, rebuffering = true, speed = 2f)
            val allocations = List(12 * MIB / C.DEFAULT_BUFFER_SEGMENT_SIZE) { control.allocator.allocate() }
            try {
                assertEquals(40 * MIB, control.activeTargetBufferBytes)
                assertTrue(control.shouldContinueLoading(params))
                assertFalse(control.shouldStartPlayback(params))

                now = 1_000
                freeHeap = 8L * MIB
                assertFalse(control.shouldContinueLoading(params))
                assertEquals(12 * MIB, control.activeTargetBufferBytes)
                assertTrue(control.shouldStartPlayback(params))

                // The confirmed DV7 limit continues to cap future recovery.
                control.setBudgetBytesOverride(8L * MIB)
                now = 8_000
                freeHeap = 100L * MIB
                assertFalse(control.shouldContinueLoading(params))
                assertEquals(8 * MIB, control.activeTargetBufferBytes)
            } finally {
                allocations.forEach { control.allocator.release(it) }
            }
        }
    }

    @Test
    fun `stock track target is preserved and actual live windows bypass the adaptive limit`() {
        var samples = 0
        val adaptiveLimit = AdaptiveVodBufferLimit({ 0L }) {
            samples++
            AdaptiveVodBufferLimit.MemorySample(384L * MIB, 79L * MIB, 100L * MIB, 100L * MIB, false)
        }
        val liveTimeline = SinglePeriodTimeline(C.TIME_UNSET, false, true, true, null, MediaItem.EMPTY)
        val live = loadingParameters(0L, timeline = liveTimeline)
        withPreparedLoadControl(budgetSegments = null, adaptiveLimit = adaptiveLimit, initialParams = live) { control ->
            assertEquals(DefaultLoadControl.DEFAULT_MIN_BUFFER_SIZE, control.activeTargetBufferBytes)
            assertTrue(control.shouldContinueLoading(live))
            assertEquals(0, samples)
            assertTrue(control.shouldContinueLoading(loadingParameters(0L)))
            assertEquals(1, samples)
            assertEquals(12 * MIB, control.activeTargetBufferBytes)
            assertTrue(control.shouldContinueLoading(live))
            assertEquals(DefaultLoadControl.DEFAULT_MIN_BUFFER_SIZE, control.activeTargetBufferBytes)
        }
    }

    @Test
    fun `preparing the same player again clears old tracks and samples memory for new tracks`() {
        var usedHeapMb = 122L
        var samples = 0
        val adaptiveLimit = AdaptiveVodBufferLimit({ 0L }) {
            samples++
            AdaptiveVodBufferLimit.MemorySample(128L * MIB, usedHeapMb * MIB, null, 0L, false)
        }
        withPreparedLoadControl(
            budgetSegments = 40 * MIB / C.DEFAULT_BUFFER_SEGMENT_SIZE,
            adaptiveLimit = adaptiveLimit
        ) { control ->
            assertEquals(12 * MIB, control.activeTargetBufferBytes)
            control.onPrepared(PlayerId.UNSET)
            assertEquals(0, control.activeTargetBufferBytes)

            usedHeapMb = 28
            control.onTracksSelected(loadingParameters(0L), TrackGroupArray.EMPTY, emptyArray())
            assertEquals(2, samples)
            assertEquals(40 * MIB, control.activeTargetBufferBytes)
        }
    }

    private fun withPreparedLoadControl(
        budgetSegments: Int?,
        adaptiveLimit: AdaptiveVodBufferLimit? = null,
        initialParams: LoadControl.Parameters = loadingParameters(0L),
        block: (BitrateAwareLoadControl) -> Unit
    ) {
        val control = BitrateAwareLoadControl(
            minBufferMs = 15_000,
            maxBufferMs = 45_000,
            bufferForPlaybackMs = 5_000,
            bufferForPlaybackAfterRebufferMs = 10_000,
            backBufferDurationMs = 0,
            retainBackBufferFromKeyframe = false,
            budgetBytes = budgetSegments?.toLong()?.times(C.DEFAULT_BUFFER_SEGMENT_SIZE),
            allocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE, 0, false),
            adaptiveBufferLimit = adaptiveLimit
        )
        control.onPrepared(PlayerId.UNSET)
        try {
            control.onTracksSelected(initialParams, TrackGroupArray.EMPTY, emptyArray())
            block(control)
        } finally {
            control.onStopped(PlayerId.UNSET)
            control.onReleased(PlayerId.UNSET)
        }
    }

    private fun loadingParameters(
        bufferedDurationUs: Long,
        rebuffering: Boolean = false,
        speed: Float = 1f,
        timeline: Timeline = Timeline.EMPTY
    ) = LoadControl.Parameters(
        PlayerId.UNSET,
        timeline,
        MediaSource.MediaPeriodId(if (timeline.isEmpty) "movie" else timeline.getUidOfPeriod(0)),
        /* playbackPositionUs= */ 0L,
        bufferedDurationUs,
        speed,
        /* playWhenReady= */ true,
        rebuffering,
        /* targetLiveOffsetUs= */ C.TIME_UNSET,
        /* lastRebufferRealtimeMs= */ C.TIME_UNSET
    )

    private companion object {
        const val MIB = 1024 * 1024
    }
}
