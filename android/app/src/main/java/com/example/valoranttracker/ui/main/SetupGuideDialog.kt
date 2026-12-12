package com.example.valoranttracker.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.valoranttracker.theme.ValCardBg
import com.example.valoranttracker.theme.ValDarkBg
import com.example.valoranttracker.theme.ValDivider
import com.example.valoranttracker.theme.ValGray
import com.example.valoranttracker.theme.ValRed

data class SetupStep(
    val number: Int,
    val title: String,
    val description: String
)

val SETUP_STEPS = listOf(
    SetupStep(
        1,
        "Open App Info",
        "Tap 'Open App Info' below to go directly to Valorant Tracker's system settings page."
    ),
    SetupStep(
        2,
        "Allow Restricted Settings",
        "Tap the three-dot menu in the top-right corner of App Info and select \"Allow restricted settings\"."
    ),
    SetupStep(
        3,
        "Enable Overlay Permission",
        "Return to this app or tap 'Overlay Settings' below, then enable \"Allow display over other apps\"."
    ),
    SetupStep(
        4,
        "Pin Any Live Match",
        "Once enabled, return here and the floating scoreboard will appear over your apps."
    )
)

@Composable
fun SetupGuideDialog(
    onDismiss: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    var currentStep by remember { mutableStateOf(0) }
    val isLastStep = currentStep == SETUP_STEPS.lastIndex

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ValCardBg)
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Setup Required",
                    color = ValRed,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Android 13+ restricts overlay permission for sideloaded apps. Follow these steps once to enable it.",
                    color = ValGray,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Step progress indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SETUP_STEPS.forEachIndexed { index, _ ->
                        val isDone = index < currentStep
                        val isCurrent = index == currentStep
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        isDone -> ValRed
                                        isCurrent -> ValRed.copy(alpha = 0.5f)
                                        else -> ValDivider
                                    }
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "setup_step"
                ) { stepIndex ->
                    val step = SETUP_STEPS[stepIndex]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ValDarkBg, RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(ValRed, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${step.number}",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            step.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            step.description,
                            color = Color(0xFFBCC1C5),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep-- },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ValGray),
                            border = BorderStroke(1.dp, ValDivider),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Back", fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            if (isLastStep) {
                                onOpenOverlaySettings()
                                onDismiss()
                            } else {
                                currentStep++
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = ValRed),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            if (isLastStep) "Overlay Settings" else "Next",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onOpenAppInfo) {
                        Text(
                            "Open App Info",
                            color = Color(0xFFBCC1C5),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            "Dismiss",
                            color = ValGray,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
