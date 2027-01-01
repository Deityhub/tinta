package com.example.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AutoRotatePreferencesRepository
import com.example.data.ScheduledRotationClaim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScheduledRotationClaimTest {
    private lateinit var prefsRepo: AutoRotatePreferencesRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefsRepo = AutoRotatePreferencesRepository(context)
    }

    @Test
    fun `repeated claims for one due slot cannot start a second rotation`() = runBlocking {
        val dueAt = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(30)
        try {
            assertEquals(ScheduledRotationClaim.Claimed, prefsRepo.claimScheduledRotation(dueAt))
            assertEquals(ScheduledRotationClaim.AlreadyClaimed, prefsRepo.claimScheduledRotation(dueAt))

            prefsRepo.recordScheduledRotationGeneration(dueAt, "wallpaper-1")
            assertEquals(
                ScheduledRotationClaim.Resume("wallpaper-1"),
                prefsRepo.claimScheduledRotation(dueAt),
            )

            prefsRepo.recordRotationAttempt(
                success = true,
                message = "done",
                attemptedAt = dueAt + TimeUnit.SECONDS.toMillis(1),
            )
            assertEquals(
                ScheduledRotationClaim.AlreadyAttempted,
                prefsRepo.claimScheduledRotation(dueAt),
            )

            val nextDueAt = dueAt + TimeUnit.HOURS.toMillis(1)
            assertEquals(ScheduledRotationClaim.Claimed, prefsRepo.claimScheduledRotation(nextDueAt))
            assertEquals(
                ScheduledRotationClaim.AlreadyClaimed,
                prefsRepo.claimScheduledRotation(nextDueAt),
            )
        } finally {
            prefsRepo.recordRotationAttempt(
                success = false,
                message = "reset",
                attemptedAt = 0L,
            )
        }
    }

    @Test
    fun `concurrent claims for the same due slot produce exactly one winner`() = runBlocking {
        val dueAt = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(60)
        try {
            val claims = coroutineScope {
                List(24) {
                    async(Dispatchers.Default) {
                        prefsRepo.claimScheduledRotation(dueAt)
                    }
                }.awaitAll()
            }

            assertEquals(1, claims.count { it == ScheduledRotationClaim.Claimed })
            assertTrue(claims.all {
                it == ScheduledRotationClaim.Claimed || it == ScheduledRotationClaim.AlreadyClaimed
            })
        } finally {
            prefsRepo.recordRotationAttempt(
                success = false,
                message = "reset",
                attemptedAt = 0L,
            )
        }
    }
}
