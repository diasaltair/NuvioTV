package com.nuvio.tv.ui.screens.settings

import com.nuvio.tv.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.livetv.record.LiveTvNotice
import com.nuvio.tv.livetv.sports.ChannelLink
import com.nuvio.tv.livetv.sports.ChannelRegions
import com.nuvio.tv.livetv.sports.League
import com.nuvio.tv.livetv.sports.SportsCatalog
import com.nuvio.tv.livetv.sports.SportsScoreDelay
import com.nuvio.tv.livetv.sports.SportsSettings
import com.nuvio.tv.livetv.sports.SportsViewModel
import com.nuvio.tv.livetv.ui.LiveDialog
import com.nuvio.tv.livetv.ui.LiveFocusRow
import com.nuvio.tv.livetv.ui.LiveText
import com.nuvio.tv.livetv.ui.MenuItem
import com.nuvio.tv.livetv.ui.focusedTextColor
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay

private val REMIND_TIMES = listOf(0, 5, 10, 15, 30, 60)

private fun remindLabel(m: Int): String = if (m <= 0) SportsText.get(R.string.sports_set_when_starts) else SportsText.get(R.string.sports_set_min_before, m)

/** Sports, in Nuvio's settings (next to Live TV). */
@Composable
fun SportsSettingsContent(
    onOpenTeams: () -> Unit = {},
    initialFocusRequester: FocusRequester? = null,
    viewModel: SportsViewModel = hiltViewModel()
) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val f by viewModel.follows.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }
    fun update(t: (SportsSettings) -> SportsSettings) = viewModel.repo.updateSettings(t)
    val region = SportsCatalog.regionOf(s)
    val shownCount = SportsCatalog.leagues.count { SportsCatalog.shown(it, s) }
    val links = s.networkChannels.size + s.teamChannels.size + s.leagueChannels.size + s.eventChannels.size
    val fixes = links + s.blocked.size

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
    ) {
        SettingsDetailHeader(
            title = SportsText.get(R.string.sports_title),
            subtitle = SportsText.get(R.string.sports_set_intro)
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            if (!s.showInSidebar) item(key = "off") {
                SettingsGroupCard {
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_off),
                        subtitle = SportsText.get(R.string.sports_set_off_sub),
                        value = SportsText.get(R.string.sports_turn_on),
                        onClick = { update { it.copy(showInSidebar = true) } }
                    )
                }
            }
            item(key = "teams") {
                SettingsGroupCard(title = SportsText.get(R.string.sports_set_h_teams)) {
                    val names = (f.teams.map { it.name } + f.pins.mapNotNull { SportsCatalog.league(it)?.name } + f.words.map { "\"$it\"" })
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_follow),
                        subtitle = if (names.isEmpty()) SportsText.get(R.string.sports_set_follow_empty)
                        else names.take(6).joinToString(", ") + if (names.size > 6) SportsText.get(R.string.sports_and_n_more, names.size - 6) else "",
                        value = if (names.isEmpty()) null else names.size.toString(),
                        leadingIcon = Icons.Default.Star,
                        onClick = onOpenTeams,
                        modifier = if (initialFocusRequester != null) Modifier.focusRequester(initialFocusRequester) else Modifier
                    )
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_arrange_title),
                        subtitle = SportsText.get(R.string.sports_set_arrange_sub),
                        leadingIcon = Icons.Default.Tune,
                        onClick = { com.nuvio.tv.livetv.sports.SportsLaunch.openArrange(); onOpenTeams() }
                    )
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_region),
                        subtitle = SportsText.get(R.string.sports_set_region_sub),
                        value = SportsCatalog.regionName(region) + if (s.region.isBlank()) SportsText.get(R.string.sports_this_tv) else "",
                        leadingIcon = Icons.Default.Public,
                        onClick = { dialog = "region" }
                    )
                }
            }
            item(key = "watching") {
                SettingsGroupCard(title = SportsText.get(R.string.sports_set_h_watching)) {
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_hide_scores),
                        SportsText.get(R.string.sports_set_hide_sub),
                        s.hideScores,
                        { update { it.copy(hideScores = !it.hideScores) } }
                    )
                    if (!s.hideScores) {
                        SettingsActionRow(
                            title = SportsText.get(R.string.sports_set_t_delay),
                            subtitle = SportsText.get(R.string.sports_set_delay_sub),
                            value = SportsScoreDelay.label(s.scoreDelaySeconds),
                            leadingIcon = Icons.Default.Timer,
                            onClick = { dialog = "scoreDelay" }
                        )
                    }
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_infobar),
                        SportsText.get(R.string.sports_set_infobar_sub),
                        s.scoreOnInfoBar,
                        { update { it.copy(scoreOnInfoBar = !it.scoreOnInfoBar) } }
                    )
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_pins),
                        SportsText.get(R.string.sports_set_pins_sub),
                        s.pinnedScores,
                        { update { it.copy(pinnedScores = !it.pinnedScores) } }
                    )
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_window),
                        SportsText.get(R.string.sports_set_window_sub),
                        s.videoWindow,
                        { update { it.copy(videoWindow = !it.videoWindow) } }
                    )
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_only_mine),
                        SportsText.get(R.string.sports_set_only_mine_sub),
                        s.onlyOnMyChannels,
                        { update { it.copy(onlyOnMyChannels = !it.onlyOnMyChannels) } }
                    )
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_best),
                        SportsText.get(R.string.sports_set_best_sub),
                        s.bestChannelFirst,
                        { update { it.copy(bestChannelFirst = !it.bestChannelFirst) } }
                    )
                }
            }
            item(key = "reminders") {
                SettingsGroupCard(title = SportsText.get(R.string.sports_set_h_reminders)) {
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_remind),
                        SportsText.get(R.string.sports_set_remind_sub),
                        s.remindMyTeams,
                        { update { it.copy(remindMyTeams = !it.remindMyTeams) } }
                    )
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_how_early),
                        subtitle = SportsText.get(R.string.sports_set_how_early_sub),
                        value = remindLabel(s.remindMinutes),
                        leadingIcon = Icons.Default.Notifications,
                        onClick = { dialog = "remind" }
                    )
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_autoswitch),
                        SportsText.get(R.string.sports_set_autoswitch_sub),
                        s.autoSwitch,
                        { update { it.copy(autoSwitch = !it.autoSwitch) } }
                    )
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_alerts),
                        SportsText.get(R.string.sports_set_alerts_sub),
                        s.scoringAlerts,
                        { update { it.copy(scoringAlerts = !it.scoringAlerts) } }
                    )
                }
            }
            item(key = "channels") {
                SettingsGroupCard(title = SportsText.get(R.string.sports_set_h_channels)) {
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_find_again),
                        subtitle = SportsText.get(R.string.sports_set_find_again_sub),
                        leadingIcon = Icons.Default.Refresh,
                        onClick = { viewModel.repo.refreshNow(); LiveTvNotice.show(SportsText.get(R.string.sports_set_updating)) }
                    )
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_channels_from),
                        subtitle = SportsText.get(R.string.sports_set_channels_from_sub),
                        value = ChannelRegions.shortName(s.channelRegion),
                        leadingIcon = Icons.Default.Public,
                        onClick = { dialog = "channelRegion" }
                    )
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_groups),
                        subtitle = SportsText.get(R.string.sports_set_groups_sub),
                        value = if (s.preferredGroups.isEmpty()) SportsText.get(R.string.sports_none) else s.preferredGroups.size.toString(),
                        leadingIcon = Icons.Default.Star,
                        onClick = { dialog = "groups" }
                    )
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_links),
                        subtitle = SportsText.get(R.string.sports_set_links_sub),
                        value = if (links == 0) SportsText.get(R.string.sports_none) else links.toString(),
                        leadingIcon = Icons.Default.LiveTv,
                        onClick = { dialog = "links" }
                    )
                    SettingsActionRow(
                        title = SportsText.get(R.string.sports_set_t_forget),
                        subtitle = SportsText.get(R.string.sports_set_forget_sub),
                        value = if (fixes == 0) SportsText.get(R.string.sports_none) else fixes.toString(),
                        leadingIcon = Icons.Default.Refresh,
                        enabled = fixes > 0,
                        onClick = { dialog = "clear" }
                    )
                }
            }
            item(key = "replays") {
                SettingsGroupCard(title = SportsText.get(R.string.sports_set_h_replays)) {
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_highlights),
                        SportsText.get(R.string.sports_set_highlights_sub),
                        s.showHighlights,
                        { update { it.copy(showHighlights = !it.showHighlights) } }
                    )
                    SettingsToggleRow(
                        SportsText.get(R.string.sports_set_t_condensed),
                        SportsText.get(R.string.sports_set_condensed_sub),
                        s.showCondensed,
                        { update { it.copy(showCondensed = !it.showCondensed) } }
                    )
                }
            }
            item(key = "about") {
                Text(
                    text = SportsText.get(R.string.sports_set_about),
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.TextTertiary,
                    modifier = Modifier.padding(start = NuvioTheme.spacing.lg, end = NuvioTheme.spacing.lg)
                )
            }
        }
    }

    val close: () -> Unit = { dialog = null }
    when (dialog) {
        "region" -> SettingsSingleChoiceDialog(
            title = SportsText.get(R.string.sports_set_d_region),
            options = listOf(SettingsPickerOption("", SportsText.get(R.string.sports_same_as_tv, SportsCatalog.regionName(SportsCatalog.deviceRegion())))) +
                SportsCatalog.regions.map { SettingsPickerOption(it.first, it.second) },
            selectedValue = s.region,
            onOptionSelected = { v -> update { it.copy(region = v) }; close() },
            onDismiss = close
        )
        "channelRegion" -> SettingsSingleChoiceDialog(
            title = SportsText.get(R.string.sports_channels_from),
            options = ChannelRegions.all.map { SettingsPickerOption(it.first, it.second) },
            selectedValue = s.channelRegion,
            onOptionSelected = { v -> update { it.copy(channelRegion = v) }; close() },
            onDismiss = close
        )
        "scoreDelay" -> SettingsSingleChoiceDialog(
            title = SportsText.get(R.string.sports_set_t_delay),
            options = SportsScoreDelay.CHOICES.map { SettingsPickerOption(it, SportsScoreDelay.label(it)) },
            selectedValue = s.scoreDelaySeconds,
            onOptionSelected = { v -> update { it.copy(scoreDelaySeconds = v) }; close() },
            onDismiss = close
        )
        "remind" -> SettingsSingleChoiceDialog(
            title = SportsText.get(R.string.sports_set_d_remind),
            options = REMIND_TIMES.map { SettingsPickerOption(it, remindLabel(it)) },
            selectedValue = s.remindMinutes,
            onOptionSelected = { v -> update { it.copy(remindMinutes = v) }; close() },
            onDismiss = close
        )
        "groups" -> GroupsDialog(
            viewModel = viewModel,
            chosen = s.preferredGroups,
            onToggle = { g ->
                val key = g.lowercase().trim()
                update { cur -> cur.copy(preferredGroups = if (key in cur.preferredGroups) cur.preferredGroups - key else cur.preferredGroups + key) }
            },
            onDismiss = close
        )
        "leagues" -> LeaguesDialog(s, onToggle = { l -> update { cur -> SportsCatalog.toggleShown(l, cur) } }, onDismiss = close)
        "links" -> LinksDialog(s, viewModel, onForgetAll = { dialog = "clear" }, onDismiss = close)
        "clear" -> {
            val first = remember { FocusRequester() }
            LiveDialog(onDismiss = close, width = 480.dp) {
                LiveText(SportsText.get(R.string.sports_set_forget_q), size = 20.sp, weight = FontWeight.Bold)
                LiveText(
                    SportsText.get(R.string.sports_set_forget_body),
                    color = NuvioTheme.colors.TextSecondary, size = 13.sp, maxLines = 3
                )
                Spacer(Modifier.height(12.dp))
                MenuItem(SportsText.get(R.string.sports_forget_them), Modifier.focusRequester(first)) { viewModel.repo.clearFixes(); close() }
                MenuItem(SportsText.get(R.string.sports_cancel)) { close() }
            }
            LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
        }
    }
}

