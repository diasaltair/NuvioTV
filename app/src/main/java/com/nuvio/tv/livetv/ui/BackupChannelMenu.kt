package com.nuvio.tv.livetv.ui

import com.nuvio.tv.R

import com.nuvio.tv.livetv.sports.SportsText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.livetv.model.LiveChannel
import com.nuvio.tv.livetv.record.LiveTvNotice
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay

/**
 * Long-press menu for a copy in the backup channels lists (the bar's Backups button and the
 * Right-twice flyout): the guide's usual channel options that make sense while watching —
 * switch to it, start the show over, record, favorites and groups, rename, renumber, hide.
 *
 * [onSwitch] plays this copy (and closes the lists); [onRestarted] is called after the show was
 * started over on it. [onDismiss] goes back to the list.
 */
@Composable
internal fun BackupChannelMenu(
    channel: LiveChannel,
    viewModel: LiveTvViewModel,
    playing: Boolean,
    onSwitch: () -> Unit,
    onRestarted: () -> Unit,
    onDismiss: () -> Unit
) {
    var step by remember { mutableStateOf("menu") }
    val first = remember { FocusRequester() }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val user by viewModel.userState.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val series by viewModel.seriesRules.collectAsStateWithLifecycle()
    val playlistNames by viewModel.playlistNames.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    when (step) {
        "rename" -> TextInputDialog(
            title = SportsText.get(R.string.livetv_m_rename_channel),
            initial = channel.name,
            hint = SportsText.get(R.string.livetv_hint_empty_name),
            confirmLabel = SportsText.get(R.string.livetv_m_save),
            onDismiss = onDismiss,
            onConfirm = { viewModel.renameChannel(channel, it); onDismiss() }
        )
        "number" -> TextInputDialog(
            title = SportsText.get(R.string.livetv_m_channel_number),
            initial = channel.number.toString(),
            hint = SportsText.get(R.string.livetv_hint_empty_number),
            confirmLabel = SportsText.get(R.string.livetv_m_save),
            numeric = true,
            onDismiss = onDismiss,
            onConfirm = { viewModel.setChannelNumber(channel, it.trim().toIntOrNull()); onDismiss() }
        )
        "newgroup" -> TextInputDialog(
            title = SportsText.get(R.string.livetv_m_new_group),
            initial = "",
            hint = SportsText.get(R.string.livetv_m_group_name),
            confirmLabel = SportsText.get(R.string.livetv_m_save),
            onDismiss = onDismiss,
            onConfirm = { name -> viewModel.createGroupWith(name, channel); onDismiss() }
        )
        "copy" -> GroupPickerDialog(
            channel = channel,
            groups = viewModel.copyTargets(channel),
            title = SportsText.get(R.string.livetv_m_copy_to, channel.name),
            onDismiss = onDismiss,
            onPick = { g -> viewModel.copyToGroup(g.id, channel); onDismiss() },
            onNewGroup = { step = "newgroup" }
        )
        "manual" -> com.nuvio.tv.livetv.record.ManualRecordingDialog(
            channel = channel,
            use24h = settings.use24HourClock,
            onSchedule = { title, start, stop, days ->
                LiveTvNotice.show(viewModel.scheduler.addManual(channel, title, start, stop, days))
                onDismiss()
            },
            onKeyword = { keyword -> viewModel.scheduler.addKeyword(channel, keyword) },
            onDismiss = onDismiss
        )
        else -> {
            val program = viewModel.currentProgram(channel.key, now)
            val isFavorite = channel.key in user.favorites
            val recordingNow = recordings.any { it.channelKey == channel.key && it.isRecording }
            val scheduled = program != null && schedules.any { it.channel.key == channel.key && it.startMs == program.startMs }
            val recordLabel = when {
                recordingNow -> SportsText.get(R.string.livetv_stop_recording)
                scheduled -> SportsText.get(R.string.livetv_m_cancel_recording)
                else -> SportsText.get(R.string.livetv_record)
            }
            val seriesLabel = program?.let { p ->
                val n = com.nuvio.tv.livetv.data.LiveTvRepository.normalize(titleMarks(p.title).title)
                if (series.any { !it.matchKeyword && it.channel.key == channel.key && it.norm == n }) SportsText.get(R.string.livetv_stop_series) else SportsText.get(R.string.livetv_record_series)
            }
            val canRestart = viewModel.canWatchFromStart(channel)
            val bell = com.nuvio.tv.livetv.calendar.rememberLiveBell(program, channel)
            val from = playlistNames[channel.sourceId] ?: channel.sourceName
            LiveDialog(onDismiss = onDismiss, width = 460.dp) {
                LiveText("${channel.number}  ${channel.name}", size = 20.sp, weight = FontWeight.Bold)
                LiveText(
                    listOfNotNull(from.takeIf { it.isNotBlank() }, channel.group.takeIf { it.isNotBlank() }, if (playing) SportsText.get(R.string.livetv_watching) else null)
                        .joinToString(" · "),
                    color = NuvioTheme.colors.TextSecondary, size = 13.sp
                )
                program?.let { LiveText(SportsText.get(R.string.livetv_now_is, titleMarks(it.title).title), color = NuvioTheme.colors.TextSecondary, size = 13.sp, maxLines = 1) }
                Spacer(Modifier.height(14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!playing || canRestart) item { MenuHeader(SportsText.get(R.string.livetv_h_watch), first = true) }
                    if (!playing) item { MenuItem(SportsText.get(R.string.livetv_m_switch_copy), Modifier.focusRequester(first), onSwitch) }
                    if (canRestart) item {
                        MenuItem(viewModel.restartLabel(channel), if (playing) Modifier.focusRequester(first) else Modifier) {
                            if (viewModel.watchFromStart(channel)) onRestarted() else onDismiss()
                        }
                    }
                    if (bell != null) {
                        item { MenuHeader(SportsText.get(R.string.livetv_m_h_this_show)) }
                        item { MenuItem(bell.label, onClick = { bell.toggle(); onDismiss() }) }
                    }
                    item { MenuHeader(SportsText.get(R.string.livetv_record), first = playing && !canRestart) }
                    item {
                        MenuItem(recordLabel, if (playing && !canRestart) Modifier.focusRequester(first) else Modifier) {
                            when {
                                recordingNow -> viewModel.toggleRecording(channel)
                                program != null -> viewModel.toggleScheduled(channel, program)
                                // No listings: record from now (an hour, as the play bar's Record does).
                                else -> viewModel.toggleRecording(channel)
                            }
                            onDismiss()
                        }
                    }
                    if (program != null && seriesLabel != null) item {
                        MenuItem(seriesLabel) {
                            LiveTvNotice.show(viewModel.toggleSeries(channel, program))
                            onDismiss()
                        }
                    }
                    if (program != null && seriesLabel == SportsText.get(R.string.livetv_record_series)) item {
                        MenuItem(SportsText.get(R.string.livetv_m_record_new_only)) {
                            LiveTvNotice.show(viewModel.toggleSeries(channel, program, newOnly = true))
                            onDismiss()
                        }
                    }
                    item { MenuItem(SportsText.get(R.string.livetv_schedule_recording), onClick = { step = "manual" }) }
                    item { MenuHeader(SportsText.get(R.string.livetv_h_fav_groups)) }
                    item {
                        MenuItem(if (isFavorite) SportsText.get(R.string.livetv_fav_remove) else SportsText.get(R.string.livetv_m_fav_add)) {
                            viewModel.toggleFavorite(channel)
                            onDismiss()
                        }
                    }
                    item { MenuItem(SportsText.get(R.string.livetv_m_copy_group_more), onClick = { step = "copy" }) }
                    item { MenuHeader(SportsText.get(R.string.livetv_h_edit_channel)) }
                    item { MenuItem(SportsText.get(R.string.livetv_rename_channel_more), onClick = { step = "rename" }) }
                    item { MenuItem(SportsText.get(R.string.livetv_renumber_more), onClick = { step = "number" }) }
                    item {
                        MenuItem(SportsText.get(R.string.livetv_m_hide_channel)) {
                            viewModel.hideChannel(channel)
                            LiveTvNotice.show(SportsText.get(R.string.livetv_m_hidden_in_backups, channel.name))
                            onDismiss()
                        }
                    }
                }
            }
            LaunchedEffect(Unit) { delay(60); runCatching { first.requestFocus() } }
        }
    }
}
