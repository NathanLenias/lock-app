package com.nathanb.lock.ui.screens.schedules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nathanb.lock.R
import com.nathanb.lock.ui.screens.profile.CustomStepperCard
import com.nathanb.lock.ui.screens.profile.DurationChip
import com.nathanb.lock.ui.screens.profile.DurationPicker
import com.nathanb.lock.ui.screens.profile.DurationPreset

private const val MINUTE_MS = 60_000L
private const val CUSTOM_PAUSE_DEFAULT_MS = 10 * MINUTE_MS

private val COUNT_PRESETS = listOf(1, 2, 3)
private val CUSTOM_COUNT_RANGE = 1..20
private const val CUSTOM_COUNT_DEFAULT = 5

/** How long a scan unblocks during a pause-behavior window. */
@Composable
internal fun PauseDurationPicker(selectedMs: Long, onSelect: (Long) -> Unit) {
    val minutes = stringResource(R.string.profile_duration_unit)
    DurationPicker(
        presets = listOf(
            DurationPreset(5 * MINUTE_MS, "5", minutes),
            DurationPreset(15 * MINUTE_MS, "15", minutes),
            DurationPreset(30 * MINUTE_MS, "30", minutes),
            DurationPreset(60 * MINUTE_MS, "1", stringResource(R.string.duration_unit_hour)),
        ),
        customDefaultMs = CUSTOM_PAUSE_DEFAULT_MS,
        selectedMs = selectedMs,
        onSelect = onSelect,
    )
}

/** How many pauses each window allows; null = unlimited. */
@Composable
internal fun PauseCountPicker(maxPauses: Int?, onSelect: (Int?) -> Unit) {
    // Kept apart from the value: stepping onto a preset must not close the stepper.
    var customOpen by rememberSaveable { mutableStateOf(false) }
    val isCustom = customOpen || (maxPauses != null && maxPauses !in COUNT_PRESETS)
    val count = maxPauses ?: CUSTOM_COUNT_DEFAULT

    fun selectPreset(value: Int?) {
        customOpen = false
        onSelect(value)
    }

    fun step(by: Int) {
        customOpen = true
        onSelect((count + by).coerceIn(CUSTOM_COUNT_RANGE))
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DurationChip(
                value = stringResource(R.string.schedule_pause_count_unlimited),
                unit = null,
                selected = !isCustom && maxPauses == null,
                onClick = { selectPreset(null) },
                modifier = Modifier.weight(1.9f),
            )
            COUNT_PRESETS.forEach { preset ->
                DurationChip(
                    value = "$preset",
                    unit = null,
                    selected = !isCustom && maxPauses == preset,
                    onClick = { selectPreset(preset) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        CustomStepperCard(
            selected = isCustom,
            onOpen = {
                customOpen = true
                onSelect(CUSTOM_COUNT_DEFAULT)
            },
            value = "$count",
            unit = pluralStringResource(R.plurals.schedule_pause_count_unit, count),
            decreaseLabel = stringResource(R.string.schedule_pause_count_decrease),
            increaseLabel = stringResource(R.string.schedule_pause_count_increase),
            canDecrease = count > CUSTOM_COUNT_RANGE.first,
            canIncrease = count < CUSTOM_COUNT_RANGE.last,
            onDecrease = { step(-1) },
            onIncrease = { step(1) },
        )
    }
}
