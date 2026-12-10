package com.skyplus.shopping.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.skyplus.shopping.R
import com.skyplus.shopping.ui.components.SkyField
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.Plan
import com.skyplus.shopping.data.PlanOption
import com.skyplus.shopping.data.PlanVote
import com.skyplus.shopping.ui.skyContentSizeSpec
import com.skyplus.shopping.ui.theme.SkySpacing

/**
 * Shared plans and the votes on them.
 *
 * A plan is a question with options, and the answer is whichever option most people picked. The
 * screen is deliberately plain: the useful moment is the tally, and anything decorative competes
 * with it.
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
            .testTag("screen_plans")
            .verticalScroll(rememberScrollState())
            .padding(SkySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SkySpacing.md),
    ) {
        Text(
            text = stringResource(R.string.plans_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        Button(onClick = onCreatePlan, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.plans_new))
        }

        if (plans.isEmpty()) {
            Text(
                text = stringResource(R.string.plans_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        plans.forEach { plan ->
            val options = optionsByPlan[plan.id].orEmpty()
            val planVotes = votes.filter { it.planId == plan.id }
            val myVote = planVotes.firstOrNull { it.memberKey == myMemberKey }

            Card(modifier = Modifier.fillMaxWidth().animateContentSize(animationSpec = skyContentSizeSpec())) {
                Column(
                    modifier = Modifier.padding(SkySpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(SkySpacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(plan.title, style = MaterialTheme.typography.titleMedium)
                        if (!plan.isOpen) {
                            Text(
                                text = stringResource(R.string.plans_decided),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = myVote?.optionId == option.id,
                                // A closed plan has its answer; letting people keep voting would
                                // make the result a moving target.
                                enabled = plan.isOpen,
                                onClick = { onVote(plan.id, option.id) },
                                label = { Text(option.label) },
                            )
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
                        if (voters.isNotEmpty()) {
                            Text(
                                text = voters.joinToString(", ") { nameOf(it.memberKey) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    HorizontalDivider()
                    Text(
                        text =
                            stringResource(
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

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plans_new)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    label = { Text(stringResource(R.string.plans_what)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SkyField(
                    value = optionText,
                    onValueChange = { optionText = it.take(300) },
                    label = stringResource(R.string.plans_options),
                    supportingText = stringResource(R.string.plans_options_hint),
                    singleLine = false,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && options.size >= 2,
                onClick = { onCreate(title.trim(), options) },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
