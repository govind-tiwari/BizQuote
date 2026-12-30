package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalFocusManager
import com.example.ui.components.BlurredIconCrossfade
import com.example.ui.components.LeftEdgeBackSwipeBox
import com.example.ui.components.nextFieldKeyboardActions
import com.example.ui.components.nextFieldKeyboardOptions
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.WhatsAppEmerald600
import com.example.util.SupportCategory
import com.example.util.SupportHelper
import com.example.util.SupportRequestDraft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactSupportScreen(
    appVersion: String,
    onBack: () -> Unit,
    onOpenExternalUrl: (action: String, url: String, fallbackMessage: String) -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val s = strings.support

    var selectedCategory by remember { mutableStateOf<SupportCategory?>(null) }
    var featureName by remember { mutableStateOf("") }
    var currentBehavior by remember { mutableStateOf("") }
    var expectedBehavior by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val supportFocusManager = LocalFocusManager.current
    LeftEdgeBackSwipeBox(
        onBack = {
            if (selectedCategory != null) {
                selectedCategory = null
            } else {
                onBack()
            }
        }
    ) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("contact_support_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = s.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedCategory != null) {
                            selectedCategory = null
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.backToCategories
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text(
                    text = s.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 1. Quick Direct Contact Cards
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = s.directChannelsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val useRow = maxWidth >= 560.dp
                        val openWhatsApp = {
                            onOpenExternalUrl(
                                Intent.ACTION_VIEW,
                                SupportHelper.WHATSAPP_BASE_URL,
                                s.whatsappUnavailable
                            )
                        }
                        val openCall = {
                            onOpenExternalUrl(
                                Intent.ACTION_DIAL,
                                SupportHelper.buildTelUrl(),
                                s.callUnavailable
                            )
                        }
                        val openEmail = {
                            val subject = if (appVersion.isNotBlank()) {
                                "BizQuote Support (version ${appVersion.trim()})"
                            } else {
                                "BizQuote Support"
                            }
                            onOpenExternalUrl(
                                Intent.ACTION_SENDTO,
                                SupportHelper.buildEmailUrl(subject = subject),
                                s.emailUnavailable
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (useRow) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    DirectContactCard(
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("support_whatsapp_card"),
                                        icon = Icons.AutoMirrored.Rounded.Chat,
                                        accentColor = WhatsAppEmerald600,
                                        title = s.whatsappTitle,
                                        contactValue = SupportHelper.WHATSAPP_DISPLAY,
                                        subtitle = s.whatsappSubtitle,
                                        actionLabel = s.whatsappAction,
                                        isPrimary = true,
                                        onClick = openWhatsApp
                                    )
                                    DirectContactCard(
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("support_call_card"),
                                        icon = Icons.Rounded.Phone,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        title = s.callTitle,
                                        contactValue = SupportHelper.PHONE_DISPLAY,
                                        subtitle = s.callSubtitle,
                                        actionLabel = s.callAction,
                                        isPrimary = false,
                                        onClick = openCall
                                    )
                                }
                            } else {
                                DirectContactCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("support_whatsapp_card"),
                                    icon = Icons.AutoMirrored.Rounded.Chat,
                                    accentColor = WhatsAppEmerald600,
                                    title = s.whatsappTitle,
                                    contactValue = SupportHelper.WHATSAPP_DISPLAY,
                                    subtitle = s.whatsappSubtitle,
                                    actionLabel = s.whatsappAction,
                                    isPrimary = true,
                                    onClick = openWhatsApp
                                )
                                DirectContactCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("support_call_card"),
                                    icon = Icons.Rounded.Phone,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    title = s.callTitle,
                                    contactValue = SupportHelper.PHONE_DISPLAY,
                                    subtitle = s.callSubtitle,
                                    actionLabel = s.callAction,
                                    isPrimary = false,
                                    onClick = openCall
                                )
                            }

                            DirectContactCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("support_email_card"),
                                icon = Icons.Rounded.Email,
                                accentColor = MaterialTheme.colorScheme.primary,
                                title = s.emailTitle,
                                contactValue = SupportHelper.SUPPORT_EMAIL,
                                subtitle = s.emailSubtitle,
                                actionLabel = s.emailAction,
                                isPrimary = false,
                                onClick = openEmail
                            )
                        }
                    }
                }

                // 2. Categories List <-> 3. Interactive Request Composer
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.animateContentSize(),
                    label = "support_content_switch"
                ) { activeCategory ->
                    if (activeCategory == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = s.chooseCategoryTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            SupportCategory.entries.forEach { category ->
                                SupportCategoryCard(
                                    category = category,
                                    title = SupportHelper.categoryTitle(category, strings),
                                    description = SupportHelper.categoryDescription(category, strings),
                                    onClick = { selectedCategory = category }
                                )
                            }
                        }
                    } else {
                        val draft = remember(
                            activeCategory,
                            featureName,
                            currentBehavior,
                            expectedBehavior,
                            reason,
                            message
                        ) {
                            SupportRequestDraft(
                                category = activeCategory,
                                message = message,
                                featureName = featureName,
                                currentBehavior = currentBehavior,
                                expectedBehavior = expectedBehavior,
                                reason = reason
                            )
                        }
                        val previewText = remember(draft, strings, language, appVersion) {
                            SupportHelper.buildWhatsAppMessage(draft, strings, appVersion)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            TextButton(
                                onClick = { selectedCategory = null },
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = s.backToCategories)
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            BlurredIconCrossfade(
                                                targetIcon = categoryIcon(activeCategory),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                iconSize = 22.dp
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = SupportHelper.categoryTitle(activeCategory, strings),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = s.optionalNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (activeCategory == SupportCategory.FEATURE_CUSTOMIZATION) {
                                        OutlinedTextField(
                                            value = featureName,
                                            onValueChange = { featureName = it },
                                            label = { Text(s.customFeatureLabel) },
                                            placeholder = { Text(s.customFeatureHint) },
                                            singleLine = true,
                                            keyboardOptions = nextFieldKeyboardOptions(),
                                            keyboardActions = nextFieldKeyboardActions(supportFocusManager),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("support_feature_input")
                                        )
                                        OutlinedTextField(
                                            value = currentBehavior,
                                            onValueChange = { currentBehavior = it },
                                            label = { Text(s.customCurrentLabel) },
                                            placeholder = { Text(s.customCurrentHint) },
                                            minLines = 2,
                                            maxLines = 4,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = expectedBehavior,
                                            onValueChange = { expectedBehavior = it },
                                            label = { Text(s.customExpectedLabel) },
                                            placeholder = { Text(s.customExpectedHint) },
                                            minLines = 2,
                                            maxLines = 4,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = reason,
                                            onValueChange = { reason = it },
                                            label = { Text(s.customReasonLabel) },
                                            placeholder = { Text(s.customReasonHint) },
                                            minLines = 2,
                                            maxLines = 4,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    OutlinedTextField(
                                        value = message,
                                        onValueChange = { message = it },
                                        label = { Text(s.messageLabel) },
                                        placeholder = { Text(s.messageHint) },
                                        minLines = 3,
                                        maxLines = 6,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("support_message_input")
                                    )
                                }
                            }

                            // Live read-only WhatsApp message preview
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = s.messagePreviewLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = previewText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Honest disclaimer banner (never claims auto-submit)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = s.disclaimerNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = s.noAutoSendNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Primary & Secondary Actions
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        val url = SupportHelper.buildWhatsAppUrl(
                                            draft = draft,
                                            strings = strings,
                                            appVersion = appVersion
                                        )
                                        onOpenExternalUrl(
                                            Intent.ACTION_VIEW,
                                            url,
                                            s.whatsappUnavailable
                                        )
                                        onNotify(s.noAutoSendNote)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("support_send_whatsapp_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = WhatsAppEmerald600,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = s.sendOnWhatsApp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onOpenExternalUrl(
                                            Intent.ACTION_DIAL,
                                            SupportHelper.buildTelUrl(),
                                            s.callUnavailable
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("support_call_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Phone,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${s.callAction} • ${SupportHelper.PHONE_DISPLAY}",
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        val subject = "BizQuote Support - ${SupportHelper.categoryTitle(activeCategory, strings)}"
                                        onOpenExternalUrl(
                                            Intent.ACTION_SENDTO,
                                            SupportHelper.buildEmailUrl(
                                                subject = subject,
                                                body = previewText
                                            ),
                                            s.emailUnavailable
                                        )
                                        onNotify(s.noAutoSendNote)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("support_email_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Email,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${s.emailAction} • ${SupportHelper.SUPPORT_EMAIL}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
    }
}

@Composable
private fun DirectContactCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    accentColor: Color,
    title: String,
    contactValue: String,
    subtitle: String,
    actionLabel: String,
    isPrimary: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPrimary) {
                accentColor.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = contactValue,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = accentColor
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isPrimary) {
                Button(
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportCategoryCard(
    category: SupportCategory,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_category_${category.name}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun categoryIcon(category: SupportCategory): ImageVector = when (category) {
    SupportCategory.FEATURE_CUSTOMIZATION -> Icons.Rounded.Tune
    SupportCategory.NEW_FEATURE_SUGGESTION -> Icons.Rounded.Lightbulb
    SupportCategory.TECHNICAL_ISSUE -> Icons.Rounded.BugReport
    SupportCategory.GENERAL_QUERY -> Icons.AutoMirrored.Rounded.HelpOutline
    SupportCategory.OTHER_ASSISTANCE -> Icons.Rounded.SupportAgent
}
