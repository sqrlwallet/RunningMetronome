package com.kevan.runningmetronome

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class HealthConnectStatus { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

data class HealthStepsState(
    val status: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
    val hasPermission: Boolean = false,
    val sessionSteps: Long = 0L,
    val todaySteps: Long = 0L,
    val actualCadenceSpm: Int? = null,
)

/** Reads actual step counts and computes live running cadence via Health Connect. */
object HealthConnectSteps {
    val PERMISSIONS = setOf(HealthPermission.getReadPermission(StepsRecord::class))

    private val _state = MutableStateFlow(HealthStepsState())
    val state: StateFlow<HealthStepsState> = _state.asStateFlow()

    private var sessionStart: Instant? = null

    fun onRunStarted() {
        if (sessionStart == null) {
            sessionStart = Instant.now()
            _state.value = _state.value.copy(sessionSteps = 0L, actualCadenceSpm = null)
        }
    }

    fun onRunStopped() {
        sessionStart = null
        _state.value = _state.value.copy(sessionSteps = 0L, actualCadenceSpm = null)
    }

    suspend fun refresh(context: Context, elapsedMs: Long) {
        val sdkStatus = HealthConnectClient.getSdkStatus(context)
        val status = when (sdkStatus) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
            else -> HealthConnectStatus.UNAVAILABLE
        }
        if (status != HealthConnectStatus.AVAILABLE) {
            _state.value = HealthStepsState(status = status)
            return
        }

        val client = try {
            HealthConnectClient.getOrCreate(context)
        } catch (_: Exception) {
            _state.value = HealthStepsState(status = HealthConnectStatus.UNAVAILABLE)
            return
        }

        val granted = try {
            client.permissionController.getGrantedPermissions().containsAll(PERMISSIONS)
        } catch (_: Exception) {
            false
        }

        if (!granted) {
            _state.value = HealthStepsState(status = HealthConnectStatus.AVAILABLE, hasPermission = false)
            return
        }

        val now = Instant.now()
        val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val today = querySteps(client, startOfDay, now)
        val start = sessionStart
        val session = if (start != null && now.isAfter(start)) querySteps(client, start, now) else 0L
        val cadence = if (start != null && elapsedMs >= 5_000L && session > 0L) {
            (session * 60_000.0 / elapsedMs).roundToInt()
        } else {
            null
        }

        _state.value = HealthStepsState(
            status = HealthConnectStatus.AVAILABLE,
            hasPermission = true,
            sessionSteps = session,
            todaySteps = today,
            actualCadenceSpm = cadence,
        )
    }

    private suspend fun querySteps(client: HealthConnectClient, start: Instant, end: Instant): Long {
        return try {
            val res = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                )
            )
            res[StepsRecord.COUNT_TOTAL] ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun installOrUpdateIntent(): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=com.google.android.apps.healthdata")
    ).apply {
        setPackage("com.android.vending")
        putExtra("overlay", true)
        putExtra("callerId", "com.kevan.runningmetronome")
    }
}