@Composable
private fun LeaguesDialog(s: SportsSettings, onToggle: (League) -> Unit, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    val leagues = remember(s.region) { SportsCatalog.ordered(s) }
    LiveDialog(onDismiss = onDismiss, width = 620.dp) {
        LiveText(SportsText.get(R.string.sports_set_d_leagues), size = 20.sp, weight = FontWeight.Bold)
        LiveText(
            SportsText.get(R.string.sports_set_d_leagues_sub),
            color = NuvioTheme.colors.TextSecondary, size = 13.sp
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            items(leagues, key = { it.id }) { l ->
                val on = SportsCatalog.shown(l, s)
                LiveFocusRow(
                    modifier = (if (l == leagues.first()) Modifier.focusRequester(first) else Modifier).fillMaxWidth(),
                    onClick = { onToggle(l) }
                ) { focused ->
                    LiveText(if (on) "✓" else " ", color = focusedTextColor(focused), size = 16.sp, weight = FontWeight.Bold)
                    LiveText("${l.sport.icon}  ${l.name}", color = focusedTextColor(focused), size = 15.sp, modifier = Modifier.weight(1f))
                    LiveText(
                        if (l.guideOnly) SportsText.get(R.string.sports_from_your_guide) else l.sport.label,
                        color = if (focused) focusedTextColor(true) else NuvioTheme.colors.TextSecondary, size = 12.sp
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
}

/** Your channel groups (most channels first, sports-looking ones at the top); OK ticks one. */
@Composable
private fun GroupsDialog(viewModel: SportsViewModel, chosen: Set<String>, onToggle: (String) -> Unit, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    val groups = remember {
        viewModel.repo.channelsForPicker()
            .filter { it.group.isNotBlank() }
            .groupingBy { it.group }.eachCount()
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.key.contains("sport", ignoreCase = true) }
                    .thenBy { it.key.lowercase() }
            )
            .map { it.key to it.value }
    }
    LiveDialog(onDismiss = onDismiss, width = 620.dp) {
        LiveText(SportsText.get(R.string.sports_set_d_groups), size = 20.sp, weight = FontWeight.Bold)
        LiveText(
            SportsText.get(R.string.sports_set_d_groups_sub),
            color = NuvioTheme.colors.TextSecondary, size = 13.sp, maxLines = 3
        )
        Spacer(Modifier.height(10.dp))
        if (groups.isEmpty()) LiveText(SportsText.get(R.string.sports_set_d_groups_empty), color = NuvioTheme.colors.TextSecondary, size = 13.sp)
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            items(groups, key = { it.first }) { (g, n) ->
                val on = g.lowercase().trim() in chosen
                LiveFocusRow(
                    modifier = (if (g == groups.first().first) Modifier.focusRequester(first) else Modifier).fillMaxWidth(),
                    onClick = { onToggle(g) }
                ) { focused ->
                    LiveText(if (on) "✓" else " ", color = focusedTextColor(focused), size = 16.sp, weight = FontWeight.Bold)
                    LiveText(g, color = focusedTextColor(focused), size = 15.sp, modifier = Modifier.weight(1f))
                    LiveText("$n", color = if (focused) focusedTextColor(true) else NuvioTheme.colors.TextSecondary, size = 12.sp)
                }
            }
        }
    }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
}

/** Your channel links, by kind; OK removes one. */
@Composable
private fun LinksDialog(s: SportsSettings, viewModel: SportsViewModel, onForgetAll: () -> Unit, onDismiss: () -> Unit) {
    val links = remember(s.networkChannels, s.teamChannels, s.leagueChannels, s.eventChannels) { viewModel.repo.channelLinks() }
    val requesters = remember(links) { links.map { FocusRequester() } }
    val forgetAll = remember { FocusRequester() }
    // Where focus goes after a removal (the row that took its place), or -1 on opening.
    var focusAt by remember { mutableStateOf(-1) }
    LiveDialog(onDismiss = onDismiss, width = 620.dp) {
        LiveText(SportsText.get(R.string.sports_set_d_links), size = 20.sp, weight = FontWeight.Bold)
        LiveText(
            SportsText.get(R.string.sports_set_d_links_sub),
            color = NuvioTheme.colors.TextSecondary, size = 13.sp, maxLines = 2
        )
        Spacer(Modifier.height(10.dp))
        if (links.isEmpty()) LiveText(
            SportsText.get(R.string.sports_set_d_links_empty),
            color = NuvioTheme.colors.TextSecondary, size = 13.sp, maxLines = 3
        )
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            links.forEachIndexed { i, l ->
                if (i == 0 || links[i - 1].kind != l.kind) item(key = "h:" + l.kind.name) {
                    LiveText(
                        l.kind.heading.uppercase(), color = NuvioTheme.colors.TextSecondary, size = 11.sp, weight = FontWeight.Bold,
                        modifier = Modifier.padding(top = if (i == 0) 0.dp else 10.dp, bottom = 4.dp)
                    )
                }
                item(key = l.kind.name + ":" + l.key) {
                    LiveFocusRow(
                        modifier = Modifier.focusRequester(requesters[i]).fillMaxWidth(),
                        onClick = {
                            viewModel.repo.removeLink(l)
                            LiveTvNotice.show(SportsText.get(R.string.sports_removed, l.label))
                            focusAt = i
                        }
                    ) { focused ->
                        LiveText(l.label, color = focusedTextColor(focused), size = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        LiveText(
                            l.channelName ?: SportsText.get(R.string.sports_channel_gone),
                            color = if (focused) focusedTextColor(true) else NuvioTheme.colors.TextSecondary, size = 12.sp, maxLines = 1
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        MenuItem(SportsText.get(R.string.sports_set_t_forget_all), Modifier.focusRequester(forgetAll)) { onForgetAll() }
    }
    LaunchedEffect(links) {
        delay(80)
        val target = when {
            links.isEmpty() -> forgetAll
            focusAt < 0 -> requesters.first()
            else -> requesters[focusAt.coerceAtMost(links.size - 1)]
        }
        runCatching { target.requestFocus() }
    }
}
