package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private data class OnboardingStep(
    val title: String,
    val badge: String,
    val description: String,
    val tip: String,
    val icon: ImageVector
)

private val ONBOARDING_STEPS = listOf(
    OnboardingStep(
        title = "Welcome to BizQuote",
        badge = "STEP 1 OF 5 • NAVIGATION",
        description = "Create polished quotations and tax invoices in minutes. Use the bottom bar (or side rail on tablets) to switch between Quotes, Customers, Products, Terms, and Settings.",
        tip = "Tip: Start from the Quotes dashboard to search, filter by status, and track revenue KPIs.",
        icon = Icons.Rounded.AutoAwesome
    ),
    OnboardingStep(
        title = "Quotations & 1-Tap Invoices",
        badge = "STEP 2 OF 5 • CORE WORKFLOW",
        description = "Tap '+ New Quote' to pick a client, add products with automatic GST calculation, and generate print-ready A4 PDFs or share directly on WhatsApp.",
        tip = "Tip: Convert any Sent quotation to a Tax Invoice within 30 days using the 'Convert' action.",
        icon = Icons.Rounded.Description
    ),
    OnboardingStep(
        title = "Clients & Products Catalog",
        badge = "STEP 3 OF 5 • DIRECTORY",
        description = "Save frequent customers and catalog products (with units like sq/ft, kg, pcs, rates, and GST %) once, then reuse them in any quotation.",
        tip = "Tip: Client phone, email, and address are optional — only the name is required to get started.",
        icon = Icons.Rounded.Groups
    ),
    OnboardingStep(
        title = "Terms & Conditions Studio",
        badge = "STEP 4 OF 5 • CLAUSES",
        description = "Maintain separate Quotation T&Cs and Invoice T&Cs with custom colors and text styles. Toggle 'Default on' to auto-attach clauses to new documents.",
        tip = "Tip: Your signature and salutation appear automatically right after your Terms & Conditions on PDFs.",
        icon = Icons.Rounded.Gavel
    ),
    OnboardingStep(
        title = "Branding, Themes & Backups",
        badge = "STEP 5 OF 5 • SETTINGS",
        description = "Open Settings to upload your logo, signature, and header/footer banners, personalize themes, fonts, and text size, and back up your workspace locally or to the cloud.",
        tip = "Tip: You can replay this guided tour anytime from Settings → Appearance → Guided Tour.",
        icon = Icons.Rounded.Palette
    )
)

/**
 * Interactive multi-step first-time user onboarding and guided navigation tour.
 */
@Composable
fun OnboardingTourOverlay(
    onFinish: () -> Unit,
    onSkip: () -> Unit
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val currentStep = ONBOARDING_STEPS[stepIndex]
    val isLastStep = stepIndex == ONBOARDING_STEPS.lastIndex

    Dialog(
        onDismissRequest = onSkip,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("onboarding_tour_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = currentStep.badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    IconButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("onboarding_close_button")
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Exit guided tour",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { (stepIndex + 1f) / ONBOARDING_STEPS.size.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp))
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = currentStep.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = currentStep.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("onboarding_step_title")
                    )
                }

                Text(
                    text = currentStep.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 20.sp
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = currentStep.tip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                // Step Indicator Dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ONBOARDING_STEPS.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (idx == stepIndex) 10.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == stepIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (stepIndex == 0) {
                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_skip_button")
                        ) {
                            Text("Skip Tour")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { stepIndex -= 1 },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_back_button")
                        ) {
                            Text("Back")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (stepIndex > 0 && !isLastStep) {
                            TextButton(
                                onClick = onSkip,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_skip_button")
                            ) {
                                Text("Skip")
                            }
                        }
                        Button(
                            onClick = {
                                if (isLastStep) onFinish() else stepIndex += 1
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(if (isLastStep) "onboarding_finish_button" else "onboarding_next_button")
                        ) {
                            Text(
                                text = if (isLastStep) "Get Started" else "Next",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
