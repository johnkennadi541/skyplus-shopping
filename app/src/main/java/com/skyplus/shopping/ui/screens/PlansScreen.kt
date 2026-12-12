package com.skyplus.shopping.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.Plan
import com.skyplus.shopping.data.PlanOption
import com.skyplus.shopping.data.PlanVote
import com.skyplus.shopping.ui.components.BubbleSheet
import com.skyplus.shopping.ui.components.EmptyState
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.PremiumCard
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Shared plans and the votes on them.
 *
 * A plan is a question with options, and the answer is whichever option most people picked. The
 * screen stays plain: the useful moment is the tally, and anything decorative competes with it. The
 * one thing added is a proportion bar under each option, because "2 votes" and "1 vote" look almost
 * the same until you see them as lengths.
 *
 * The signature is unchanged, and so is every vote rule — including that a closed plan cannot be
 * voted on, because a result that keeps moving is not a result.
 */
@Composable
fun PlansScreen(
    plans: List<Plan>,
    optionsByPlan: Map<String, List<PlanOption>>,
    votes: List<PlanVote>,
    members: List<HouseholdMember>,
    myMemberKey: String,
    onVote: (planId: String, optionId: String) -> Unit,
    onCreatePlan: () -> Unit,
) {
    val nameOf = { key: String -> members.firstOrNull { it.memberKey == key }?.displayName ?: key }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.plans_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            PillChip(
                text = stringResource(R.string.plans_new),
                accent = true,
                onClick = onCreatePlan
            )
        }

        if (plans.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.plans_empty),
                icon = Icons.Filled.HowToVote
            )
            return@Column
        }

        plans.forEach { plan ->
            val options = optionsByPlan[plan.id].orEmpty()
            val planVotes = votes.filter { it.planId == plan.id }
            val myVote = planVotes.firstOrNull { it.memberKey == myMemberKey }

            PremiumCard(modifier = Modifier.animateContentSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = plan.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (!plan.isOpen) {
                        PillChip(
                            text = stringResource(R.string.plans_decided),
                            selected = true,
                            enabled = false,
                            onClick = {}
                        )
                    }
                }
                if (plan.note.isNotBlank()) {
                    Text(
                        text = plan.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                options.forEach { option ->
                    val voters = planVotes.filter { it.optionId == option.id }
                    val total = planVotes.size.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.xs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PillChip(
                                text = option.label,
                                selected = myVote?.optionId == option.id,
                                // A closed plan has its answer; letting people keep voting would
                                // make the result a moving target.
                                enabled = plan.isOpen,
                                onClick = { onVote(plan.id, option.id) }
                            )
                            // The count sits at the far edge; the chip keeps its own width, because
                            // a pill stretched across the row is a bar pretending to be a button.
                            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                            Text(
                                text =
                                    if (voters.isEmpty()) {
                                        stringResource(R.string.plans_no_votes)
                                    } else {
                                        stringResource(R.string.plans_vote_count, voters.size)
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // Length carries the result at a glance; the count above stays for anyone
                        // who cannot judge a length, and for the screen reader.
                        LinearProgressIndicator(
                            progress = { voters.size.toFloat() / total },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = if (voters.isEmpty()) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        if (voters.isNotEmpty()) {
                            Text(
                                text = voters.joinToString(", ") { nameOf(it.memberKey) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    text = stringResource(
                        R.string.plans_voted_of,
                        planVotes.size,
                        members.size.coerceAtLeast(1),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Creates a plan: a title and at least two options, because one option is not a question. */
@Composable
fun PlanDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, options: List<String>) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var optionText by remember { mutableStateOf("") }
    val options = remember(optionText) {
        optionText.split('\n').map { it.trim() }.filter { it.isNotBlank() }
    }

    BubbleSheet(
        title = stringResource(R.string.plans_new),
        onDismiss = onDismiss,
        actionLabel = stringResource(R.string.save),
        actionEnabled = title.isNotBlank() && options.size >= 2,
        onAction = { onCreate(title.trim(), options) }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(60) },
            label = { Text(stringResource(R.string.plans_what)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = optionText,
            onValueChange = { optionText = it.take(300) },
            label = { Text(stringResource(R.string.plans_options)) },
            supportingText = { Text(stringResource(R.string.plans_options_hint)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
